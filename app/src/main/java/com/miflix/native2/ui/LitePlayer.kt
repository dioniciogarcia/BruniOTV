package com.miflix.native2.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.miflix.native2.data.EasyPlaybackRP89
import com.miflix.native2.model.EpisodeSummary
import kotlinx.coroutines.delay

/** BruniO Lite only. Everything here changes at once: no animation, blur or picture loading on small devices. */
internal object LitePlayer {
    val dark=Color(0xFF101012)
    val soft=Color(0xFFD6D6DA)
    val rest=Color(0x33FFFFFF)
    val shade=Brush.verticalGradient(0f to Color.Transparent,.26f to Color.Transparent,.54f to Color(0xA8000000),1f to Color(0xF5000000))
    /** Long enough to read the labels and choose without hurrying. */
    const val HIDE_MS=5_000L
    fun titleSize(title:String)=when {title.length>44->25;title.length>28->30;else->37}
    /** Share of the screen kept free under the subtitles while the controls are up. */
    fun subtitleSpace(controls:Boolean,live:Boolean)=if(!controls) .08f else if(live) .42f else .54f
    fun episode(season:Int,episode:Int,title:String?)="Temporada $season · Episodio $episode"+title?.takeIf {it.isNotBlank()}?.let {" · $it"}.orEmpty()
}

@Composable
internal fun LitePlayerControls(request:PlayerRequest,episode:EpisodeSummary?,paused:Boolean,position:Long,duration:Long,seekable:Boolean,subtitles:Boolean,playFocus:FocusRequester,
        quiet:Boolean,onInteraction:()->Unit,onPlay:()->Unit,onSeek:(Long)->Unit,onNext:(()->Unit)?,onAudio:()->Unit,onSubtitles:()->Unit,onChannels:()->Unit) {
    val vod=!request.live || request.sportsRecordingRP72
    val seekFocus=remember {FocusRequester()}
    val above=if(vod) Modifier.focusProperties {up=seekFocus} else Modifier
    Box(Modifier.fillMaxSize().alpha(if(quiet) 0f else 1f).background(LitePlayer.shade)) {
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start=48.dp,end=48.dp,bottom=28.dp)) {
            Text(request.item.title,color=Color.White,fontSize=LitePlayer.titleSize(request.item.title).sp,lineHeight=(LitePlayer.titleSize(request.item.title)*1.15f).sp,
                fontWeight=FontWeight.Bold,maxLines=if(request.item.title.length>44) 2 else 1,overflow=TextOverflow.Ellipsis)
            val detail=if(!vod) "En vivo" else if(request.live) "Grabación" else if(request.item.type=="series")
                LitePlayer.episode(episode?.displaySeason ?: request.season,episode?.displayEpisode ?: request.episode,episode?.title) else ""
            if(detail.isNotBlank()) Text(detail,color=LitePlayer.soft,fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(vod) LiteSeekBar(request.playbackId,position,duration,seekable,seekFocus,playFocus,onInteraction,onPlay,onSeek)
            else Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                // Each name is centred under its button, so the row is moved out to line up with the title and the times.
                Row(Modifier.offset(x=(-22).dp)) {if(vod) {
                    LiteAction("rewind","rewind","Atrasar",above,seekable,name="Atrasar 10 segundos",onInteraction=onInteraction) {onSeek((position-10_000L).coerceAtLeast(0L))}
                    LiteAction("play",if(paused) "play" else "pause",if(paused) "Reproducir" else "Pausar",above.focusRequester(playFocus),onInteraction=onInteraction,onClick=onPlay)
                    LiteAction("forward","forward","Adelantar",above,seekable,name="Adelantar 10 segundos",onInteraction=onInteraction) {onSeek((position+10_000L).coerceAtMost(duration))}
                    if(onNext!=null) LiteAction("next","skip","Siguiente episodio",above,width=164,onInteraction=onInteraction,onClick=onNext)
                } else LiteAction("channels","live",if(request.liveProvider=="sports") "Ver juegos" else "Canales",Modifier.focusRequester(playFocus),onInteraction=onInteraction,onClick=onChannels)}
                if(!request.live) Row(Modifier.offset(x=16.dp)) {
                    LiteAction("audio","audio","Audio",above,name="Idioma de audio",onInteraction=onInteraction,onClick=onAudio)
                    LiteAction("subtitles","cc",if(subtitles) "Subtítulos: Sí" else "Subtítulos: No",above,width=150,
                        name="Subtítulos en español: "+if(subtitles) "Sí" else "No",onInteraction=onInteraction,onClick=onSubtitles)
                }
            }
        }
    }
}

