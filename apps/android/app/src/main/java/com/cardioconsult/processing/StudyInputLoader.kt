package com.cardioconsult.processing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.cardioconsult.data.PatientMeta
import java.nio.charset.Charset
import kotlin.math.roundToInt

data class StudyLoadResult(
    val images: List<LoadedStudyImage>,
    val warnings: List<String>,
    val patientMeta: PatientMeta?
)

object StudyInputLoader {
    private val rasterExtensions = setOf("png", "jpg", "jpeg", "bmp", "webp")
    private val dicomExtensions = setOf("dcm", "dicom", "dcom")
    private val videoExtensions = setOf("gif", "mp4", "m4v", "mov", "avi", "mkv", "webm", "wmv", "mpg", "mpeg", "3gp", "cine")
    private const val MAX_VIDEO_FRAMES = 24

    fun loadUris(context: Context, uris: List<Uri>): StudyLoadResult {
        val images = mutableListOf<LoadedStudyImage>()
        val warnings = mutableListOf<String>()
        var meta: PatientMeta? = null

        for (uri in uris) {
            val displayName = displayName(context, uri)
            val extension = displayName.substringAfterLast('.', "").lowercase()
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val looksVideo = extension in videoExtensions || mime.startsWith("video/")
            if (looksVideo) {
                try {
                    images += decodeVideoFrames(context, uri, displayName)
                } catch (error: Exception) {
                    warnings += "$displayName: ${error.message ?: "video frame extraction failed"}"
                }
                continue
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) {
                warnings += "$displayName: unable to read file"
                continue
            }
            val looksDicom = extension in dicomExtensions || mime.contains("dicom") || hasDicomPreamble(bytes)
            try {
                if (looksDicom) {
                    val decoded = DicomDecoder.decode(bytes, displayName)
                    images += decoded.images
                    if (meta == null) meta = decoded.patientMeta
                } else if (extension in rasterExtensions || mime.startsWith("image/")) {
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap != null) {
                        images += LoadedStudyImage(
                            displayName = displayName,
                            frameIndex = 0,
                            bitmap = bitmap,
                            sourceType = "raster"
                        )
                    } else {
                        warnings += "$displayName: unsupported or damaged image"
                    }
                } else {
                    warnings += "$displayName: unsupported extension"
                }
            } catch (error: Exception) {
                warnings += "$displayName: ${error.message ?: "load failed"}"
            }
        }
        return StudyLoadResult(images = images, warnings = warnings, patientMeta = meta)
    }

    private fun decodeVideoFrames(context: Context, uri: Uri, displayName: String): List<LoadedStudyImage> {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationUs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.times(1000L)
                ?: 0L
            val frameCount = if (durationUs > 0L) {
                ((durationUs / 500_000L).toInt() + 1).coerceIn(2, MAX_VIDEO_FRAMES)
            } else {
                1
            }
            val frames = mutableListOf<LoadedStudyImage>()
            for (index in 0 until frameCount) {
                val timeUs = if (frameCount <= 1 || durationUs <= 0L) {
                    0L
                } else {
                    (durationUs * index) / (frameCount - 1)
                }
                val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
                frames += LoadedStudyImage(
                    displayName = displayName,
                    frameIndex = index,
                    bitmap = bitmap,
                    sourceType = "video"
                )
            }
            if (frames.isEmpty()) {
                throw IllegalArgumentException("no readable video frames")
            }
            return frames
        } finally {
            retriever.release()
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(index)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "selected_file"
    }

    private fun hasDicomPreamble(bytes: ByteArray): Boolean {
        return bytes.size > 132 &&
            bytes[128] == 'D'.code.toByte() &&
            bytes[129] == 'I'.code.toByte() &&
            bytes[130] == 'C'.code.toByte() &&
            bytes[131] == 'M'.code.toByte()
    }
}

private data class DecodedDicom(
    val images: List<LoadedStudyImage>,
    val patientMeta: PatientMeta?
)

private object DicomDecoder {
    private val ascii: Charset = Charsets.US_ASCII
    private val longVr = setOf("OB", "OD", "OF", "OL", "OV", "OW", "SQ", "UC", "UR", "UT", "UN")
    private val validVr = setOf(
        "AE", "AS", "AT", "CS", "DA", "DS", "DT", "FL", "FD", "IS", "LO", "LT", "OB", "OD", "OF",
        "OL", "OV", "OW", "PN", "SH", "SL", "SQ", "SS", "ST", "SV", "TM", "UC", "UI", "UL", "UN",
        "UR", "US", "UT", "UV"
    )

