package com.mkonieczki.valerionremote

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.commandName
import com.mkonieczki.valerionremote.net.muteToggle
import com.mkonieczki.valerionremote.net.shownMuted
import com.mkonieczki.valerionremote.net.unmuteFollowUp
import com.mkonieczki.valerionremote.net.AwolResponse
import com.mkonieczki.valerionremote.net.ECHO_WINDOW_MS
import com.mkonieczki.valerionremote.net.PROJECTOR_MAX_VOLUME
import com.mkonieczki.valerionremote.net.SLIDER_REST_MS
import com.mkonieczki.valerionremote.net.ProjectorConnection
import com.mkonieczki.valerionremote.net.VolumeStepPacer
import com.mkonieczki.valerionremote.net.receiverLockClears
import com.mkonieczki.valerionremote.net.sliderSetMissed
import com.mkonieczki.valerionremote.net.volumeLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "VolumeKeys"
private const val CHANNEL_ID = "volume_keys"
private const val NOTIFICATION_ID = 1
private const val ACTION_STOP = "com.mkonieczki.valerionremote.action.STOP_VOLUME_KEYS"
private const val ACTION_MUTE = "com.mkonieczki.valerionremote.action.TOGGLE_MUTE"
// How long a tapped mute state is shown before the projector's reading takes over again.
private const val PENDING_MUTE_MS = 2_000L
// While in the background: how often to ask whether the projector is still on (and its volume),
// and how long without any answer before letting the buttons go. Also keeps the session from the
// projector's 30 s idle hang-up.
private const val POLL_EVERY_MS = 15_000L
private const val NO_ANSWER_LIMIT_MS = 35_000L

/** What RemoteActivity and VolumeKeysService share (one process). */
object VolumeKeys {
    /** Whether VMote is on screen: it handles the volume buttons itself then (RemoteActivity.onKeyDown). */
    val appVisible = MutableStateFlow(false)

    /** Stop was tapped in the notification: stays stopped until VMote is next opened. */
    val stoppedByUser = MutableStateFlow(false)

    /** Whether the service is running. */
    val running = MutableStateFlow(false)

    fun start(context: Context) {
        try {
            ContextCompat.startForegroundService(context, Intent(context, VolumeKeysService::class.java))
        } catch (e: IllegalStateException) {
            // Android refused a start from the background; the next time VMote is on screen tries again.
            Log.w(TAG, "Couldn't start", e)
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, VolumeKeysService::class.java))
    }
}

/**
 * Settings → Device volume buttons → Also in the background: while VMote isn't on screen, the
 * phone's volume buttons change the projector's volume. Android sends the buttons to the media
 * session playing to a remote device (as it does for a Cast speaker), so this is one, with a
 * notification while it lasts. Started and stopped by RemoteActivity (see volumeKeysAction); while
 * VMote is on screen the session sits idle and the app has the buttons. In the background it keeps
 * its own session to the projector (the app's is closed: see closeSessionForBackground), and lets
 * the buttons go as soon as the projector is in standby or stops answering.
 */