/** A round button with its name always in view. Under the remote it turns white, with a white ring around it. */
@Composable
private fun LiteAction(key:String,icon:String,label:String,modifier:Modifier,enabled:Boolean=true,width:Int=116,name:String=label,onInteraction:()->Unit,onClick:()->Unit) {
    var focused by remember {mutableStateOf(false)}
    Column(modifier.width(width.dp).alpha(if(enabled) 1f else .4f).tvFocusAnchorRP163("lite:$key").onFocusChanged {focused=it.isFocused;if(it.isFocused) onInteraction()}
        .remoteRP286(name) {onInteraction();if(enabled) onClick()},horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.size(68.dp).then(if(focused) Modifier.border(3.dp,Color.White,CircleShape) else Modifier).padding(6.dp).background(if(focused) Color.White else LitePlayer.rest,CircleShape),contentAlignment=Alignment.Center) {
            val ink=if(focused) LitePlayer.dark else Color.White
            val seconds=icon=="rewind" || icon=="forward"
            MobileGlyphRP274(icon,tint=ink,filled=icon=="play" || icon=="pause" || icon=="skip",size=if(seconds) 42.dp else 28.dp)
            if(seconds) Text("10",Modifier.padding(top=3.dp),color=ink,fontSize=11.sp,lineHeight=13.sp,fontWeight=FontWeight.Bold,maxLines=1)
        }
        Text(label,color=if(focused) Color.White else LitePlayer.soft,fontSize=15.sp,lineHeight=20.sp,fontWeight=if(focused) FontWeight.Bold else FontWeight.Medium,maxLines=1,softWrap=false,
            modifier=Modifier.padding(top=4.dp))
    }
}

