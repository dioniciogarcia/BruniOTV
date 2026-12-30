package com.miflix.native2.ui

import android.app.Presentation
import android.content.Context
import android.graphics.Color as AndroidColor
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import java.util.concurrent.atomic.AtomicReference

/** State for the phone layout only. The actual Player remains in PlayerScreen. */
internal object ExternalDisplayBridgeRP311 {
    var active by mutableStateOf(false)
        internal set
    var suppressedDisplayId:Int?=null
}

internal data class ExternalDisplaySessionRP311(val name:String?,val returnLocal:()->Unit) {
    val active get()=name!=null
}

@UnstableApi
private class WiredPresentationRP311(context:Context,display:Display):Presentation(context,display) {
    lateinit var video:PlayerView
        private set
    override fun onCreate(savedInstanceState:android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window?.decorView?.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        video=PlayerView(this.context).apply {
            useController=false
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            setKeepContentOnPlayerReset(false)
            setBackgroundColor(AndroidColor.BLACK)
        }
        setContentView(video,FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT))
    }
}

/** Android presentation surfaces are chosen instead of mirroring. No media URL is sent off the phone. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun rememberExternalDisplayRP311(player:ExoPlayer,attached:AtomicReference<PlayerView?>,enabled:Boolean,
    subtitleColor:Int,subtitleScale:Float):ExternalDisplaySessionRP311 {
    val context=LocalContext.current
    val activity=context.playbackActivity()
    val manager=remember(context) {context.getSystemService(DisplayManager::class.java)}
    var display by remember {mutableStateOf<Display?>(null)}
    var suppressed by remember {mutableStateOf(ExternalDisplayBridgeRP311.suppressedDisplayId)}
    var presentation by remember(player) {mutableStateOf<WiredPresentationRP311?>(null)}
    var name by remember(player) {mutableStateOf<String?>(null)}
    fun refresh() {
        val candidates=manager?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).orEmpty()
            .filter {it.isValid && it.displayId!=Display.DEFAULT_DISPLAY}
        if(suppressed!=null && candidates.none {it.displayId==suppressed}) {
            suppressed=null;ExternalDisplayBridgeRP311.suppressedDisplayId=null
        }
        val chosen=candidates.firstOrNull {it.displayId==display?.displayId} ?: candidates.firstOrNull()
        if(display?.displayId!=chosen?.displayId) display=chosen
    }
    DisposableEffect(manager,enabled) {
        if(!enabled || manager==null) {
            display=null
            onDispose {}
        } else {
            val listener=object:DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId:Int)=refresh()
                override fun onDisplayChanged(displayId:Int)=refresh()
                override fun onDisplayRemoved(displayId:Int)=refresh()
            }
            manager.registerDisplayListener(listener,Handler(Looper.getMainLooper()))
            refresh()
            onDispose {manager.unregisterDisplayListener(listener)}
        }
    }
    val target=display?.takeIf {enabled && it.displayId!=suppressed}
    DisposableEffect(player,target?.displayId,activity) {
        var created:WiredPresentationRP311?=null
        if(target!=null && activity!=null) {
            runCatching {
                val dialog=WiredPresentationRP311(activity,target)
                created=dialog
                dialog.setOnDismissListener {
                    if(presentation===dialog) {
                        // On cable removal the phone reattaches its view, not a new player.
                        runCatching {if(attached.compareAndSet(dialog.video,null)) dialog.video.player=null}
                        presentation=null;name=null;ExternalDisplayBridgeRP311.active=false
                        refresh()
                    }
                }
                dialog.show()
                PlayerView.switchTargetView(player,attached.get(),dialog.video)
                attached.set(dialog.video)
                presentation=dialog;name=target.name
                ExternalDisplayBridgeRP311.active=true
            }.onFailure {
                runCatching {created?.dismiss()}
                presentation=null;name=null;ExternalDisplayBridgeRP311.active=false
            }
        }
        onDispose {
            created?.let {dialog->
                dialog.setOnDismissListener(null)
                runCatching {if(attached.compareAndSet(dialog.video,null)) dialog.video.player=null}
                runCatching {dialog.dismiss()}
                if(presentation===dialog) {presentation=null;name=null;ExternalDisplayBridgeRP311.active=false}
            }
        }
    }
    SideEffect {
        presentation?.video?.subtitleView?.apply {
            val key=subtitleColor to subtitleScale
            if(tag!=key) {
                setApplyEmbeddedStyles(false);setApplyEmbeddedFontSizes(false)
                setStyle(CaptionStyleCompat(subtitleColor,AndroidColor.TRANSPARENT,AndroidColor.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,AndroidColor.BLACK,null))
                setFractionalTextSize(.0533f*subtitleScale);tag=key
            }
        }
    }
    return ExternalDisplaySessionRP311(name) {
        val id=display?.displayId
        suppressed=id;ExternalDisplayBridgeRP311.suppressedDisplayId=id
    }
}

private fun wiredTracksRP311(tracks:Tracks,type:Int):List<CastTrackRP291> =
    tracks.groups.flatMapIndexed {g,group->
        if(group.type!=type) emptyList() else (0 until group.length).filter {group.isTrackSupported(it)}.map {i->
            val f=group.getTrackFormat(i)
            val label=f.label?.takeIf {it.isNotBlank()} ?: f.language?.takeIf {it.isNotBlank() && it!="und"} ?: (if(type==C.TRACK_TYPE_AUDIO) tr("Audio","Audio") else tr("Subtítulo","Subtitle"))+" "+(i+1)
            CastTrackRP291("$g:$i",label,f.sampleMimeType.orEmpty().substringAfter('/'),group.isTrackSelected(i))
        }
    }

@Composable
internal fun ExternalDisplayControlsRP311(session:ExternalDisplaySessionRP311,player:ExoPlayer,request:PlayerRequest,tracks:Tracks,
    position:Long,duration:Long,paused:Boolean,next:Boolean,onPlay:()->Unit,onNext:()->Unit,onExit:()->Unit) {
    val context=LocalContext.current
    val manager=remember(context) {context.getSystemService(AudioManager::class.java)}
    var devices by remember {mutableStateOf(false)}
    val device=CastDeviceRP291("wired",session.name.orEmpty(),CastKindRP291.WIRED)
    val ui=CastUiRP291(CastLinkRP291.CONNECTED,listOf(device),device)
    val audio=wiredTracksRP311(tracks,C.TRACK_TYPE_AUDIO)
    val subtitles=wiredTracksRP311(tracks,C.TRACK_TYPE_TEXT)
    val volume=manager?.let {m->m.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()/m.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)}
    fun select(type:Int,id:String?) {
        val params=player.trackSelectionParameters.buildUpon().clearOverridesOfType(type)
        if(id==null) {player.trackSelectionParameters=params.setTrackTypeDisabled(type,true).build();return}
        val parts=id.split(':');val g=parts.getOrNull(0)?.toIntOrNull() ?: return
        val i=parts.getOrNull(1)?.toIntOrNull() ?: return
        val group=player.currentTracks.groups.getOrNull(g) ?: return
        if(group.type!=type || i !in 0 until group.length || !group.isTrackSupported(i)) return
        player.trackSelectionParameters=params.setTrackTypeDisabled(type,false).setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup,i)).build()
    }
    val actions=object:CastActionsRP291 {
        override fun scan() {}
        override fun stopScan() {}
        override fun connect(device:CastDeviceRP291) {}
        override fun disconnect()=session.returnLocal()
        override fun playPause()=onPlay()
        override fun seek(positionMs:Long) {if(player.isCurrentMediaItemSeekable) player.seekTo(positionMs.coerceIn(0,duration.coerceAtLeast(0)))}
        override fun volume(value:Float) {manager?.let {m->m.setStreamVolume(AudioManager.STREAM_MUSIC,(m.getStreamMaxVolume(AudioManager.STREAM_MUSIC)*value.coerceIn(0f,1f)).toInt(),0)}}
        override fun audio(id:String)=select(C.TRACK_TYPE_AUDIO,id)
        override fun subtitles(id:String?)=select(C.TRACK_TYPE_TEXT,id)
        override fun next()=onNext()
        override fun transfer()=session.returnLocal()
    }
    val media=CastMediaRP291(request.item.title,request.item.poster,request.item.year,season=request.season,episode=request.episode,
        positionMs=position,durationMs=duration,seekable=player.isCurrentMediaItemSeekable,paused=paused,
        buffering=player.playbackState==Player.STATE_BUFFERING,volume=volume,audio=audio,subtitles=subtitles,hasNext=next)
    Dialog(session.returnLocal,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        MobileCastControllerPageRP291(ui,media,actions,mobileTabletRP280(),{devices=true},session.returnLocal)
        if(devices) MobileSheetRP274(tr("Pantalla y audio","Display and audio"),{devices=false},detail=session.name.orEmpty()) {
            MobileNoteRP276(tr("Para escuchar con uno o dos audífonos Bluetooth, elige los dispositivos en Salida multimedia de Android.",
                "For one or two Bluetooth headphones, choose your devices in Android’s Media output panel."))
            MobileSheetRowRP274(tr("Volver al teléfono","Watch on phone"),"phone") {devices=false;session.returnLocal()}
            MobileSheetRowRP274(tr("Detener reproducción","Stop playback"),"close") {devices=false;onExit()}
        }
    }
}