    fun decode(bytes: ByteArray, displayName: String): DecodedDicom {
        val meta = DicomMeta()
        var transferSyntax = ""
        var offset = if (hasPreamble(bytes)) 132 else 0

        if (hasPreamble(bytes)) {
            var pos = 132
            while (pos + 8 <= bytes.size) {
                val element = readElement(bytes, pos, explicit = true) ?: break
                if (element.group != 0x0002) break
                if (element.group == 0x0002 && element.element == 0x0010) {
                    transferSyntax = readString(bytes, element)
                }
                pos = element.nextOffset
            }
            offset = pos
        }

        if (transferSyntax.isNotBlank() &&
            transferSyntax != "1.2.840.10008.1.2" &&
            transferSyntax != "1.2.840.10008.1.2.1"
        ) {
            throw IllegalArgumentException("compressed DICOM transfer syntax is not supported on this offline build")
        }

        val explicit = if (transferSyntax == "1.2.840.10008.1.2") false else guessExplicit(bytes, offset)
        parseDataset(bytes, offset, explicit, meta)

        if (meta.rows <= 0 || meta.columns <= 0 || meta.pixelOffset < 0 || meta.pixelLength <= 0) {
            throw IllegalArgumentException("DICOM has no supported pixel data")
        }
        val bitBytes = (meta.bitsAllocated / 8).coerceAtLeast(1)
        val samples = meta.samplesPerPixel.coerceAtLeast(1)
        val frameBytes = meta.rows * meta.columns * samples * bitBytes
        if (frameBytes <= 0) throw IllegalArgumentException("invalid DICOM dimensions")

        val availableFrames = (meta.pixelLength / frameBytes).coerceAtLeast(1)
        val frameCount = meta.numberOfFrames.coerceIn(1, availableFrames)
        val images = (0 until frameCount).map { frame ->
            val start = meta.pixelOffset + frame * frameBytes
            val bitmap = if (samples >= 3) {
                rgbBitmap(bytes, start, meta)
            } else {
                monochromeBitmap(bytes, start, meta)
            }
            LoadedStudyImage(
                displayName = displayName,
                frameIndex = frame,
                bitmap = bitmap,
                sourceType = "dicom",
                metadata = meta.asMap()
            )
        }

        val patientMeta = PatientMeta(
            patientId = meta.patientId.ifBlank { "ANON" },
            studyId = meta.studyId.ifBlank { meta.studyInstanceUid.ifBlank { displayName.substringBeforeLast('.') } },
            date = meta.studyDate,
            source = "dicom:$displayName",
            notes = listOf(meta.studyDescription, meta.seriesDescription).filter { it.isNotBlank() }.joinToString(" | ")
        )
        return DecodedDicom(images, patientMeta)
    }

    private fun parseDataset(bytes: ByteArray, start: Int, explicit: Boolean, meta: DicomMeta) {
        var pos = start
        while (pos + 8 <= bytes.size) {
            val element = readElement(bytes, pos, explicit) ?: break
            if (element.length == -1) {
                if (element.group == 0x7FE0 && element.element == 0x0010) {
                    throw IllegalArgumentException("encapsulated compressed pixel data is not supported")
                }
                pos = findUndefinedEnd(bytes, element.valueOffset).coerceAtLeast(element.nextOffset)
                continue
            }
            when (element.group to element.element) {
                0x0008 to 0x0020 -> meta.studyDate = readString(bytes, element)
                0x0008 to 0x0050 -> meta.accession = readString(bytes, element)
                0x0008 to 0x1030 -> meta.studyDescription = readString(bytes, element)
                0x0008 to 0x103E -> meta.seriesDescription = readString(bytes, element)
                0x0010 to 0x0020 -> meta.patientId = readString(bytes, element)
                0x0020 to 0x000D -> meta.studyInstanceUid = readString(bytes, element)
                0x0020 to 0x0010 -> meta.studyId = readString(bytes, element)
                0x0028 to 0x0002 -> meta.samplesPerPixel = readUShortValue(bytes, element)
                0x0028 to 0x0004 -> meta.photometric = readString(bytes, element).uppercase()
                0x0028 to 0x0006 -> meta.planarConfiguration = readUShortValue(bytes, element)
                0x0028 to 0x0008 -> meta.numberOfFrames = readString(bytes, element).toIntOrNull()?.coerceAtLeast(1) ?: 1
                0x0028 to 0x0010 -> meta.rows = readUShortValue(bytes, element)
                0x0028 to 0x0011 -> meta.columns = readUShortValue(bytes, element)
                0x0028 to 0x0100 -> meta.bitsAllocated = readUShortValue(bytes, element)
                0x0028 to 0x0101 -> meta.bitsStored = readUShortValue(bytes, element)
                0x0028 to 0x0103 -> meta.pixelRepresentation = readUShortValue(bytes, element)
                0x0028 to 0x1050 -> meta.windowCenter = firstNumber(readString(bytes, element))
                0x0028 to 0x1051 -> meta.windowWidth = firstNumber(readString(bytes, element))
                0x0028 to 0x1052 -> meta.rescaleIntercept = firstNumber(readString(bytes, element)) ?: 0f
                0x0028 to 0x1053 -> meta.rescaleSlope = firstNumber(readString(bytes, element)) ?: 1f
                0x7FE0 to 0x0010 -> {
                    meta.pixelOffset = element.valueOffset
                    meta.pixelLength = element.length
                    return
                }
            }
            pos = element.nextOffset
        }
    }

