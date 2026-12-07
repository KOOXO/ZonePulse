package com.zonepulse.app.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.zonepulse.app.MainActivity
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.WeaponPatchAlert
import com.zonepulse.app.arsenal.WeaponPatchAlertType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PatchAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.patch_notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.patch_notif_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notifyPatchAlerts(
        catalogVersion: Int,
        patchId: String,
        alerts: List<WeaponPatchAlert>,
    ) {
        if (alerts.isEmpty()) return
        if (!canPostNotifications()) return

        val signature = buildString {
            append("v").append(catalogVersion).append(':').append(patchId).append(':')
            append(alerts.joinToString(",") { "${it.weaponId}:${it.alertType.name}" })
        }
        if (prefs.getString(KEY_LAST_NOTIFIED_SIGNATURE, null) == signature) {
            return
        }

        ensureChannel()

        val nerfCount = alerts.count { it.alertType == WeaponPatchAlertType.NERF }
        val buffCount = alerts.count { it.alertType == WeaponPatchAlertType.BUFF }
        val primaryAlert = alerts.firstOrNull { it.alertType == WeaponPatchAlertType.NERF } ?: alerts.first()
        val patchLabel = primaryAlert.patchLabel.ifBlank { patchId }

        val title = context.getString(R.string.patch_notif_title, patchLabel)
        val body = when {
            primaryAlert.alertType == WeaponPatchAlertType.NERF && primaryAlert.replacement != null ->
                context.getString(
                    R.string.patch_notif_nerf_body,
                    primaryAlert.weaponName,
                    primaryAlert.replacement.weaponName,
                )

            primaryAlert.alertType == WeaponPatchAlertType.NERF ->
                context.getString(
                    R.string.patch_notif_nerf_no_replacement_body,
                    primaryAlert.weaponName,
                )

            else ->
                context.getString(
                    R.string.patch_notif_buff_body,
                    primaryAlert.weaponName,
                )
        }

        val expandedBody = if (alerts.size > 1) {
            val summaryLines = alerts.take(4).joinToString("\n") { alert ->
                val tag = if (alert.alertType == WeaponPatchAlertType.NERF) "NERF" else "BUFF"
                val replacementNote = alert.replacement?.let { " → ${it.weaponName}" }.orEmpty()
                "• [$tag] ${alert.weaponName}$replacementNote"
            }
            context.getString(
                R.string.patch_notif_multi_expanded,
                nerfCount,
                buffCount,
                summaryLines,
            )
        } else {
            body
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        val posted = try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }

        if (posted) {
            prefs.edit { putString(KEY_LAST_NOTIFIED_SIGNATURE, signature) }
        }
    }

    companion object {
        const val CHANNEL_ID = "zonepulse_patch_alerts"
        private const val NOTIFICATION_ID = 4101
        private const val PREFS_NAME = "zonepulse_patch_alert_notifier"
        private const val KEY_LAST_NOTIFIED_SIGNATURE = "last_notified_signature"
    }
}
