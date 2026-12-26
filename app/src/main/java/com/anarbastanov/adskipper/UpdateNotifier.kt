package com.anarbastanov.adskipper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri

class UpdateNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    val isAllowed: Boolean
        get() {
            val channel = manager.getNotificationChannel(CHANNEL_ID)
            return manager.areNotificationsEnabled() &&
                channel?.importance != NotificationManager.IMPORTANCE_NONE
        }

    /** Announces [version] and returns whether the user has allowed that. */
    fun notify(version: Version): Boolean {
        if (!isAllowed) return false

        createChannel()
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.notification_icon)
                .setContentTitle(context.getString(R.string.update_notification_title, version))
                .setContentText(context.getString(R.string.update_notification_text))
                .setContentIntent(openReleasePage())
                .setAutoCancel(true)
                .build(),
        )
        return true
    }

    private fun createChannel() {
        val name = context.getString(R.string.section_updates)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun openReleasePage(): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GitHubReleases.LATEST_RELEASE_PAGE))
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val CHANNEL_ID = "updates"
        const val NOTIFICATION_ID = 1
    }
}
