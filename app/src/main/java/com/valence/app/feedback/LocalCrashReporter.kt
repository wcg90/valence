package com.valence.app.feedback

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object LocalCrashReporter {
    private const val DIAGNOSTICS_DIR = "diagnostics"
    private const val CRASH_FILE_NAME = "last_crash.txt"

    private val installed = AtomicBoolean(false)

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sanitized = FeedbackDiagnostics.formatSanitizedCrash(
                    threadName = thread.name,
                    throwable = throwable,
                )
                val file = crashFile(appContext)
                file.parentFile?.mkdirs()
                file.writeText(sanitized, Charsets.UTF_8)
            } catch (_: Throwable) {
                // Never interfere with default crash handling.
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun readLastCrash(context: Context): String? = runCatching {
        val file = crashFile(context.applicationContext)
        if (!file.exists()) return@runCatching null
        file.readText(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun clearLastCrash(context: Context) {
        runCatching {
            val file = crashFile(context.applicationContext)
            if (file.exists()) file.delete()
        }
    }

    fun collectMetadata(
        context: Context,
        appName: String,
        extraLines: List<Pair<String, String>> = emptyList(),
    ): DiagnosticsMetadata {
        val packageInfo = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val versionName = packageInfo?.versionName ?: "unknown"
        val versionCode = packageInfo?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 0L
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceModel = when {
            manufacturer.isEmpty() -> model.ifEmpty { "Unknown" }
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model".trim()
        }
        return DiagnosticsMetadata(
            appName = appName,
            versionName = versionName,
            versionCode = versionCode,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            deviceModel = deviceModel,
            extraLines = extraLines,
        )
    }

    private fun crashFile(context: Context): File =
        File(File(context.filesDir, DIAGNOSTICS_DIR), CRASH_FILE_NAME)
}
