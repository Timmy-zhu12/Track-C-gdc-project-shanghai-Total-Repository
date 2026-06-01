package com.cardioconsult.service

import android.app.Service
import android.content.Intent
import android.os.FileObserver
import android.os.IBinder
import com.cardioconsult.data.StudyExportImporter
import java.io.File

class FileObserverService : Service() {
    private val observers = mutableListOf<FileObserver>()

    override fun onCreate() {
        super.onCreate()
        startWatchingExports()
    }

    override fun onDestroy() {
        observers.forEach { it.stopWatching() }
        observers.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startWatchingExports() {
        val flags = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO or FileObserver.CREATE
        StudyExportImporter.exportDirectories(this).forEach { dir ->
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                if (!dir.exists() || !dir.isDirectory) return@runCatching
                val observer = object : FileObserver(dir.absolutePath, flags) {
                    override fun onEvent(event: Int, path: String?) {
                        if (path.isNullOrBlank()) return
                        val file = File(dir, path)
                        if (file.extension.equals("json", ignoreCase = true)) {
                            sendBroadcast(
                                Intent(ACTION_STUDY_EXPORT_READY)
                                    .setPackage(packageName)
                                    .putExtra(EXTRA_JSON_PATH, file.absolutePath)
                            )
                        }
                    }
                }
                observer.startWatching()
                observers += observer
            }
        }
    }

    companion object {
        const val ACTION_STUDY_EXPORT_READY = "com.cardioconsult.STUDY_EXPORT_READY"
        const val EXTRA_JSON_PATH = "json_path"
    }
}
