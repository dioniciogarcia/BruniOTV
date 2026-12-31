package com.miflix.native2.ui

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import androidx.tv.material3.Text
import com.miflix.native2.player.hasHeadphoneOutput
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Device-local opt-in. Never alter the Android volume index or another app's audio session. */
internal object HeadphoneGainRP322 {
    val levels=listOf(0,3,6)
    private const val KEY="headphone_gain_db"
    internal fun prefs(context:Context)=context.applicationContext.getSharedPreferences("brunio_headphone_gain",Context.MODE_PRIVATE)
    fun normalize(db:Int)=if(db in levels) db else 0
    fun read(context:Context)=normalize(prefs(context).getInt(KEY,0))
    fun save(context:Context,db:Int) {prefs(context).edit().putInt(KEY,normalize(db)).apply()}
}
internal fun headphoneGainLabelRP322(db:Int)=if(db==0) tr("Normal","Normal") else "+${db} dB"

private fun headphoneRouteRP322(context:Context):Boolean {
    if(Build.VERSION.SDK_INT<33) return hasHeadphoneOutput(context)
    return runCatching {
        val manager=context.getSystemService(AudioManager::class.java) ?: return@runCatching false
        val outputs=manager.getAudioDevicesForAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
        outputs.isNotEmpty() && outputs.all {it.type in setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLUETOOTH_SCO,AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_HEARING_AID,AudioDeviceInfo.TYPE_BLE_HEADSET)}
    }.getOrDefault(false)
}

@Composable
private fun rememberHeadphoneGainRP322(context:Context):Int {
    var db by remember(context) {mutableIntStateOf(HeadphoneGainRP322.read(context))}
    DisposableEffect(context) {
        val prefs=HeadphoneGainRP322.prefs(context)
        val listener=SharedPreferences.OnSharedPreferenceChangeListener {_,_->db=HeadphoneGainRP322.read(context)}
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    return db
}

@androidx.media3.common.util.UnstableApi
@Composable
internal fun HeadphoneGainEffectRP322(player:ExoPlayer) {
    val context=LocalContext.current.applicationContext
    val db=rememberHeadphoneGainRP322(context)
    // No audio effect, route query, timer or extra processing at the default gain.
    LaunchedEffect(player,db) {
        if(db==0) return@LaunchedEffect
        var effect:LoudnessEnhancer?=null
        var attached=-1
        fun release() {effect?.let {runCatching {it.release()}};effect=null}
        try {
            while(isActive) {
                val session=if(headphoneRouteRP322(context)) player.audioSessionId else 0
                if(session!=attached) {
                    release();attached=session
                    if(session>0) {
                        var candidate:LoudnessEnhancer?=null
                        try {
                            val next=LoudnessEnhancer(session);candidate=next
                            next.setTargetGain(db*100)
                            check(next.setEnabled(true)==AudioEffect.SUCCESS)
                            effect=next
                        } catch(_:Exception) {candidate?.let {runCatching {it.release()}}}
                    }
                }
                delay(750)
            }
        } finally {release()}
    }
}

@Composable
internal fun HeadphoneGainOptionsRP322(first:FocusRequester?=null) {
    val context=LocalContext.current
    val db=rememberHeadphoneGainRP322(context)
    Text(tr("Volumen de audífonos","Headphone volume"),color=Color.White,fontSize=17.sp)
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        HeadphoneGainRP322.levels.forEachIndexed {i,level->
            FocusButton(headphoneGainLabelRP322(level),modifier=if(i==0 && first!=null) Modifier.focusRequester(first) else Modifier,primary=db==level) {
                HeadphoneGainRP322.save(context,level)
            }
        }
    }
    Text(tr("Empieza con el volumen bajo. El refuerzo es opcional y depende del dispositivo.",
        "Start at low volume. Boost is optional and device-dependent."),color=Muted,fontSize=14.sp)
}

@Composable
internal fun HeadphoneGainDialogRP322(close:()->Unit) {
    TvSideRP287(tr("Volumen de audífonos","Headphone volume"),close,width=390.dp) {first->
        HeadphoneGainOptionsRP322(first)
        FocusButton(tr("Listo","Done"),onClick=close)
    }
}
