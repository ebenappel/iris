package au.iris.local.life

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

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
 * Sideloaded SMS Companion (strictly Tier C: always preview + confirm before sending).
 */
object SmsCompanion {

    fun hasReadSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasSendSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun restrictedSettingsGuideText(): String {
        return "Because Iris Local is sideloaded, Android may grey out SMS permissions on first request. " +
            "To enable them once: open App info → tap ⋮ (top-right) → Allow restricted settings, then return here."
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

    fun readRecentSmsSummaries(context: Context, limit: Int = 15): SmsReadResult {
        if (!hasReadSmsPermission(context)) {
            return SmsReadResult(
                messages = emptyList(),
                permissionGranted = false,
                statusNote = "READ_SMS is not enabled yet. You can grant it in Permissions or use the App info guide below.",
            )
        }

        return runCatching {
            val safeLimit = limit.coerceIn(1, 50)
            val items = mutableListOf<SmsSummaryItem>()
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)

                while (cursor.moveToNext() && items.size < safeLimit) {
                    val id = cursor.getString(idIdx).orEmpty()
                    val address = cursor.getString(addrIdx).orEmpty().ifBlank { "Unknown" }
                    val rawBody = cursor.getString(bodyIdx).orEmpty().trim()
                    val preview = if (rawBody.length > 140) rawBody.take(137) + "..." else rawBody
                    val dateMs = cursor.getLong(dateIdx)
                    val type = cursor.getInt(typeIdx)
                    items.add(
                        SmsSummaryItem(
                            id = id,
                            address = address,
                            preview = preview,
                            dateMillis = dateMs,
                            isInbox = type == Telephony.Sms.MESSAGE_TYPE_INBOX,
                        )
                    )
                }
            }
            SmsReadResult(
                messages = items,
                permissionGranted = true,
                statusNote = if (items.isEmpty()) "No recent SMS messages found." else "Loaded ${items.size} recent SMS messages.",
            )
        }.getOrElse { err ->
            SmsReadResult(
                messages = emptyList(),
                permissionGranted = true,
                statusNote = "Could not read SMS messages: ${err.message ?: "unknown error"}",
            )
        }
    }

    /**
     * Tier C confirmed send: uses SmsManager if SEND_SMS is granted, otherwise opens
     * the system SMS app pre-filled via ACTION_SENDTO.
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

        if (hasSendSmsPermission(context)) {
            val directResult = runCatching {
                val manager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                val parts = manager.divideMessage(body)
                if (parts.size > 1) {
                    manager.sendMultipartTextMessage(number, null, parts, null, null)
                } else {
                    manager.sendTextMessage(number, null, body, null, null)
                }
            }
            if (directResult.isSuccess) {
                return SmsSendOutcome(
                    sentDirectly = true,
                    openedComposerFallback = false,
                    message = "SMS sent to $number.",
                )
            }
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
