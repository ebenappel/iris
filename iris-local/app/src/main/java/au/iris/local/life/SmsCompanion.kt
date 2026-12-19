package au.iris.local.life

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

data class SmsSummaryItem(
    val id: String,
    val address: String,
    val preview: String,
    val dateMillis: Long,
    val isInbox: Boolean,
)

data class SmsReadResult(
    val messages: List<SmsSummaryItem>,
    val permissionGranted: Boolean,
    val statusNote: String,
)

data class SmsDraftPreview(
    val recipient: String,
    val body: String,
)

data class SmsSendOutcome(
    val sentDirectly: Boolean,
    val openedComposerFallback: Boolean,
    val message: String,
)

/**
 * SMS Companion (strictly Tier C: always preview + confirm).
 *
 * Iris Local does not declare READ_SMS or SEND_SMS, so Google Play Protect lets the
 * sideloaded app install. Messages are never read, and a send only opens the system
 * Messages app with the draft ready; the person taps Send there.
 */
object SmsCompanion {

    fun hasReadSmsPermission(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = false

    fun hasSendSmsPermission(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = false

    fun restrictedSettingsGuideText(): String {
        return "Iris Local does not read your text messages and cannot send them by itself. " +
            "It opens your Messages app with the draft ready, and you tap Send there."
    }

    fun openAppInfoSettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun readRecentSmsSummaries(@Suppress("UNUSED_PARAMETER") context: Context, limit: Int = 15): SmsReadResult {
        return SmsReadResult(
            messages = emptyList(),
            permissionGranted = false,
            statusNote = "Reading text messages is not available in this build.",
        )
    }

    /**
     * Confirmed send: opens the system Messages app pre-filled via ACTION_SENDTO.
     * Nothing is sent until the person taps Send there.
     */
    fun sendConfirmedSms(context: Context, draft: SmsDraftPreview): SmsSendOutcome {
        val number = draft.recipient.trim()
        val body = draft.body.trim()
        if (number.isEmpty() || body.isEmpty()) {
            return SmsSendOutcome(
                sentDirectly = false,
                openedComposerFallback = false,
                message = "Please enter both a phone number and a message.",
            )
        }

        val intentResult = runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }

        return if (intentResult.isSuccess) {
            SmsSendOutcome(
                sentDirectly = false,
                openedComposerFallback = true,
                message = "Opened your Messages app with the draft ready for $number.",
            )
        } else {
            SmsSendOutcome(
                sentDirectly = false,
                openedComposerFallback = false,
                message = "Could not open an SMS app on this device.",
            )
        }
    }
}
