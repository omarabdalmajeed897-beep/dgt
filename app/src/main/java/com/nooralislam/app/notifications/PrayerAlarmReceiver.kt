package com.nooralislam.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.nooralislam.app.MainActivity
import com.nooralislam.app.R
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.PrayerLogStatus
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.widget.PrayerWidgetProvider

class PrayerAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PRE_PRAYER_ALARM = "com.nooralislam.app.ACTION_PRE_PRAYER_ALARM"
        const val ACTION_POST_PRAYER_CHECKIN = "com.nooralislam.app.ACTION_POST_PRAYER_CHECKIN"
        const val ACTION_LOG_PRAYER_FROM_NOTIF = "com.nooralislam.app.ACTION_LOG_PRAYER_FROM_NOTIF"
        const val ACTION_SALAWAT_REMINDER = "com.nooralislam.app.ACTION_SALAWAT_REMINDER"
        const val ACTION_MUTE_ADHAN = "com.nooralislam.app.ACTION_MUTE_ADHAN"

        const val EXTRA_PRAYER_KEY = "extra_prayer_key"
        const val EXTRA_STATUS_KEY = "extra_status_key"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_TIME_TEXT = "extra_time_text"

        const val CHANNEL_ALERTS = "noor_prayer_alerts_v3"
        const val CHANNEL_CHECKIN = "noor_prayer_checkin_v3"
        const val CHANNEL_SALAWAT = "noor_salawat_v3"

        val SALAWAT_PHRASES = listOf(
            "صلِّ على محمد ﷺ"
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = runCatching {
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NoorAlIslam:AlarmReceiverWakeLock").apply {
                setReferenceCounted(false)
                acquire(25_000L)
            }
        }.getOrNull()

        try {
            ensureChannels(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            when (intent.action) {
                ACTION_MUTE_ADHAN -> {
                    AdhanForegroundService.stopPlayback(context)
                    PrayerWidgetProvider.updateAllWidgets(context)
                }

                ACTION_PRE_PRAYER_ALARM -> {
                    val prefs = AppStateStore.loadPrefs(context)
                    val pKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
                    val timeText = intent.getStringExtra(EXTRA_TIME_TEXT) ?: ""
                    val pName = PrayerQiblaMath.PRAYER_NAMES_AR[pKey] ?: pKey
                    val title = if (prefs.notifyBeforeMinutes > 0) "تنبيه قبل أذان $pName" else "حان الآن موعد أذان $pName"
                    val body = if (prefs.notifyBeforeMinutes > 0) {
                        "تبقى ${prefs.notifyBeforeMinutes} دقيقة على أذان $pName ($timeText)."
                    } else {
                        "حان الآن وقت صلاة $pName ($timeText) — حيّ على الصلاة."
                    }

                    val serviceStarted = runCatching {
                        if (prefs.playAdhanSound) {
                            AdhanForegroundService.startAdhan(context, prefs.adhanSoundId, title, body)
                        }
                        true
                    }.getOrDefault(false)

                    if (!serviceStarted || !prefs.playAdhanSound) {
                        val mutePi = PendingIntent.getBroadcast(
                            context, 701,
                            Intent(context, PrayerAlarmReceiver::class.java).apply { action = ACTION_MUTE_ADHAN },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val openPi = PendingIntent.getActivity(
                            context, 702, Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                            .setSmallIcon(R.drawable.noor_logo)
                            .setContentTitle(title)
                            .setContentText(body)
                            .setCategory(NotificationCompat.CATEGORY_ALARM)
                            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                            .setPriority(NotificationCompat.PRIORITY_MAX)
                            .setAutoCancel(true)
                            .setContentIntent(openPi)
                            .addAction(android.R.drawable.ic_lock_silent_mode, "كتم الأذان", mutePi)
                            .build()
                        runCatching { nm.notify(7200 + pKey.hashCode(), notif) }
                    }
                    NotificationScheduler.rescheduleAll(context)
                    PrayerWidgetProvider.updateAllWidgets(context)
                }

                ACTION_POST_PRAYER_CHECKIN -> {
                    val prefs = AppStateStore.loadPrefs(context)
                    if (!prefs.postPrayerCheckInEnabled) return
                    val pKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
                    val fard = FardPrayerKey.fromKey(pKey) ?: return
                    val todayMap = AppStateStore.getTodayPrayers(context)
                    if (todayMap[fard.key] != null && todayMap[fard.key] != PrayerLogStatus.NONE) {
                        return
                    }
                    val notifId = 7400 + fard.ordinal
                    val timeText = intent.getStringExtra(EXTRA_TIME_TEXT) ?: ""
                    val title = "هل صليت صلاة ${fard.labelAr}؟"
                    val body = "مرّ ${prefs.postPrayerCheckInMinutes} دقيقة على صلاة ${fard.labelAr} ($timeText) — سجّلها بضغطة واحدة في الإحصائيات."

                    fun buildActionIntent(status: PrayerLogStatus, reqCode: Int): PendingIntent {
                        val i = Intent(context, PrayerAlarmReceiver::class.java).apply {
                            action = ACTION_LOG_PRAYER_FROM_NOTIF
                            putExtra(EXTRA_PRAYER_KEY, fard.key)
                            putExtra(EXTRA_STATUS_KEY, status.key)
                            putExtra(EXTRA_NOTIF_ID, notifId)
                        }
                        return PendingIntent.getBroadcast(
                            context, reqCode, i,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    }

                    val openPi = PendingIntent.getActivity(
                        context, 750, Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val notif = NotificationCompat.Builder(context, CHANNEL_CHECKIN)
                        .setSmallIcon(R.drawable.noor_logo)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true)
                        .setContentIntent(openPi)
                        .addAction(android.R.drawable.checkbox_on_background, "في وقتها", buildActionIntent(PrayerLogStatus.ON_TIME, 610 + fard.ordinal * 3))
                        .addAction(android.R.drawable.ic_menu_recent_history, "متأخرة", buildActionIntent(PrayerLogStatus.LATE, 611 + fard.ordinal * 3))
                        .addAction(android.R.drawable.ic_delete, "لم أصلِّ", buildActionIntent(PrayerLogStatus.MISSED, 612 + fard.ordinal * 3))
                        .build()
                    runCatching { nm.notify(notifId, notif) }
                    NotificationScheduler.rescheduleAll(context)
                }

                ACTION_LOG_PRAYER_FROM_NOTIF -> {
                    val pKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
                    val sKey = intent.getStringExtra(EXTRA_STATUS_KEY) ?: return
                    val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 0)
                    val fard = FardPrayerKey.fromKey(pKey) ?: return
                    val status = PrayerLogStatus.fromKey(sKey)
                    AppStateStore.setPrayerStatus(context, fard, status)
                    if (notifId != 0) runCatching { nm.cancel(notifId) }
                    PrayerWidgetProvider.updateAllWidgets(context)
                }

                ACTION_SALAWAT_REMINDER -> {
                    val prefs = AppStateStore.loadPrefs(context)
                    if (!prefs.salawatEnabled) return
                    val idx = ((System.currentTimeMillis() / 60000L) % SALAWAT_PHRASES.size).toInt()
                    val phrase = SALAWAT_PHRASES[idx]
                    val title = "تذكير بالصلاة على النبي ﷺ"

                    val serviceStarted = runCatching {
                        if (prefs.salawatPlayVoice) {
                            AdhanForegroundService.startSalawatVoice(context, title, phrase)
                        }
                        true
                    }.getOrDefault(false)

                    if (!serviceStarted || !prefs.salawatPlayVoice) {
                        val mutePi = PendingIntent.getBroadcast(
                            context, 801,
                            Intent(context, PrayerAlarmReceiver::class.java).apply { action = ACTION_MUTE_ADHAN },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val openPi = PendingIntent.getActivity(
                            context, 802, Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val notif = NotificationCompat.Builder(context, CHANNEL_SALAWAT)
                            .setSmallIcon(R.drawable.noor_logo)
                            .setContentTitle(title)
                            .setContentText(phrase)
                            .setStyle(NotificationCompat.BigTextStyle().bigText(phrase))
                            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setAutoCancel(true)
                            .setContentIntent(openPi)
                            .addAction(android.R.drawable.ic_lock_silent_mode, "كتم الصوت", mutePi)
                            .build()
                        runCatching { nm.notify(7301, notif) }
                    }
                    NotificationScheduler.rescheduleAll(context)
                }
            }
        } finally {
            wakeLock?.let { runCatching { if (it.isHeld) it.release() } }
        }
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val alarmAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            if (nm.getNotificationChannel(CHANNEL_ALERTS) == null) {
                val makkahUri = Uri.parse("android.resource://${context.packageName}/${R.raw.adhan_makkah}")
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ALERTS, "تنبيهات الأذان", NotificationManager.IMPORTANCE_HIGH).apply {
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                        setSound(makkahUri, alarmAttrs)
                    }
                )
            }
            if (nm.getNotificationChannel(CHANNEL_CHECKIN) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_CHECKIN, "متابعة هل صليت؟ (بعد ثلث ساعة)", NotificationManager.IMPORTANCE_HIGH).apply {
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    }
                )
            }
            if (nm.getNotificationChannel(CHANNEL_SALAWAT) == null) {
                val salawatUri = Uri.parse("android.resource://${context.packageName}/${R.raw.salawat_human_1}")
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_SALAWAT, "تذكير الصلاة على النبي ﷺ", NotificationManager.IMPORTANCE_HIGH).apply {
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                        setSound(salawatUri, alarmAttrs)
                    }
                )
            }
        }
    }
}
