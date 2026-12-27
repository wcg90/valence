package com.valence.app.feedback

import java.net.URLEncoder
import java.time.Instant

data class DiagnosticsMetadata(
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val androidRelease: String,
    val sdkInt: Int,
    val deviceModel: String,
    val extraLines: List<Pair<String, String>> = emptyList(),
)

object FeedbackDiagnostics {
    const val SUPPORT_EMAIL = "gentry.will+apps@gmail.com"
    const val GITHUB_OWNER = "wcg90"
    const val MAX_STACK_FRAMES = 25
    const val MAX_CAUSE_DEPTH = 3
    const val MAX_GITHUB_URL_LENGTH = 1900

    private const val TRUNCATION_NOTE = "\n[truncated — use Copy Diagnostics in app for full log]"

    /**
     * Formats an uncaught exception strictly without reading or emitting any
     * exception message text, preventing accidental leakage of user content.
     */
    fun formatSanitizedCrash(
        threadName: String,
        throwable: Throwable,
        timestampUtcIso: String = Instant.now().toString(),
    ): String = buildString {
        val safeThread = threadName.trim().ifEmpty { "unknown" }.take(64)
        appendLine("Timestamp: $timestampUtcIso")
        appendLine("Thread: $safeThread")

        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth <= MAX_CAUSE_DEPTH) {
            if (depth > 0) {
                appendLine("Caused by: ${current.javaClass.name}")
            } else {
                appendLine("Exception: ${current.javaClass.name}")
            }
            val frames = current.stackTrace
            val limit = minOf(frames.size, MAX_STACK_FRAMES)
            for (i in 0 until limit) {
                val frame = frames[i]
                val file = frame.fileName ?: "UnknownSource"
                val line = if (frame.lineNumber >= 0) frame.lineNumber.toString() else "?"
                appendLine("  at ${frame.className}.${frame.methodName}($file:$line)")
            }
            if (frames.size > limit) {
                appendLine("  ... (+${frames.size - limit} more frames)")
            }
            val next = current.cause
            if (next === current) break
            current = next
            depth += 1
        }
        if (current != null && current.cause != null && depth > MAX_CAUSE_DEPTH) {
            appendLine("... (additional causes omitted)")
        }
    }.trimEnd()

    fun buildDiagnosticsText(
        metadata: DiagnosticsMetadata,
        lastCrashLog: String?,
        includeCrashLog: Boolean,
    ): String = buildString {
        appendLine("App: ${metadata.appName}")
        appendLine("Version: ${metadata.versionName} (build ${metadata.versionCode})")
        appendLine("Android: ${metadata.androidRelease} (API ${metadata.sdkInt})")
        appendLine("Device: ${metadata.deviceModel}")
        for ((key, value) in metadata.extraLines) {
            appendLine("$key: $value")
        }
        if (includeCrashLog && !lastCrashLog.isNullOrBlank()) {
            appendLine()
            appendLine("--- Last Crash Log (Sanitized) ---")
            append(lastCrashLog.trimEnd())
        }
    }.trimEnd()

    fun percentEncode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun buildBugReportGitHubUrl(
        repoName: String,
        metadata: DiagnosticsMetadata,
        lastCrashLog: String?,
        includeCrashLog: Boolean,
    ): String {
        val prefix = "https://github.com/$GITHUB_OWNER/$repoName/issues/new?template=bug_report.yml&diagnostics="
        val fullDiagnostics = buildDiagnosticsText(metadata, lastCrashLog, includeCrashLog)
        val fullUrl = prefix + percentEncode(fullDiagnostics)
        if (fullUrl.length <= MAX_GITHUB_URL_LENGTH) return fullUrl

        val maxBudget = (MAX_GITHUB_URL_LENGTH - prefix.length).coerceAtLeast(0)
        var low = 0
        var high = fullDiagnostics.length
        var best = ""
        while (low <= high) {
            val mid = (low + high) / 2
            val candidate = fullDiagnostics.take(mid).trimEnd() + TRUNCATION_NOTE
            val encoded = percentEncode(candidate)
            if (encoded.length <= maxBudget) {
                best = encoded
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return prefix + best
    }

    fun buildFeatureRequestGitHubUrl(
        repoName: String,
        metadata: DiagnosticsMetadata,
    ): String {
        val prefix = "https://github.com/$GITHUB_OWNER/$repoName/issues/new?template=feature_request.yml&diagnostics="
        val info = buildDiagnosticsText(metadata, lastCrashLog = null, includeCrashLog = false)
        val fullUrl = prefix + percentEncode(info)
        if (fullUrl.length <= MAX_GITHUB_URL_LENGTH) return fullUrl
        val maxBudget = (MAX_GITHUB_URL_LENGTH - prefix.length).coerceAtLeast(0)
        val trimmed = info.take((maxBudget / 3).coerceAtLeast(0))
        return prefix + percentEncode(trimmed)
    }

    fun buildBugReportMailtoUri(
        metadata: DiagnosticsMetadata,
        lastCrashLog: String?,
        includeCrashLog: Boolean,
        supportEmail: String = SUPPORT_EMAIL,
    ): String {
        val subject = "[${metadata.appName} Bug] v${metadata.versionName} (${metadata.versionCode})"
        val diagnostics = buildDiagnosticsText(metadata, lastCrashLog, includeCrashLog)
        val body = "What happened:\n\nSteps to reproduce:\n\n$diagnostics"
        return "mailto:$supportEmail?subject=${percentEncode(subject)}&body=${percentEncode(body)}"
    }

    fun buildFeatureRequestMailtoUri(
        metadata: DiagnosticsMetadata,
        supportEmail: String = SUPPORT_EMAIL,
    ): String {
        val subject = "[${metadata.appName} Feature Request] v${metadata.versionName}"
        val info = buildDiagnosticsText(metadata, lastCrashLog = null, includeCrashLog = false)
        val body = "Idea / feature request:\n\n$info"
        return "mailto:$supportEmail?subject=${percentEncode(subject)}&body=${percentEncode(body)}"
    }
}
