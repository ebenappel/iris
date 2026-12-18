package au.iris.local.tools

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import kotlin.math.roundToInt

class DeviceControlExecutor(
    private val context: Context,
    private val onWindowBrightnessRequested: (Float) -> Unit = {},
) {
    private val appContext = context.applicationContext

    fun setTorch(enabled: Boolean): ToolExecutionResult {
        return try {
            val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return ToolExecutionResult(
                    success = false,
                    message = "Camera torch service is not available on this device.",
                )
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                return ToolExecutionResult(
                    success = false,
                    message = "No torch flash was found on this device.",
                )
            }
            cameraManager.setTorchMode(cameraId, enabled)
            ToolExecutionResult(
                success = true,
                message = if (enabled) "Torch turned on." else "Torch turned off.",
            )
        } catch (_: Exception) {
            ToolExecutionResult(
                success = false,
                message = "Could not change the torch right now.",
            )
        }
    }

    fun setDoNotDisturb(enabled: Boolean): ToolExecutionResult {
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return ToolExecutionResult(
                    success = false,
                    message = "Notification policy service is not available on this device.",
                )
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            return try {
                val settingsIntent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(settingsIntent)
                ToolExecutionResult(
                    success = false,
                    message = "Do Not Disturb access isn't granted yet. Opened Notification Policy settings so you can allow Iris Local.",
                )
            } catch (_: ActivityNotFoundException) {
                ToolExecutionResult(
                    success = false,
                    message = "Do Not Disturb access isn't granted, and settings could not be opened.",
                )
            }
        }
        return try {
            val filter = if (enabled) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            notificationManager.setInterruptionFilter(filter)
            ToolExecutionResult(
                success = true,
                message = if (enabled) "Do Not Disturb turned on." else "Do Not Disturb turned off.",
            )
        } catch (_: SecurityException) {
            ToolExecutionResult(
                success = false,
                message = "Do Not Disturb permission was denied by the system.",
            )
        }
    }

    fun setMediaVolume(levelPercent: Int): ToolExecutionResult {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ToolExecutionResult(
                success = false,
                message = "Audio service is not available on this device.",
            )
        val clampedPercent = levelPercent.coerceIn(0, 100)
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxVolume <= 0) {
            return ToolExecutionResult(
                success = false,
                message = "Media volume control is not available on this device.",
            )
        }
        val targetIndex = ((clampedPercent / 100f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
        audioManager.setStreamVolume(
            AudioManager.STREAM_MUSIC,
            targetIndex,
            AudioManager.FLAG_SHOW_UI,
        )
        val label = if (clampedPercent == 0) {
            "Media volume muted."
        } else {
            "Media volume set to $clampedPercent%."
        }
        return ToolExecutionResult(success = true, message = label)
    }

    fun setScreenBrightness(levelPercent: Int): ToolExecutionResult {
        val clampedPercent = levelPercent.coerceIn(5, 100)
        val normalized = (clampedPercent / 100f).coerceIn(0.05f, 1.0f)
        onWindowBrightnessRequested(normalized)
        return ToolExecutionResult(
            success = true,
            message = "Screen brightness adjusted to $clampedPercent% for this window.",
        )
    }

    fun openDialer(rawPhoneNumber: String, displayLabel: String = rawPhoneNumber): ToolExecutionResult {
        val sanitised = sanitisePhoneNumber(rawPhoneNumber)
        if (sanitised.isEmpty()) {
            return ToolExecutionResult(
                success = false,
                message = "No valid phone number was found to pre-fill.",
            )
        }
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitised")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            appContext.startActivity(dialIntent)
            ToolExecutionResult(
                success = true,
                message = "Opened phone dialler pre-filled with $displayLabel.",
            )
        } catch (_: ActivityNotFoundException) {
            ToolExecutionResult(
                success = false,
                message = "No phone dialler app was found on this device.",
            )
        }
    }

    fun navigateMaps(destination: String): ToolExecutionResult {
        val cleaned = destination.trim()
        if (cleaned.isEmpty()) {
            return ToolExecutionResult(
                success = false,
                message = "Please specify a destination for Maps navigation.",
            )
        }
        val encoded = Uri.encode(cleaned)
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            appContext.startActivity(navIntent)
            ToolExecutionResult(
                success = true,
                message = "Opened Maps navigation to $cleaned.",
            )
        } catch (_: ActivityNotFoundException) {
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                appContext.startActivity(geoIntent)
                ToolExecutionResult(
                    success = true,
                    message = "Opened map search for $cleaned.",
                )
            } catch (_: ActivityNotFoundException) {
                ToolExecutionResult(
                    success = false,
                    message = "No maps app was found on this device.",
                )
            }
        }
    }

    companion object {
        fun sanitisePhoneNumber(raw: String): String {
            return raw.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        }
    }
}