/** Left and Right choose the point; the video moves once, when the remote rests or with OK. Holding a key never floods the link with seeks. */
@Composable
private fun LiteSeekBar(playbackId:String,position:Long,duration:Long,enabled:Boolean,seekFocus:FocusRequester,playFocus:FocusRequester,onInteraction:()->Unit,onPlay:()->Unit,onSeek:(Long)->Unit) {
    var focused by remember {mutableStateOf(false)}
    var target by remember(playbackId) {mutableStateOf<Long?>(null)}
    var sent by remember(playbackId) {mutableStateOf(false)}
    val seek by rememberUpdatedState(onSeek)
    val touched by rememberUpdatedState(onInteraction)
    fun send() {target?.takeIf {!sent}?.let {sent=true;seek(it)}}
    LaunchedEffect(target,sent) {if(target!=null) {if(!sent) {delay(600);send()} else {delay(1_500);target=null}}}
    BackHandler(target!=null && !sent) {target=null}
    val shown=(target ?: position).coerceIn(0L,duration.coerceAtLeast(0L))
    val fraction=if(duration>0) (shown.toFloat()/duration).coerceIn(0f,1f) else 0f
    Row(Modifier.fillMaxWidth().padding(top=8.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
        Text(playbackTime(shown),color=Color.White,fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Box(Modifier.weight(1f).height(38.dp).focusRequester(seekFocus).focusProperties {down=playFocus}.tvFocusAnchorRP163("lite:seek")
            .onFocusChanged {focused=it.isFocused;if(it.isFocused) touched() else send()}
            .semantics {contentDescription="Barra de avance: "+playbackTime(shown)+" de "+playbackTime(duration)}
            .onPreviewKeyEvent {event->
                val down=event.type==KeyEventType.KeyDown
                when(event.key) {
                    Key.DirectionLeft,Key.DirectionRight->{
                        if(down && enabled && duration>0) {
                            touched();val next=EasyPlaybackRP89.seekTarget(target ?: position,duration,if(event.key==Key.DirectionLeft) -1 else 1)
                            sent=false;target=next
                        };true
                    }
                    Key.DirectionCenter,Key.Enter,Key.NumPadEnter->{
                        if(down && event.nativeKeyEvent.repeatCount==0) {touched();if(target!=null && !sent) send() else onPlay()};true
                    }
                    else->false
                }
            }.focusable().pointerInput(duration,enabled) {detectTapGestures {if(enabled && size.width>0) {touched();sent=false;target=(it.x/size.width*duration).toLong().coerceIn(0L,duration);send()}}},
            contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val thick=(if(focused) 14.dp else 10.dp).toPx();val top=(size.height-thick)/2;val round=CornerRadius(thick/2)
                drawRoundRect(Color(0x59FFFFFF),Offset(0f,top),Size(size.width,thick),round)
                if(fraction>0) drawRoundRect(Color.White,Offset(0f,top),Size((size.width*fraction).coerceAtLeast(thick),thick),round)
                if(focused) {
                    val spot=Offset((size.width*fraction).coerceIn(16.dp.toPx(),size.width-16.dp.toPx()),size.height/2)
                    drawCircle(LitePlayer.dark,19.dp.toPx(),spot);drawCircle(Color.White,16.dp.toPx(),spot)
                }
            }
        }
        Text(playbackTime(duration),color=LitePlayer.soft,fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.Medium,maxLines=1)
    }
}

/** One wide choice in a Lite menu. */
@Composable
internal fun LiteChoice(label:String,modifier:Modifier=Modifier,selected:Boolean=false,wide:Boolean=true,onClick:()->Unit) {
    var focused by remember {mutableStateOf(false)}
    val ink=if(focused) LitePlayer.dark else Color.White
    Row(modifier.then(if(wide) Modifier.fillMaxWidth() else Modifier).heightIn(min=60.dp).onFocusChanged {focused=it.isFocused}
        .remoteRP286(label+if(selected) ", elegido" else "",onClick).background(if(focused) Color.White else Color(0x1FFFFFFF),RoundedCornerShape(16.dp)).padding(horizontal=20.dp,vertical=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(label,color=ink,fontSize=20.sp,lineHeight=25.sp,fontWeight=if(focused || selected) FontWeight.Bold else FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis,
            modifier=if(wide) Modifier.weight(1f) else Modifier)
        if(selected) MobileGlyphRP274("check",tint=ink,size=26.dp)
    }
}

/** A menu's window can take the remote a little after it appears, and would then pick its first button by itself. */
@Composable
internal fun LiteFirstFocus(first:FocusRequester,vararg again:Any?) {
    val active=LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(active,*again) {for(attempt in 0 until 8) {withFrameNanos {};if(runCatching {first.requestFocus()}.getOrDefault(false) && attempt>0) break}}
}

/** The last seconds of an episode. */
@Composable
internal fun LiteNextEpisode(next:EpisodeSummary,seconds:Long,modifier:Modifier,play:()->Unit,episodes:()->Unit,dismiss:()->Unit,onFocusChanged:(Boolean)->Unit) {
    val first=remember {FocusRequester()}
    LaunchedEffect(next.season,next.episode) {for(attempt in 0 until 4) {withFrameNanos {};if(runCatching {first.requestFocus()}.getOrDefault(false)) break}}
    Column(modifier.onFocusChanged {onFocusChanged(it.hasFocus)}.focusGroup().widthIn(max=620.dp).background(Color(0xF2141416),RoundedCornerShape(22.dp)).padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Siguiente episodio en "+playbackTime(seconds*1000),color=Color.White,fontSize=23.sp,lineHeight=28.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Text(LitePlayer.episode(next.displaySeason,next.displayEpisode,next.title),color=LitePlayer.soft,fontSize=18.sp,lineHeight=23.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            LiteChoice("Ver ahora",Modifier.focusRequester(first),wide=false,onClick=play)
            LiteChoice("Episodios",wide=false,onClick=episodes)
            LiteChoice("Ocultar",wide=false,onClick=dismiss)
        }
    }
}

/** What to do when the video is over. [seconds] is null when nothing starts by itself. */
@Composable
internal fun LitePlaybackEnd(series:Boolean,next:EpisodeSummary?,seconds:Int?,loading:Boolean,retry:Boolean,onNext:()->Unit,onRetry:()->Unit,onBack:()->Unit) {
    val first=remember {FocusRequester()}
    PlayerMenuDialog(onDismissRequest=onBack) {
        LiteFirstFocus(first,next,loading,retry)
        Column(Modifier.fillMaxWidth().padding(26.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(if(series) "Terminó el episodio" else "Terminó la reproducción",color=Color.White,fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold)
            if(next!=null) {
                Text(LitePlayer.episode(next.displaySeason,next.displayEpisode,next.title),color=LitePlayer.soft,fontSize=19.sp,lineHeight=25.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                LiteChoice("Siguiente episodio"+seconds?.let {" · $it s"}.orEmpty(),Modifier.focusRequester(first),onClick=onNext)
            } else if(retry) LiteChoice("Siguiente episodio",Modifier.focusRequester(first),onClick=onRetry)
            else if(loading) Text("Buscando el siguiente episodio…",color=LitePlayer.soft,fontSize=19.sp)
            LiteChoice("Volver",if(next==null && !retry) Modifier.focusRequester(first) else Modifier,onClick=onBack)
        }
    }
}
