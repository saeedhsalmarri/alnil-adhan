package com.alnil.adhan.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.alnil.adhan.R
import com.alnil.adhan.data.PreferencesRepository
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.IqamahSoundMode
import com.alnil.adhan.model.PrayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class AdhanPlaybackState(
    val isPlaying: Boolean = false,
    val prayerType: PrayerType? = null,
    val isTest: Boolean = false,
    val isIqamah: Boolean = false
)

/**
 * ForegroundService (foregroundServiceType="mediaPlayback") that plays the full Adhan
 * and Iqamah alerts reliably when the screen is locked or the device is in Doze mode.
 *
 * Uses PARTIAL_WAKE_LOCK, supports Alarm vs Media audio channels, plays bundled
 * res/raw/adhan_afasy.mp3 (Dhuhr/Asr/Maghrib/Isha), res/raw/adhan_fajr_afasy.mp3 (Fajr),
 * res/raw/takbir_afasy.mp3 (Takbir 2x), res/raw/iqamah_real.mp3 (built-in vocal Iqamah),
 * or user-imported custom MP3 files with automatic fallback to bundled raw audio.
 */
class AdhanPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        AdhanNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ADHAN -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP_IQAMAH -> {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(AdhanNotificationHelper.NOTIFICATION_ID_IQAMAH)
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_PLAY_ADHAN, ACTION_PREVIEW_ADHAN -> {
                val prayerType = PrayerType.fromId(intent.getStringExtra(EXTRA_PRAYER_ID))
                    ?: PrayerType.DHUHR
                val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)

                val notification = AdhanNotificationHelper.buildPlaybackNotification(
                    context = this,
                    prayerType = prayerType,
                    isTest = isTest
                )

                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(
                    this,
                    AdhanNotificationHelper.NOTIFICATION_ID_PLAYBACK,
                    notification,
                    serviceType
                )

