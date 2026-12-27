package com.valence.app.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackDiagnosticsTest {

    private val sampleMetadata = DiagnosticsMetadata(
        appName = "Valence",
        versionName = "1.2.3",
        versionCode = 42L,
        androidRelease = "16",
        sdkInt = 36,
        deviceModel = "Google Pixel 9",
        extraLines = listOf("Locale" to "en-US"),
    )

    @Test
    fun formatSanitizedCrash_omitsMessagesAndPreservesCauseChainAndFrames() {
        val rootCause = IllegalArgumentException("Rosuvastatin 20mg sensitive dose")
        val outer = IllegalStateException("private note about user mood", rootCause)

        val formatted = FeedbackDiagnostics.formatSanitizedCrash(
            threadName = "main",
            throwable = outer,
            timestampUtcIso = "2026-12-27T18:00:00Z",
        )

        assertFalse(formatted.contains("Rosuvastatin"))
        assertFalse(formatted.contains("private note"))
        assertTrue(formatted.contains("Timestamp: 2026-12-27T18:00:00Z"))
        assertTrue(formatted.contains("Thread: main"))
        assertTrue(formatted.contains("Exception: java.lang.IllegalStateException"))
        assertTrue(formatted.contains("Caused by: java.lang.IllegalArgumentException"))
        assertTrue(formatted.contains("  at "))
    }

    @Test
    fun buildDiagnosticsText_respectsIncludeCrashLogFlag() {
        val crash = "Exception: java.lang.RuntimeException\n  at com.example.Foo.bar(Foo.kt:12)"

        val withCrash = FeedbackDiagnostics.buildDiagnosticsText(
            metadata = sampleMetadata,
            lastCrashLog = crash,
            includeCrashLog = true,
        )
        val withoutCrash = FeedbackDiagnostics.buildDiagnosticsText(
            metadata = sampleMetadata,
            lastCrashLog = crash,
            includeCrashLog = false,
        )

        assertTrue(withCrash.contains("App: Valence"))
        assertTrue(withCrash.contains("Version: 1.2.3 (build 42)"))
        assertTrue(withCrash.contains("Locale: en-US"))
        assertTrue(withCrash.contains("--- Last Crash Log (Sanitized) ---"))
        assertTrue(withCrash.contains("java.lang.RuntimeException"))

        assertFalse(withoutCrash.contains("Last Crash Log"))
        assertFalse(withoutCrash.contains("RuntimeException"))
    }

    @Test
    fun buildBugReportGitHubUrl_targetsTemplateAndTruncatesHugeLogs() {
        val hugeCrash = (1..200).joinToString("\n") {
            "  at com.example.VeryLongClassNameForTestingTruncation.someLongMethodName$it(VeryLongFileName.kt:$it)"
        }
        val url = FeedbackDiagnostics.buildBugReportGitHubUrl(
            repoName = "valence",
            metadata = sampleMetadata,
            lastCrashLog = hugeCrash,
            includeCrashLog = true,
        )

        assertTrue(url.startsWith("https://github.com/wcg90/valence/issues/new?template=bug_report.yml&diagnostics="))
        assertTrue("Expected URL <= ${FeedbackDiagnostics.MAX_GITHUB_URL_LENGTH}, was ${url.length}", url.length <= FeedbackDiagnostics.MAX_GITHUB_URL_LENGTH)
        assertTrue(url.contains("truncated"))
    }

    @Test
    fun buildFeatureRequestGitHubUrl_targetsTemplateWithoutCrashLog() {
        val url = FeedbackDiagnostics.buildFeatureRequestGitHubUrl(
            repoName = "valence",
            metadata = sampleMetadata,
        )

        assertTrue(url.startsWith("https://github.com/wcg90/valence/issues/new?template=feature_request.yml&diagnostics="))
        assertFalse(url.contains("Last%20Crash%20Log"))
    }

    @Test
    fun buildMailtoUris_targetSupportEmailAndUsePercent20Encoding() {
        val bugMailto = FeedbackDiagnostics.buildBugReportMailtoUri(
            metadata = sampleMetadata,
            lastCrashLog = "Exception: java.lang.NullPointerException",
            includeCrashLog = true,
        )
        val featureMailto = FeedbackDiagnostics.buildFeatureRequestMailtoUri(
            metadata = sampleMetadata,
        )

        assertTrue(bugMailto.startsWith("mailto:gentry.will+apps@gmail.com?subject="))
        val bugQuery = bugMailto.substringAfter('?')
        assertFalse("Bug mailto query must not contain raw '+': $bugQuery", bugQuery.contains('+'))
        assertTrue(bugQuery.contains("%20"))
        assertTrue(bugQuery.contains("NullPointerException"))

        assertTrue(featureMailto.startsWith("mailto:gentry.will+apps@gmail.com?subject="))
        val featureQuery = featureMailto.substringAfter('?')
        assertFalse("Feature mailto query must not contain raw '+': $featureQuery", featureQuery.contains('+'))
        assertTrue(featureQuery.contains("%20"))
        assertFalse(featureQuery.contains("Last%20Crash%20Log"))

        assertEquals("hello%20world", FeedbackDiagnostics.percentEncode("hello world"))
    }
}
