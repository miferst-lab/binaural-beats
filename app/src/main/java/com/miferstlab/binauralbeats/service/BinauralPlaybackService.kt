package com.miferstlab.binauralbeats.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.miferstlab.binauralbeats.MainActivity
import com.miferstlab.binauralbeats.R
import com.miferstlab.binauralbeats.audio.AmbientPlayer
import com.miferstlab.binauralbeats.audio.BinauralAudioEngine
import com.miferstlab.binauralbeats.data.AmbientSound
import com.miferstlab.binauralbeats.data.BinauralMode
import com.miferstlab.binauralbeats.data.Entitlements
import com.miferstlab.binauralbeats.data.VolumeCurve

/**
 * Foreground service so binaural tones continue with the screen off.
 * Notification includes a Stop action.
 *
 * Owns [AmbientPlayer] so ambient loops stay in sync with the binaural session
 * (USAGE_MEDIA; Spotify mix / focus behavior unchanged).
 *
 * Android 14+: uses [ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK] and
 * calls [ServiceCompat.startForeground] before any long-running work.
 */
class BinauralPlaybackService : Service() {

    private val binder = LocalBinder()
    private val engine = BinauralAudioEngine()
    private lateinit var ambientPlayer: AmbientPlayer
    private val focusHolder = BinauralAudioEngine.FocusHolder()
    private var currentMode: BinauralMode = BinauralMode.RELAX
    private var mixWithOtherApps: Boolean = true
    private var foregroundStarted = false
    private var currentAmbient: AmbientSound = AmbientSound.OFF