    private fun monochromeBitmap(bytes: ByteArray, start: Int, meta: DicomMeta): Bitmap {
        val pixels = meta.rows * meta.columns
        val values = FloatArray(pixels)
        val bitBytes = (meta.bitsAllocated / 8).coerceAtLeast(1)
        for (i in 0 until pixels) {
            values[i] = readSample(bytes, start + i * bitBytes, meta) * meta.rescaleSlope + meta.rescaleIntercept
        }
        val windowWidth = meta.windowWidth
        val windowCenter = meta.windowCenter
        val low: Float
        val high: Float
        if (windowCenter != null && windowWidth != null && windowWidth > 1f) {
            low = windowCenter - windowWidth / 2f
            high = windowCenter + windowWidth / 2f
        } else {
            low = percentile(values, 0.01f)
            high = percentile(values, 0.99f).coerceAtLeast(low + 0.001f)
        }
        val argb = IntArray(pixels)
        val denom = (high - low).coerceAtLeast(0.001f)
        for (i in 0 until pixels) {
            var gray = (((values[i] - low) / denom).coerceIn(0f, 1f) * 255f).roundToInt()
            if (meta.photometric == "MONOCHROME1") gray = 255 - gray
            argb[i] = Color.rgb(gray, gray, gray)
        }
        return Bitmap.createBitmap(argb, meta.columns, meta.rows, Bitmap.Config.ARGB_8888)
    }

    private fun rgbBitmap(bytes: ByteArray, start: Int, meta: DicomMeta): Bitmap {
        val pixels = meta.rows * meta.columns
        val bitBytes = (meta.bitsAllocated / 8).coerceAtLeast(1)
        val argb = IntArray(pixels)
        for (i in 0 until pixels) {
            val rOffset: Int
            val gOffset: Int
            val bOffset: Int
            if (meta.planarConfiguration == 1) {
                rOffset = start + i * bitBytes
                gOffset = start + (pixels + i) * bitBytes
                bOffset = start + (pixels * 2 + i) * bitBytes
            } else {
                val base = start + i * 3 * bitBytes
                rOffset = base
                gOffset = base + bitBytes
                bOffset = base + bitBytes * 2
            }
            argb[i] = Color.rgb(
                sampleToByte(bytes, rOffset, meta),
                sampleToByte(bytes, gOffset, meta),
                sampleToByte(bytes, bOffset, meta)
            )
        }
        return Bitmap.createBitmap(argb, meta.columns, meta.rows, Bitmap.Config.ARGB_8888)
    }

    private fun readElement(bytes: ByteArray, offset: Int, explicit: Boolean): DicomElement? {
        if (offset + 8 > bytes.size) return null
        val group = u16(bytes, offset)
        val element = u16(bytes, offset + 2)
        if (group == 0 && element == 0) return null
        return if (explicit) {
            val vr = safeAscii(bytes, offset + 4, 2)
            if (vr !in validVr) return readElement(bytes, offset, explicit = false)
            val long = vr in longVr
            val length: Int
            val valueOffset: Int
            if (long) {
                if (offset + 12 > bytes.size) return null
                length = i32(bytes, offset + 8)
                valueOffset = offset + 12
            } else {
                length = u16(bytes, offset + 6)
                valueOffset = offset + 8
            }
            val normalizedLength = if (length == -1) -1 else length.coerceAtLeast(0)
            val next = if (normalizedLength == -1) valueOffset else (valueOffset + normalizedLength).coerceAtMost(bytes.size)
            DicomElement(group, element, vr, normalizedLength, valueOffset, next)
        } else {
            val length = i32(bytes, offset + 4)
            val valueOffset = offset + 8
            val normalizedLength = if (length == -1) -1 else length.coerceAtLeast(0)
            val next = if (normalizedLength == -1) valueOffset else (valueOffset + normalizedLength).coerceAtMost(bytes.size)
            DicomElement(group, element, "", normalizedLength, valueOffset, next)
        }
    }