                serviceScope.launch {
                    startAdhanAudio(prayerType, isTest)
                }
                return START_NOT_STICKY
            }
            ACTION_PLAY_IQAMAH -> {
                val prayerType = PrayerType.fromId(intent.getStringExtra(EXTRA_PRAYER_ID))
                    ?: PrayerType.DHUHR
                val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)

                val notification = AdhanNotificationHelper.buildIqamahNotification(
                    context = this,
                    prayerType = prayerType,
                    isTest = isTest,
                    isOngoing = true
                )

                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(
                    this,
                    AdhanNotificationHelper.NOTIFICATION_ID_IQAMAH,
                    notification,
                    serviceType
                )

                serviceScope.launch {
                    startIqamahAlert(prayerType, isTest)
                }
                return START_NOT_STICKY
            }
            else -> {
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
    }

    private suspend fun startAdhanAudio(prayerType: PrayerType, isTest: Boolean) {
        releasePlayer()
        acquireWakeLock()

        val prefs = PreferencesRepository(applicationContext).current()

        // Ensure foreground notification & channel match the persisted active language even on cold start
        val localizedNotification = AdhanNotificationHelper.buildPlaybackNotification(
            context = this,
            prayerType = prayerType,
            isTest = isTest,
            savedLanguage = prefs.appLanguage
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(AdhanNotificationHelper.NOTIFICATION_ID_PLAYBACK, localizedNotification)

        val audioAttributes = buildAudioAttributes(prefs.audioChannelMode)

        // Respect silent/vibrate mode when user explicitly chose the Media channel
        if (prefs.audioChannelMode == AudioChannelMode.MEDIA && isDeviceSilentOrVibrate()) {
            Log.i(TAG, "Device is in silent/vibrate mode and Media channel is active; skipping audio.")
            _playbackState.value = AdhanPlaybackState(isPlaying = false)
            stopPlaybackAndSelf()
            return
        }

        requestAudioFocus(audioAttributes)

        val useTakbirOnly = prefs.playbackMode == com.alnil.adhan.model.PlaybackMode.TAKBIR_TWICE
        val customPath = if (useTakbirOnly) {
            null
        } else if (prayerType.usesFajrAdhan) {
            prefs.customFajrAudioPath
        } else {
            prefs.customStandardAudioPath
        }
        val bundledRawResId = when {
            useTakbirOnly -> R.raw.takbir_afasy
            prayerType.usesFajrAdhan -> R.raw.adhan_fajr_afasy
            else -> R.raw.adhan_afasy
        }

        val player = createPreparedMediaPlayer(
            audioAttributes = audioAttributes,
            customPath = customPath,
            fallbackRawResId = bundledRawResId
        )

        if (player == null) {
            Log.e(TAG, "Failed to prepare Adhan audio player.")
            stopPlaybackAndSelf()
            return
        }

        mediaPlayer = player
        player.setOnCompletionListener {
            stopPlaybackAndSelf()
        }
        player.setOnErrorListener { _, what, extra ->
            Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
            stopPlaybackAndSelf()
            true
        }

        _playbackState.value = AdhanPlaybackState(
            isPlaying = true,
            prayerType = prayerType,
            isTest = isTest,
            isIqamah = false
        )
        player.start()
    }

    private suspend fun startIqamahAlert(prayerType: PrayerType, isTest: Boolean) {
        releasePlayer()
        acquireWakeLock()

        val prefs = PreferencesRepository(applicationContext).current()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        val isVibrateOnly = prefs.iqamahSoundMode == IqamahSoundMode.VIBRATE_ONLY
        val silentMediaFallback = prefs.audioChannelMode == AudioChannelMode.MEDIA && isDeviceSilentOrVibrate()

        if (isVibrateOnly || silentMediaFallback) {
            Log.i(TAG, "Delivering Iqamah alert in vibrate/silent notification mode.")
            triggerIqamahVibration()
            releaseWakeLock()
            _playbackState.value = AdhanPlaybackState(isPlaying = false)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            val dismissibleNotification = AdhanNotificationHelper.buildIqamahNotification(
                context = this,
                prayerType = prayerType,
                isTest = isTest,
                savedLanguage = prefs.appLanguage,
                isOngoing = false
            )
            nm?.notify(AdhanNotificationHelper.NOTIFICATION_ID_IQAMAH, dismissibleNotification)
            stopSelf()
            return
        }

        val localizedNotification = AdhanNotificationHelper.buildIqamahNotification(
            context = this,
            prayerType = prayerType,
            isTest = isTest,
            savedLanguage = prefs.appLanguage,
            isOngoing = true
        )
        nm?.notify(AdhanNotificationHelper.NOTIFICATION_ID_IQAMAH, localizedNotification)

        val audioAttributes = buildAudioAttributes(prefs.audioChannelMode)
        requestAudioFocus(audioAttributes)

        val customPath = if (prefs.iqamahSoundMode == IqamahSoundMode.CUSTOM_MP3) {
            prefs.customIqamahAudioPath
        } else {
            null
        }
        val bundledRawResId = when (prefs.iqamahSoundMode) {
            IqamahSoundMode.TAKBIR_CLIP -> {
                if (isTakbirClipAvailable(this)) R.raw.takbir_afasy else R.raw.iqamah_real
            }
            IqamahSoundMode.VOCAL_IQAMAH,
            IqamahSoundMode.CUSTOM_MP3,
            IqamahSoundMode.VIBRATE_ONLY -> R.raw.iqamah_real
        }

        val player = createPreparedMediaPlayer(
            audioAttributes = audioAttributes,
            customPath = customPath,
            fallbackRawResId = bundledRawResId
        )

        if (player == null) {
            Log.e(TAG, "Failed to prepare Iqamah audio player.")
            stopPlaybackAndSelf()
            return
        }

        mediaPlayer = player
        player.setOnCompletionListener {
            // Leave a brief dismissible notification or remove foreground cleanly on completion
            releasePlayer()
            abandonAudioFocus()
            releaseWakeLock()
            _playbackState.value = AdhanPlaybackState(isPlaying = false)
            if (isTest) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            } else {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                val postPlayNotification = AdhanNotificationHelper.buildIqamahNotification(
                    context = this,
                    prayerType = prayerType,
                    isTest = false,
                    savedLanguage = prefs.appLanguage,
                    isOngoing = false
                )
                nm?.notify(AdhanNotificationHelper.NOTIFICATION_ID_IQAMAH, postPlayNotification)
            }
            stopSelf()
        }
        player.setOnErrorListener { _, what, extra ->
            Log.e(TAG, "Iqamah MediaPlayer error what=$what extra=$extra")
            stopPlaybackAndSelf()
            true
        }

        _playbackState.value = AdhanPlaybackState(
            isPlaying = true,
            prayerType = prayerType,
            isTest = isTest,
            isIqamah = true
        )
        player.start()
    }

    private fun triggerIqamahVibration() {
        runCatching {
            val pattern = longArrayOf(0L, 280L, 160L, 280L)
            val effect = VibrationEffect.createWaveform(pattern, -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(effect)
            }
        }.onFailure {
            Log.w(TAG, "Iqamah vibration unavailable", it)
        }
    }

    private fun createPreparedMediaPlayer(
        audioAttributes: AudioAttributes,
        customPath: String?,
        fallbackRawResId: Int
    ): MediaPlayer? {
        // Attempt user-imported custom MP3 first if configured and present
        if (!customPath.isNullOrBlank()) {
            val file = File(customPath)
            if (file.exists() && file.canRead() && file.length() > 0L) {
                val customPlayer = runCatching {
                    MediaPlayer().apply {
                        setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                        setAudioAttributes(audioAttributes)
                        setDataSource(file.absolutePath)
                        prepare()
                    }
                }.getOrNull()
                if (customPlayer != null) return customPlayer
                Log.w(TAG, "Custom MP3 failed to load; falling back to bundled raw audio.")
            }
        }

        // Default / fallback bundled raw resource
        return runCatching {
            val afd = resources.openRawResourceFd(fallbackRawResId)
            MediaPlayer().apply {
                setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                setAudioAttributes(audioAttributes)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                prepare()
            }
        }.onFailure {
            Log.e(TAG, "Bundled raw resource preparation failed", it)
        }.getOrNull()
    }

    private fun buildAudioAttributes(mode: AudioChannelMode): AudioAttributes {
        return when (mode) {
            AudioChannelMode.ALARM -> AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            AudioChannelMode.MEDIA -> AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        }
    }

    private fun isDeviceSilentOrVibrate(): Boolean {
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return ringerMode == AudioManager.RINGER_MODE_SILENT ||
            ringerMode == AudioManager.RINGER_MODE_VIBRATE
    }

    private fun requestAudioFocus(audioAttributes: AudioAttributes) {
        val am = audioManager ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener { focusChange ->
                if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                    stopPlaybackAndSelf()
                }
            }
            .build()
        audioFocusRequest = request
        am.requestAudioFocus(request)
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AlNilAdhan::AdhanPlaybackWakeLock"
        ).apply {
            setReferenceCounted(false)
            // Safety cap of 8 minutes so wake lock can never leak
            acquire(8 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            if (lock.isHeld) {
                runCatching { lock.release() }
            }
        }
        wakeLock = null
    }

    private fun releasePlayer() {
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopPlaybackAndSelf() {
        releasePlayer()
        abandonAudioFocus()
        releaseWakeLock()
        _playbackState.value = AdhanPlaybackState(isPlaying = false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releasePlayer()
        abandonAudioFocus()
        releaseWakeLock()
        _playbackState.value = AdhanPlaybackState(isPlaying = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AdhanPlaybackService"

        const val ACTION_PLAY_ADHAN = "com.alnil.adhan.action.PLAY_ADHAN"
        const val ACTION_PREVIEW_ADHAN = "com.alnil.adhan.action.PREVIEW_ADHAN"
        const val ACTION_STOP_ADHAN = "com.alnil.adhan.action.STOP_ADHAN"
        const val ACTION_PLAY_IQAMAH = "com.alnil.adhan.action.PLAY_IQAMAH"
        const val ACTION_STOP_IQAMAH = "com.alnil.adhan.action.STOP_IQAMAH"
        const val EXTRA_PRAYER_ID = "extra_prayer_id"
        const val EXTRA_IS_TEST = "extra_is_test"

        private val _playbackState = MutableStateFlow(AdhanPlaybackState())
        val playbackState: StateFlow<AdhanPlaybackState> = _playbackState.asStateFlow()

        fun isTakbirClipAvailable(context: Context): Boolean {
            return context.resources.getIdentifier("takbir_afasy", "raw", context.packageName) != 0
        }

        fun startAdhan(context: Context, prayerType: PrayerType, isTest: Boolean = false) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY_ADHAN
                putExtra(EXTRA_PRAYER_ID, prayerType.id)
                putExtra(EXTRA_IS_TEST, isTest)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startIqamah(context: Context, prayerType: PrayerType, isTest: Boolean = false) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY_IQAMAH
                putExtra(EXTRA_PRAYER_ID, prayerType.id)
                putExtra(EXTRA_IS_TEST, isTest)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAdhan(context: Context) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_STOP_ADHAN
            }
            runCatching { context.startService(intent) }
        }

        fun stopIqamah(context: Context) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_STOP_IQAMAH
            }
            runCatching { context.startService(intent) }
        }
    }
}