    /**
     * Trial gate enforced here too: the ViewModel's ticker dies with the Activity, but this
     * foreground service may keep running. Without this a session started on day 7 could
     * continue indefinitely after the trial ended.
     */
    private val mainHandler = Handler(Looper.getMainLooper())
    private val trialGuard = object : Runnable {
        override fun run() {
            if (!enforceTrialGate()) return
            mainHandler.postDelayed(this, TRIAL_GUARD_INTERVAL_MS)
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): BinauralPlaybackService = this@BinauralPlaybackService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        ambientPlayer = AmbientPlayer(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                mainHandler.removeCallbacks(trialGuard)
                stopPlayback()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val modeName = intent.getStringExtra(EXTRA_MODE) ?: BinauralMode.RELAX.name
                currentMode = runCatching { BinauralMode.valueOf(modeName) }
                    .getOrDefault(BinauralMode.RELAX)
                val volume = intent.getFloatExtra(EXTRA_VOLUME, currentMode.defaultVolume)
                val carrier = intent.getFloatExtra(EXTRA_CARRIER, currentMode.carrierHz)
                val beat = intent.getFloatExtra(EXTRA_BEAT, currentMode.beatHz)
                val newMix = intent.getBooleanExtra(EXTRA_MIX, true)
                val ambientName = intent.getStringExtra(EXTRA_AMBIENT)
                val ambientVol = intent.getFloatExtra(EXTRA_AMBIENT_VOLUME, VolumeCurve.DEFAULT_AMBIENT_POSITION)

                // Promote to FGS immediately (Android 8+/14 timeout).
                startAsForeground()
                logBackgroundRestriction()

                engine.setFrequencies(
                    currentMode.leftHz(carrier, beat),
                    currentMode.rightHz(carrier, beat)
                )
                engine.setVolume(VolumeCurve.gainForSlider(volume))

                // If mix mode changed while a session exists, rebuild AudioTrack attributes.
                if (engine.isSessionActive() && newMix != mixWithOtherApps) {
                    engine.stop()
                }
                mixWithOtherApps = newMix

                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                // Mix ON: do not steal audio focus — Spotify keeps playing, both on STREAM_MUSIC.
                // Mix OFF: exclusive media focus pauses other players.
                BinauralAudioEngine.abandonMixableFocus(am, focusHolder)
                if (!mixWithOtherApps) {
                    BinauralAudioEngine.requestExclusiveFocus(am, focusHolder)
                }

                if (engine.isSessionActive()) {
                    engine.resume()
                } else {
                    engine.start(mixWithOtherApps)
                }

                applyAmbient(ambientName, ambientVol, playing = true)
                updateNotification()
                startTrialGuard()
            }
            ACTION_PAUSE -> {
                mainHandler.removeCallbacks(trialGuard)
                engine.pause()
                ambientPlayer.pause()
                updateNotification(paused = true)
            }
            ACTION_RESUME -> {
                startAsForeground()
                engine.resume()
                ambientPlayer.start()
                updateNotification(paused = false)
                startTrialGuard()
            }
            ACTION_UPDATE -> {
                val volume = intent.getFloatExtra(EXTRA_VOLUME, currentMode.defaultVolume)
                val carrier = intent.getFloatExtra(EXTRA_CARRIER, currentMode.carrierHz)
                val beat = intent.getFloatExtra(EXTRA_BEAT, currentMode.beatHz)
                val modeName = intent.getStringExtra(EXTRA_MODE)
                if (modeName != null) {
                    currentMode = runCatching { BinauralMode.valueOf(modeName) }
                        .getOrDefault(currentMode)
                }
                engine.setFrequencies(
                    currentMode.leftHz(carrier, beat),
                    currentMode.rightHz(carrier, beat)
                )
                engine.setVolume(VolumeCurve.gainForSlider(volume))

                val ambientName = intent.getStringExtra(EXTRA_AMBIENT)
                val hasAmbientVol = intent.hasExtra(EXTRA_AMBIENT_VOLUME)
                val ambientVol = intent.getFloatExtra(EXTRA_AMBIENT_VOLUME, VolumeCurve.DEFAULT_AMBIENT_POSITION)
                if (ambientName != null || hasAmbientVol) {
                    applyAmbient(
                        ambientName ?: currentAmbient.prefsValue,
                        if (hasAmbientVol) ambientVol else null,
                        playing = engine.isRunning()
                    )
                }

                if (foregroundStarted) {
                    updateNotification()
                }
            }
            else -> {
                // Unknown / null action: if somehow started, still satisfy FGS contract.
                if (!foregroundStarted) {
                    startAsForeground()
                }
            }
        }
        // Not sticky: a restart with a null intent would only show an idle notification (no audio).
        return START_NOT_STICKY
    }

    /**
     * App swiped away from Recents: stop audio instead of leaving it playing with no UI.
     * Screen-off and switching to another app do not remove the task, so background playback is unaffected.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        mainHandler.removeCallbacks(trialGuard)
        stopPlayback()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    fun isPlaying(): Boolean = engine.isRunning()

    fun stopPlayback() {
        engine.stop()
        ambientPlayer.stopKeepingSelection()
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        BinauralAudioEngine.abandonMixableFocus(am, focusHolder)
        if (foregroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            foregroundStarted = false
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(trialGuard)
        stopPlayback()
        ambientPlayer.release()
        super.onDestroy()
    }

    /** Battery "Restricted" demotes this service when the screen goes off; make that visible in logcat. */
    private fun logBackgroundRestriction() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val am = getSystemService(android.app.ActivityManager::class.java) ?: return
        if (am.isBackgroundRestricted) {
            android.util.Log.w(TAG, "Battery usage is Restricted: Android will stop playback in the background")
        }
    }

    private fun startTrialGuard() {
        mainHandler.removeCallbacks(trialGuard)
        trialGuard.run()
    }

    /** @return true if playback may continue; otherwise stops the session and the service. */
    private fun enforceTrialGate(): Boolean {
        val prefs = getSharedPreferences(Entitlements.PREFS_NAME, Context.MODE_PRIVATE)
        val premium = prefs.getBoolean(Entitlements.KEY_PREMIUM, false)
        val now = maxOf(System.currentTimeMillis(), prefs.getLong(Entitlements.KEY_FURTHEST_NOW, 0L))
        if (Entitlements.hasAccess(premium, prefs.getLong(Entitlements.KEY_TRIAL_START, 0L), now)) return true
        stopPlayback()
        stopSelf()
        return false
    }

    private fun applyAmbient(prefsOrName: String?, volume: Float?, playing: Boolean) {
        val ambient = when {
            prefsOrName == null -> currentAmbient
            else -> AmbientSound.fromPrefs(prefsOrName).takeIf { it.prefsValue == prefsOrName }
                ?: runCatching { AmbientSound.valueOf(prefsOrName) }.getOrDefault(currentAmbient)
        }
        currentAmbient = ambient
        if (volume != null) {
            ambientPlayer.setVolume(VolumeCurve.gainForSlider(volume))
        }
        ambientPlayer.setAmbient(ambient)
        if (playing && ambient != AmbientSound.OFF) {
            ambientPlayer.start()
        } else if (!playing) {
            ambientPlayer.pause()
        } else if (ambient == AmbientSound.OFF) {
            ambientPlayer.pause()
        }
    }

    private fun startAsForeground() {
        val notification = buildNotification(paused = !engine.isRunning() && foregroundStarted)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun updateNotification(paused: Boolean = false) {
        if (!foregroundStarted) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    private fun buildNotification(paused: Boolean = false): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BinauralPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val modeLabel = modeDisplayName(currentMode)
        val text = if (paused) {
            getString(R.string.notification_paused, modeLabel)
        } else {
            getString(R.string.notification_playing, modeLabel)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_notification, getString(R.string.notification_stop), stopIntent)
            .build()
    }

    private fun modeDisplayName(mode: BinauralMode): String {
        val resId = when (mode) {
            BinauralMode.RELAX -> R.string.mode_relax
            BinauralMode.FOCUS -> R.string.mode_focus
            BinauralMode.READING -> R.string.mode_reading
            BinauralMode.ENERGY -> R.string.mode_energy
            BinauralMode.SLEEP -> R.string.mode_sleep
            BinauralMode.MEDITATION -> R.string.mode_meditation
            BinauralMode.CUSTOM -> R.string.mode_custom
        }
        return getString(resId)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "BinauralService"
        const val CHANNEL_ID = "binaural_playback"
        const val NOTIFICATION_ID = 42
        private const val TRIAL_GUARD_INTERVAL_MS = 60_000L

        const val ACTION_START = "com.miferstlab.binauralbeats.START"
        const val ACTION_STOP = "com.miferstlab.binauralbeats.STOP"
        const val ACTION_PAUSE = "com.miferstlab.binauralbeats.PAUSE"
        const val ACTION_RESUME = "com.miferstlab.binauralbeats.RESUME"
        const val ACTION_UPDATE = "com.miferstlab.binauralbeats.UPDATE"

        const val EXTRA_MODE = "mode"
        const val EXTRA_VOLUME = "volume"
        const val EXTRA_CARRIER = "carrier"
        const val EXTRA_BEAT = "beat"
        const val EXTRA_MIX = "mix"
        const val EXTRA_AMBIENT = "ambient"
        const val EXTRA_AMBIENT_VOLUME = "ambient_volume"

        fun startIntent(
            context: Context,
            mode: BinauralMode,
            volume: Float,
            carrier: Float,
            beat: Float,
            mixWithOtherApps: Boolean,
            ambient: AmbientSound = AmbientSound.OFF,
            ambientVolume: Float = VolumeCurve.DEFAULT_AMBIENT_POSITION
        ): Intent = Intent(context, BinauralPlaybackService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_MODE, mode.name)
            putExtra(EXTRA_VOLUME, volume)
            putExtra(EXTRA_CARRIER, carrier)
            putExtra(EXTRA_BEAT, beat)
            putExtra(EXTRA_MIX, mixWithOtherApps)
            putExtra(EXTRA_AMBIENT, ambient.prefsValue)
            putExtra(EXTRA_AMBIENT_VOLUME, ambientVolume)
        }
    }
}
