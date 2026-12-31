package com.miflix.native2.ui

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.miflix.native2.data.BluetoothRecoveryRP324
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.miflix.native2.player.hasHeadphoneOutput

/** Recreate the AudioTrack after a route change; retain the media, position and play intent. */
@UnstableApi
@Composable
internal fun HeadphoneAudioRouting(player: ExoPlayer, autoRecovery: Boolean = true, onRecover: () -> Unit = {}) {
    val context = LocalContext.current
    val recovery = rememberUpdatedState(onRecover)
    val automatic = rememberUpdatedState(autoRecovery)
    DisposableEffect(player) {
        val manager = context.getSystemService(AudioManager::class.java)
        val handler = Handler(Looper.getMainLooper())
        val original = if(hasHeadphoneOutput(context)) androidx.media3.common.TrackSelectionParameters.Builder(context).build().maxAudioChannelCount else player.trackSelectionParameters.maxAudioChannelCount
        var headphones = hasHeadphoneOutput(context)
        fun bluetoothType(type:Int):Boolean = type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type==AudioDeviceInfo.TYPE_BLUETOOTH_SCO || (android.os.Build.VERSION.SDK_INT>=31 && type==AudioDeviceInfo.TYPE_BLE_HEADSET)
        fun bluetoothIds():Set<Int> = runCatching {manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter {bluetoothType(it.type)}.map {it.id}.toSet()}.getOrDefault(emptySet())
        var btIds=bluetoothIds()
        val policy=BluetoothRecoveryRP324()
        var retries = 0
        var pending: Runnable? = null
        var disposed = false
        fun applyLimit() {
            val limit = if (headphones) 2 else original
            if (player.trackSelectionParameters.maxAudioChannelCount != limit)
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setMaxAudioChannelCount(limit).build()
        }
        fun scheduleRestart(automaticRepair:Boolean=false) {
            if (pending != null || player.mediaItemCount == 0) return
            val item=player.currentMediaItem
            if(automaticRepair && (!automatic.value || btIds.isEmpty() || !player.isCurrentMediaItemSeekable || !policy.allowRestart(SystemClock.elapsedRealtime()))) return
            val task = Runnable {
                pending = null
                if (!disposed && player.mediaItemCount>0 && player.currentMediaItem==item && (!automaticRepair || automatic.value)) {
                    val position = player.currentPosition.coerceAtLeast(0)
                    val playing = player.playWhenReady
                    val mediaIndex = player.currentMediaItemIndex
                    policy.restarted(SystemClock.elapsedRealtime())
                    // stop resets the old renderer/sink. prepare negotiates PCM against the new route.
                    player.stop()
                    applyLimit()
                    player.seekTo(mediaIndex, position)
                    recovery.value()
                    player.prepare()
                    player.playWhenReady = playing
                }
            }
            pending = task
            handler.postDelayed(task, 500)
        }
        val callback = object : AudioDeviceCallback() {
            fun update() {
                val next = hasHeadphoneOutput(context)
                val devices=bluetoothIds()
                if (next != headphones || devices!=btIds) {
                    headphones = next
                    btIds=devices
                    retries = 0
                    scheduleRestart()
                }
            }
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = update()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = update()
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying:Boolean) {
                if(isPlaying) policy.started()
            }
            override fun onPlayWhenReadyChanged(playWhenReady:Boolean,reason:Int) {
                if(policy.playIntent(playWhenReady,SystemClock.elapsedRealtime()) && automatic.value && btIds.isNotEmpty()) scheduleRestart(true)
            }
            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason:Int) {
                if(policy.suppression(playbackSuppressionReason!=Player.PLAYBACK_SUPPRESSION_REASON_NONE) && player.playWhenReady && automatic.value && btIds.isNotEmpty()) scheduleRestart(true)
            }
            override fun onPlayerError(error: PlaybackException) {
                if (hasHeadphoneOutput(context) && retries < 1 &&
                    (error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED)) {
                    retries++ // Never retry unrelated errors or loop forever on unsupported hardware.
                    headphones = true
                    scheduleRestart()
                }
            }
        }
        val analytics=object:AnalyticsListener {
            override fun onAudioUnderrun(eventTime:AnalyticsListener.EventTime,bufferSize:Int,bufferSizeMs:Long,elapsedSinceLastFeedMs:Long) {
                // Long audio-only stall with video data still buffered can signal a multipoint handoff.
                if(automatic.value && btIds.isNotEmpty() && player.isPlaying &&
                    player.playbackState==Player.STATE_READY && player.bufferedPosition-player.currentPosition>=3000L &&
                    policy.audioStall(elapsedSinceLastFeedMs)) scheduleRestart(true)
            }
        }
        applyLimit()
        if(player.isPlaying) policy.started()
        player.addListener(listener)
        player.addAnalyticsListener(analytics)
        manager.registerAudioDeviceCallback(callback, handler)
        onDispose {
            disposed = true
            pending?.let { handler.removeCallbacks(it) }
            player.removeListener(listener)
            player.removeAnalyticsListener(analytics)
            manager.unregisterAudioDeviceCallback(callback)
        }
    }
}
