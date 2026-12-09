package com.nooralislam.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nooralislam.app.MainActivity
import com.nooralislam.app.R
import com.nooralislam.app.data.ADHAN_SOUNDS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AdhanForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "noor_adhan_playback_v3"
        const val NOTIF_ID = 7101

        const val ACTION_PLAY_ADHAN = "com.nooralislam.app.ACTION_PLAY_ADHAN"
        const val ACTION_PLAY_SALAWAT = "com.nooralislam.app.ACTION_PLAY_SALAWAT"
        const val ACTION_STOP_ALERT = "com.nooralislam.app.ACTION_STOP_ALERT"

        const val EXTRA_SOUND_ID = "extra_sound_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_PHRASE = "extra_phrase"

        private val _isPlaying = MutableStateFlow(false)
        val isPlaying: StateFlow<Boolean> = _isPlaying

        fun startAdhan(context: Context, soundId: String, title: String, body: String) {
            val intent = Intent(context, AdhanForegroundService::class.java).apply {
                action = ACTION_PLAY_ADHAN
                putExtra(EXTRA_SOUND_ID, soundId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startSalawatVoice(context: Context, title: String, phrase: String) {
            val intent = Intent(context, AdhanForegroundService::class.java).apply {
                action = ACTION_PLAY_SALAWAT
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, phrase)
                putExtra(EXTRA_PHRASE, phrase)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopPlayback(context: Context) {
            runCatching {
                val intent = Intent(context, AdhanForegroundService::class.java).apply {
                    action = ACTION_STOP_ALERT
                }
                context.startService(intent)
            }
            _isPlaying.value = false
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stopAllAndFinish() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP_ALERT) {
            stopAllAndFinish()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "نور الإسلام"
        val body = intent?.getStringExtra(EXTRA_BODY)
            ?: intent?.getStringExtra(EXTRA_PHRASE)
            ?: "صلِّ على محمد ﷺ"

        val notif = buildForegroundNotification(title, body)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        releaseAudioAndWakeLock()
        acquireWakeLock()
        requestAlarmAudioFocus()
        _isPlaying.value = true

        if (action == ACTION_PLAY_SALAWAT) {
            val phrase = intent?.getStringExtra(EXTRA_PHRASE).orEmpty()
            val rawRes = R.raw.salawat_human_1
            playRawResource(rawRes, maxDurationMs = 45_000L)
        } else {
            val soundId = intent?.getStringExtra(EXTRA_SOUND_ID) ?: "makkah"
            val option = ADHAN_SOUNDS.find { it.id == soundId } ?: ADHAN_SOUNDS.first()
            playRawResource(option.rawResId, maxDurationMs = 260_000L)
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "تشغيل الأذان وصوت الصلاة على النبي",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "تشغيل الأذان والتذكير البشري في الخلفية وقفل الشاشة مع زر كتم فوري"
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setSound(null, null)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildForegroundNotification(title: String, body: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val muteIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, AdhanForegroundService::class.java).apply { action = ACTION_STOP_ALERT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.noor_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_lock_silent_mode, "كتم الصوت", muteIntent)
            .build()
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NoorAlIslam:AdhanPlaybackWakeLock")
            wl.setReferenceCounted(false)
            wl.acquire(270_000L)
            wakeLock = wl
        }
    }

    private fun requestAlarmAudioFocus() {
        runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                am.requestAudioFocus(req)
                focusRequest = req
            }
        }
    }

    private fun playRawResource(rawResId: Int, maxDurationMs: Long) {
        try {
            val afd = resources.openRawResourceFd(rawResId)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { stopAllAndFinish() }
            mp.setOnErrorListener { _, _, _ ->
                stopAllAndFinish()
                true
            }
            mp.prepareAsync()
            mediaPlayer = mp
            mainHandler.postDelayed(autoStopRunnable, maxDurationMs)
        } catch (_: Exception) {
            stopAllAndFinish()
        }
    }

    private fun releaseAudioAndWakeLock() {
        mainHandler.removeCallbacks(autoStopRunnable)
        mediaPlayer?.let {
            runCatching {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req ->
                runCatching {
                    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.abandonAudioFocusRequest(req)
                }
            }
        }
        focusRequest = null

        wakeLock?.let { wl ->
            runCatching { if (wl.isHeld) wl.release() }
        }
        wakeLock = null
    }

    private fun stopAllAndFinish() {
        releaseAudioAndWakeLock()
        _isPlaying.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseAudioAndWakeLock()
        _isPlaying.value = false
        super.onDestroy()
    }
}
