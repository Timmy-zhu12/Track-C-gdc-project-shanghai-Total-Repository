package com.cardio.gemma.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.InputStream

object FileUtils {
    fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (exception: Exception) {
            null
        }
    }

    fun copyAssetToFile(context: Context, assetName: String, targetFilePath: String): Boolean {
        return try {
            context.assets.open(assetName).use { input ->
                java.io.File(targetFilePath).outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            true
        } catch (exception: Exception) {
            false
        }
    }
}