    private fun guessExplicit(bytes: ByteArray, offset: Int): Boolean {
        return offset + 6 <= bytes.size && safeAscii(bytes, offset + 4, 2) in validVr
    }

    private fun findUndefinedEnd(bytes: ByteArray, start: Int): Int {
        var pos = start
        while (pos + 8 <= bytes.size) {
            val group = u16(bytes, pos)
            val element = u16(bytes, pos + 2)
            if (group == 0xFFFE && element == 0xE0DD) return pos + 8
            pos += 2
        }
        return bytes.size
    }

    private fun readString(bytes: ByteArray, element: DicomElement): String {
        if (element.length <= 0 || element.valueOffset >= bytes.size) return ""
        val end = (element.valueOffset + element.length).coerceAtMost(bytes.size)
        return String(bytes, element.valueOffset, end - element.valueOffset, ascii)
            .trim { it <= ' ' || it == '\u0000' }
    }

    private fun readUShortValue(bytes: ByteArray, element: DicomElement): Int {
        return if (element.length >= 2 && element.valueOffset + 2 <= bytes.size) {
            u16(bytes, element.valueOffset)
        } else {
            readString(bytes, element).toIntOrNull() ?: 0
        }
    }

    private fun readSample(bytes: ByteArray, offset: Int, meta: DicomMeta): Float {
        if (meta.bitsAllocated <= 8) return (bytes.getOrNull(offset)?.toInt() ?: 0 and 0xFF).toFloat()
        var raw = u16(bytes, offset)
        if (meta.pixelRepresentation == 1 && raw > 32767) raw -= 65536
        return raw.toFloat()
    }

    private fun sampleToByte(bytes: ByteArray, offset: Int, meta: DicomMeta): Int {
        if (meta.bitsAllocated <= 8) return bytes.getOrNull(offset)?.toInt()?.and(0xFF) ?: 0
        val raw = u16(bytes, offset).coerceAtLeast(0)
        val max = ((1 shl meta.bitsStored.coerceIn(8, 16)) - 1).coerceAtLeast(255)
        return ((raw.toFloat() / max) * 255f).roundToInt().coerceIn(0, 255)
    }

    private fun percentile(values: FloatArray, percentile: Float): Float {
        if (values.isEmpty()) return 0f
        val sorted = values.copyOf()
        sorted.sort()
        val index = ((sorted.lastIndex) * percentile).roundToInt().coerceIn(sorted.indices)
        return sorted[index]
    }

    private fun firstNumber(raw: String): Float? {
        return raw.split('\\').firstOrNull()?.trim()?.toFloatOrNull()
    }

    private fun hasPreamble(bytes: ByteArray): Boolean {
        return bytes.size > 132 &&
            bytes[128] == 'D'.code.toByte() &&
            bytes[129] == 'I'.code.toByte() &&
            bytes[130] == 'C'.code.toByte() &&
            bytes[131] == 'M'.code.toByte()
    }

    private fun safeAscii(bytes: ByteArray, offset: Int, length: Int): String {
        if (offset < 0 || offset + length > bytes.size) return ""
        return String(bytes, offset, length, ascii)
    }

    private fun u16(bytes: ByteArray, offset: Int): Int {
        if (offset + 1 >= bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun i32(bytes: ByteArray, offset: Int): Int {
        if (offset + 3 >= bytes.size) return 0
        val value = (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
        return value
    }
}

private data class DicomElement(
    val group: Int,
    val element: Int,
    val vr: String,
    val length: Int,
    val valueOffset: Int,
    val nextOffset: Int
)

private data class DicomMeta(
    var rows: Int = 0,
    var columns: Int = 0,
    var samplesPerPixel: Int = 1,
    var planarConfiguration: Int = 0,
    var numberOfFrames: Int = 1,
    var bitsAllocated: Int = 8,
    var bitsStored: Int = 8,
    var pixelRepresentation: Int = 0,
    var photometric: String = "",
    var windowCenter: Float? = null,
    var windowWidth: Float? = null,
    var rescaleSlope: Float = 1f,
    var rescaleIntercept: Float = 0f,
    var pixelOffset: Int = -1,
    var pixelLength: Int = 0,
    var patientId: String = "",
    var studyId: String = "",
    var accession: String = "",
    var studyDate: String = "",
    var studyInstanceUid: String = "",
    var studyDescription: String = "",
    var seriesDescription: String = ""
) {
    fun asMap(): Map<String, String> = mapOf(
        "PatientID" to patientId,
        "StudyID" to studyId,
        "AccessionNumber" to accession,
        "StudyDate" to studyDate,
        "StudyDescription" to studyDescription,
        "SeriesDescription" to seriesDescription,
        "PhotometricInterpretation" to photometric
    ).filterValues { it.isNotBlank() }
}
