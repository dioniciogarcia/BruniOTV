package com.miflix.native2.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.miflix.native2.model.EpisodeSummary
import com.miflix.native2.model.MediaSummary
import com.miflix.native2.model.StreamChoice

/** Links of a channel or a game, with the same cards as movies and episodes. */
@Composable
internal fun ChannelLinksRP307(title:String,rows:List<StreamChoice>,playing:String?,loading:Boolean,message:String,retry:(()->Unit)?,close:()->Unit,choose:(StreamChoice)->Unit) {
    val first=remember {FocusRequester()}
    var names by remember {mutableStateOf<StreamChoice?>(null)}
    val phone=LocalMobileBrunioRP133.current
    val start=rows.indexOfFirst {it.url==playing}.coerceAtLeast(0)
    val list=rememberLazyListState()
    LaunchedEffect(rows) {if(rows.isNotEmpty()) {list.scrollToItem(start);if(!phone) first.settleRP307()}}
    FrameRP307(tr("Elegir enlace","Choose a link"),close,subtitle=title,width=540.dp) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,contentPadding=PaddingValues(bottom=14.dp),verticalArrangement=Arrangement.spacedBy(if(phone) 0.dp else 8.dp)) {
            if(loading) item {NoteRP307(tr("Buscando enlaces…","Finding links…"))} else if(message.isNotBlank()) item {NoteRP307(message)}
            itemsIndexed(rows) {i,stream->
                if(phone) MobileSourceCardRP307(stream,stream.url==playing,null) {choose(stream)}
                else TvSourceCardRP307(stream,stream.url==playing,if(i==start) Modifier.focusRequester(first) else Modifier,onHold={names=stream}) {choose(stream)}
            }
            if(retry!=null && !loading) item {RowRP307(tr("Actualizar enlaces","Refresh links"),"refresh",onClick=retry)}
        }
    }
    names?.let {TvSourceNamesRP307(it) {names=null}}
}

/** Small card over the video. */
internal fun Modifier.noticeRP307():Modifier=background(TvSkinRP287.panel,RoundedCornerShape(18.dp)).border(1.dp,TvSkinRP287.line,RoundedCornerShape(18.dp))

/** Next episode while the credits roll. The text keeps its room, so the card never changes size. */
@Composable
internal fun TvNextRP307(next:EpisodeSummary,poster:String?,seconds:Long,autoplay:Boolean,modifier:Modifier,play:()->Unit,episodes:()->Unit,dismiss:()->Unit,onFocusChanged:(Boolean)->Unit) {
    val first=remember {FocusRequester()}
    LaunchedEffect(next.season,next.episode) {repeat(4) {withFrameNanos {};if(runCatching {first.requestFocus()}.getOrDefault(false)) return@LaunchedEffect}}
    Column(modifier.onFocusChanged {onFocusChanged(it.hasFocus)}.focusGroup().width(480.dp).noticeRP307().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically) {
            AsyncImage(next.still ?: poster,null,Modifier.size(144.dp,81.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha=.06f)),contentScale=ContentScale.Crop)
            Column(Modifier.weight(1f).height(81.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text((if(autoplay) tr("Sigue en ","Next in ") else tr("Termina en ","Ends in "))+"%d:%02d".format(seconds/60,seconds%60),color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=17.sp,maxLines=1)
                Text("${next.displayEpisode}. ${next.title}",color=Color.White,fontSize=17.sp,lineHeight=21.sp,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(next.overview.ifBlank {tr("El siguiente episodio está listo.","Your next episode is ready.")},color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=17.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FocusButton(tr("▶  Reproducir","▶  Play"),modifier=Modifier.focusRequester(first),primary=true,onClick=play)
            FocusButton(tr("Episodios","Episodes"),onClick=episodes)
            FocusButton(tr("Ocultar","Hide"),onClick=dismiss)
        }
    }
}

/** What to do when a title ends, on TV. */
@Composable
internal fun TvEndRP307(item:MediaSummary,next:MobileEndNextRP279?,start:Pair<String,()->Unit>?,others:List<Pair<String,()->Unit>>,recommendations:List<MediaSummary>,open:(MediaSummary)->Unit,rate:()->Unit,close:()->Unit) {
    val first=remember {FocusRequester()}
    LaunchedEffect(next?.title,start==null) {first.settleRP307()}
    FrameRP307(tr("Terminaste","You finished"),close,subtitle=item.title,width=560.dp,scroll=true) {
        if(next!=null) Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp).height(96.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            if(next.art!=null) AsyncImage(next.art,null,Modifier.size(170.dp,96.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha=.06f)),contentScale=ContentScale.Crop)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(next.label,color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(next.title,color=Color.White,fontSize=17.sp,lineHeight=21.sp,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(next.overview,color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=17.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
            }
        }
        start?.let {(label,run)->RowRP307(label,"play",modifier=Modifier.focusRequester(first),onClick=run)}
        others.forEach {(label,run)->RowRP307(label,if(label==tr("Editar cola","Edit queue")) "queue" else "close",onClick=run)}
        RowRP307(tr("Puntuar","Rate"),"star",modifier=if(start==null) Modifier.focusRequester(first) else Modifier,onClick=rate)
        RowRP307(tr("Volver a detalles","Back to details"),"back",onClick=close)
        // Room for the row from the start: it loads after the panel opens.
        HeadingRP307(tr("También te puede gustar","You may also like"))
        LazyRow(Modifier.fillMaxWidth().height(250.dp),contentPadding=PaddingValues(horizontal=14.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            items(recommendations,key={it.cloudId}) {title->MediaCard(title,compact=true,showCaption=true,allowContextMenu=false) {open(title)}}
        }
    }
}