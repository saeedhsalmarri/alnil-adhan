package com.alnil.adhan.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.alnil.adhan.MainActivity
import com.alnil.adhan.R
import com.alnil.adhan.model.AppLanguage
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.util.LocaleContextHelper

object AdhanNotificationHelper {

    const val CHANNEL_ID_ADHAN_PLAYBACK = "alnil_adhan_playback_v1"
    const val CHANNEL_ID_IQAMAH_ALERT = "alnil_iqamah_alert_v1"
    const val NOTIFICATION_ID_PLAYBACK = 4001
    const val NOTIFICATION_ID_IQAMAH = 4002

    fun ensureChannels(context: Context, savedLanguage: AppLanguage? = null) {
        val localized = LocaleContextHelper.localizedContext(context, savedLanguage)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val adhanChannel = NotificationChannel(
            CHANNEL_ID_ADHAN_PLAYBACK,
            localized.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = localized.getString(R.string.notification_channel_desc)
            // Keep channel sound null because AdhanPlaybackService plays audio directly via MediaPlayer
            setSound(null, null)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        manager.createNotificationChannel(adhanChannel)

        val iqamahChannel = NotificationChannel(
            CHANNEL_ID_IQAMAH_ALERT,
            localized.getString(R.string.iqamah_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = localized.getString(R.string.iqamah_notification_channel_desc)
            // Keep channel sound null so Iqamah playback respects Alarm/Media channel and Vibrate-only mode
            setSound(null, null)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        manager.createNotificationChannel(iqamahChannel)
    }

    fun buildPlaybackNotification(
        context: Context,
        prayerType: PrayerType,
        isTest: Boolean,
        savedLanguage: AppLanguage? = null
    ): Notification {
        ensureChannels(context, savedLanguage)
        val localized = LocaleContextHelper.localizedContext(context, savedLanguage)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP_ADHAN
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prayerLabel = localizedPrayerName(localized, prayerType)
        val title = if (isTest) {
            localized.getString(R.string.notification_test_adhan_title)
        } else {
            localized.getString(R.string.notification_adhan_title, prayerLabel)
        }
        val body = if (isTest) {
            localized.getString(R.string.notification_test_adhan_body)
        } else {
            localized.getString(R.string.notification_adhan_body, prayerLabel)
        }

        return NotificationCompat.Builder(context, CHANNEL_ID_ADHAN_PLAYBACK)
            .setSmallIcon(R.drawable.ic_mosque_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_mosque_notification,
                localized.getString(R.string.action_stop_adhan),
                stopPendingIntent
            )
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun buildIqamahNotification(
        context: Context,
        prayerType: PrayerType,
        isTest: Boolean,
        savedLanguage: AppLanguage? = null,
        isOngoing: Boolean = true
    ): Notification {
        ensureChannels(context, savedLanguage)
        val localized = LocaleContextHelper.localizedContext(context, savedLanguage)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            2,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP_IQAMAH
        }
        val dismissPendingIntent = PendingIntent.getService(
            context,
            3,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prayerLabel = localizedPrayerName(localized, prayerType)
        val title = if (isTest) {
            localized.getString(R.string.notification_test_iqamah_title)
        } else {
            localized.getString(R.string.notification_iqamah_title, prayerLabel)
        }
        val body = if (isTest) {
            localized.getString(R.string.notification_test_iqamah_body)
        } else {
            localized.getString(R.string.notification_iqamah_body, prayerLabel)
        }

        return NotificationCompat.Builder(context, CHANNEL_ID_IQAMAH_ALERT)
            .setSmallIcon(R.drawable.ic_mosque_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(isOngoing)
            .setAutoCancel(!isOngoing)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_mosque_notification,
                localized.getString(R.string.action_dismiss_iqamah),
                dismissPendingIntent
            )
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun localizedPrayerName(localizedContext: Context, prayerType: PrayerType): String {
        val resId = when (prayerType) {
            PrayerType.FAJR -> R.string.prayer_fajr
            PrayerType.SUNRISE -> R.string.prayer_sunrise
            PrayerType.DHUHR -> R.string.prayer_dhuhr
            PrayerType.ASR -> R.string.prayer_asr
            PrayerType.MAGHRIB -> R.string.prayer_maghrib
            PrayerType.ISHA -> R.string.prayer_isha
        }
        return localizedContext.getString(resId)
    }
}