class VolumeKeysService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connection = ProjectorConnection(scope)
    private lateinit var prefs: ProjectorPrefs
    private lateinit var session: MediaSession
    private lateinit var volume: VolumeProvider
    private lateinit var pacer: VolumeStepPacer
    private var backgroundJob: Job? = null
    private var model: String? = null
    private var level: Int? = null
    // The projector's %1AVMT reading, and the state a Mute tap is waiting to see (as on the Remote tab).
    private var muteReading: String? = null
    // Counts %1AVMT answers, so a tap can tell a fresh answer from the reading it started with.
    private var muteAnswers = 0
    private var pendingMute: Boolean? = null
    private var muteJob: Job? = null
    private var sliderJob: Job? = null
    // The last slider level sent and when, until its read-back judges it (sliderSetMissed).
    private var sliderSent: Pair<Int, Long>? = null
    // The reading when a slider set didn't take (the sound goes to a receiver), while only the
    // buttons' steps work; cleared once the reading changes (see receiverLockClears).
    private var receiverReading: Int? = null
    @Volatile private var lastAnswerAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        VolumeKeys.running.value = true
        prefs = ProjectorPrefs(this)
        createChannel()
        pacer = VolumeStepPacer(scope, ::step, onSettled = { scope.launch { ask(AwolCommands.VOLUME_QUERY) } })
        // Absolute, so the volume slider can be dragged too (a relative one ignores drags).
        volume = object : VolumeProvider(VOLUME_CONTROL_ABSOLUTE, PROJECTOR_MAX_VOLUME, 0) {
            override fun onAdjustVolume(direction: Int) {
                when (direction) {
                    android.media.AudioManager.ADJUST_RAISE -> pacer.request(up = true)
                    android.media.AudioManager.ADJUST_LOWER -> pacer.request(up = false)
                }
            }

            override fun onSetVolumeTo(target: Int) = slideTo(target)
        }
        session = MediaSession(this, "VMote volume").apply {
            setPlaybackToRemote(volume)
            // Needed though it handles nothing: without a callback the session drops the volume
            // presses before they reach [volume].
            setCallback(object : MediaSession.Callback() {})
            // Android only gives the buttons to a session that's playing.
            setPlaybackState(
                PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build()
            )
        }
        scope.launch {
            VolumeKeys.appVisible.collect { visible -> if (visible) pause() else takeOver() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            VolumeKeys.stoppedByUser.value = true
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_MUTE) {
            toggleMute()
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
            )
        } catch (e: RuntimeException) {
            // Started from the background after all, or the type's permission is missing.
            Log.w(TAG, "Couldn't go to the foreground", e)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        VolumeKeys.running.value = false
        session.isActive = false
        session.release()
        connection.disconnect()
        scope.cancel()
        super.onDestroy()
    }

    // VMote is on screen: it has the buttons and the projector.
    private fun pause() {
        backgroundJob?.cancel()
        backgroundJob = null
        session.isActive = false
        connection.disconnect()
    }

    // VMote left the screen: take the buttons, on a session of our own.
    private fun takeOver() {
        if (backgroundJob != null) return
        backgroundJob = scope.launch {
            val ip = prefs.savedIpAddress.catch { emit(null) }.first() ?: return@launch stopSelf()
            connection.setSecurityCode(prefs.savedSecurityCode.catch { emit(null) }.first())
            model = prefs.savedProjectorModel.catch { emit(null) }.first()
            try {
                connection.connect(ip)
            } catch (e: IOException) {
                return@launch stopSelf()
            }
            launch { connection.responses.collect(::onAnswer) }
            lastAnswerAt = SystemClock.elapsedRealtime()
            session.isActive = true
            while (true) {
                ask(AwolCommands.POWER_QUERY)
                ask(AwolCommands.VOLUME_QUERY)
                ask(AwolCommands.MUTE_QUERY)
                delay(POLL_EVERY_MS)
                if (SystemClock.elapsedRealtime() - lastAnswerAt > NO_ANSWER_LIMIT_MS) {
                    Log.i(TAG, "Projector stopped answering; giving the buttons back")
                    return@launch stopSelf()
                }
            }
        }
    }

    private fun onAnswer(answer: AwolResponse) {
        lastAnswerAt = SystemClock.elapsedRealtime()
        if (answer !is AwolResponse.Success) return
        when (answer.command) {
            AwolCommands.POWER_QUERY.commandName -> if (answer.value.trim() != "1") {
                Log.i(TAG, "Projector in standby; giving the buttons back")
                stopSelf()
            }
            AwolCommands.VOLUME_QUERY.commandName -> volumeLevel(answer.value)?.let(::onVolumeReading)
            // A mute or unmute is answered "%1AVMT=OK" too; only 20 or 21 is a reading.
            AwolCommands.MUTE_QUERY.commandName -> answer.value.trim().takeIf { it != "OK" }?.let(::onMuteReading)
        }
    }

    private suspend fun ask(query: AwolCommand) {
        try {
            connection.send(query)
        } catch (e: IOException) {
            // Nothing answering counts against NO_ANSWER_LIMIT_MS; a wrong or missing code too.
        }
    }

    private suspend fun step(up: Boolean): Boolean {
        // A step moves the level, so the next reading no longer says whether a slider set took.
        sliderSent = null
        // Move the slider at once; the read-back after the last step corrects it.
        level?.let { showLevel((it + if (up) 1 else -1).coerceIn(0, PROJECTOR_MAX_VOLUME)) }
        return try {
            connection.send(if (up) AwolCommands.VOLUME_UP else AwolCommands.VOLUME_DOWN)
            true
        } catch (e: IOException) {
            false
        }
    }

    // A slider drag sends every level it passes; only where it rests goes to the projector, once.
    private fun slideTo(target: Int) {
        sliderJob?.cancel()
        if (receiverReading != null || level == null) {
            // Put the slider back where the projector is, and read the volume in case the sound
            // has moved to the speakers since (the next drag then works).
            level?.let { volume.currentVolume = it }
            sliderJob = scope.launch {
                delay(SLIDER_REST_MS)
                ask(AwolCommands.VOLUME_QUERY)
            }
            return
        }
        volume.currentVolume = target.coerceIn(0, PROJECTOR_MAX_VOLUME)
        sliderJob = scope.launch {
            delay(SLIDER_REST_MS)
            val sent = volume.currentVolume
            try {
                connection.send(AwolCommands.volumeSet(sent))
            } catch (e: IOException) {
                level?.let { volume.currentVolume = it }
                return@launch
            }
            sliderSent = sent to SystemClock.elapsedRealtime()
            delay(ECHO_WINDOW_MS)
            ask(AwolCommands.VOLUME_QUERY)
        }
    }

    private fun onVolumeReading(reading: Int) {
        sliderSent?.let { (sent, sentAt) ->
            when (sliderSetMissed(sent, sentAt, reading, SystemClock.elapsedRealtime())) {
                null -> return // an echo or an old level: wait for the read-back
                true -> {
                    Log.i(TAG, "Slider set to $sent read $reading: a receiver; slider drags off")
                    receiverReading = reading
                    sliderSent = null
                }
                false -> sliderSent = null
            }
        }
        if (receiverLockClears(receiverReading?.toString(), reading.toString())) {
            Log.i(TAG, "Volume reading moved from $receiverReading to $reading: slider drags back on")
            receiverReading = null
        }
        showLevel(reading)
    }

    // Mute from the notification: sends the opposite of what it shows, shows the new state at once,
    // then reads it back. An unmute the projector didn't take (volume 0) gets one volume-up step
    // (see unmuteFollowUp). Only while the service has the projector (VMote is off screen).
    private fun toggleMute() {
        if (backgroundJob == null) return
        val muted = shownMuted(muteReading, pendingMute)
        val sent = muteToggle(muted)
        muteJob?.cancel()
        muteJob = scope.launch {
            try {
                connection.send(sent)
            } catch (e: IOException) {
                return@launch
            }
            pendingMute = !muted
            refresh()
            delay(ECHO_WINDOW_MS)
            val answersBefore = muteAnswers
            ask(AwolCommands.MUTE_QUERY)
            delay(PENDING_MUTE_MS - ECHO_WINDOW_MS)
            val followUp = unmuteFollowUp(sent, muteReading.takeIf { muteAnswers > answersBefore })
            if (followUp != null) {
                Log.i(TAG, "Unmute didn't take (volume 0?): one volume-up step")
                try {
                    connection.send(followUp)
                } catch (e: IOException) {
                    // Falls through: the reading below shows whatever the projector has.
                }
                delay(ECHO_WINDOW_MS)
                ask(AwolCommands.MUTE_QUERY)
                ask(AwolCommands.VOLUME_QUERY)
                delay(PENDING_MUTE_MS - ECHO_WINDOW_MS)
            }
            pendingMute = null
            refresh()
        }
    }

    private fun onMuteReading(reading: String) {
        muteAnswers++
        if (pendingMute != null && shownMuted(reading, null) == pendingMute) pendingMute = null
        if (reading == muteReading) return
        muteReading = reading
        refresh()
    }

    private fun refresh() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }

    private fun showLevel(newLevel: Int) {
        volume.currentVolume = newLevel
        level = newLevel
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Device volume buttons", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shows while your device's volume buttons change the projector's volume"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notification(): android.app.Notification {
        val muted = shownMuted(muteReading, pendingMute)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_volume_keys)
            .setContentTitle("Volume buttons control the projector")
            .setContentText(
                // No volume level: with a receiver or soundbar the projector reports its own speakers'
                // level, which doesn't follow the sound, and VMote can't tell which is in use.
                listOfNotNull(model, "Muted".takeIf { muted }).joinToString(" · ").ifEmpty { null }
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    packageManager.getLaunchIntentForPackage(packageName) ?: Intent(this, RemoteActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .addAction(
                0, if (muted) "Unmute" else "Mute",
                PendingIntent.getService(
                    this, 2, Intent(this, VolumeKeysService::class.java).setAction(ACTION_MUTE),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .addAction(
                0, "Stop",
                PendingIntent.getService(
                    this, 1, Intent(this, VolumeKeysService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()
    }
}
