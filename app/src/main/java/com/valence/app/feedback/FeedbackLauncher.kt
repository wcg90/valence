package com.valence.app.feedback

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object FeedbackLauncher {

    fun openUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            copyToClipboard(
                context = context,
                label = "Feedback Link",
                text = url,
                toastMessage = "No browser found — link copied to clipboard",
            )
        } catch (_: Throwable) {
            copyToClipboard(
                context = context,
                label = "Feedback Link",
                text = url,
                toastMessage = "Could not open browser — link copied to clipboard",
            )
        }
    }

    fun openEmail(context: Context, mailtoUri: String, fallbackCopyText: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(mailtoUri)).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            copyToClipboard(
                context = context,
                label = "Feedback Report",
                text = "To: ${FeedbackDiagnostics.SUPPORT_EMAIL}\n\n$fallbackCopyText",
                toastMessage = "No email app found — report copied to clipboard",
            )
        } catch (_: Throwable) {
            copyToClipboard(
                context = context,
                label = "Feedback Report",
                text = "To: ${FeedbackDiagnostics.SUPPORT_EMAIL}\n\n$fallbackCopyText",
                toastMessage = "Could not open email app — report copied to clipboard",
            )
        }
    }

    fun copyToClipboard(
        context: Context,
        label: String,
        text: String,
        toastMessage: String = "Diagnostics copied to clipboard",
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}
