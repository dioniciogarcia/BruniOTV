@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.miflix.native2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.miflix.native2.model.CastMember
import com.miflix.native2.model.EpisodeSummary
import com.miflix.native2.model.MediaDetails
import com.miflix.native2.model.MediaSummary
import kotlinx.coroutines.delay

/** Artwork over the whole screen, dark where the words and the list sit. */
@Composable
internal fun TvStageRP287(art:Any?,side:Float=.62f) {
    val shade=Color(0xFF060608)
    Box(Modifier.fillMaxSize().background(shade)) {
        LoadingArtworkRP58(art,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to shade.copy(alpha=.78f),.34f to shade.copy(alpha=.42f),.52f to shade.copy(alpha=side*.8f),.62f to shade.copy(alpha=side),1f to shade.copy(alpha=(side+.12f).coerceAtMost(1f)))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to shade.copy(alpha=.45f),.24f to shade.copy(alpha=.08f),.5f to shade.copy(alpha=.24f),1f to shade.copy(alpha=.94f))))
    }
}

/** Long names step down in size instead of being cut. */
internal fun tvHeroSizeRP287(title:String)=when {title.length<=16->46;title.length<=26->40;title.length<=44->32;else->27}

/** Row of text tabs. Coming back from the content always lands on the open tab, so nothing changes by accident. */
@Composable
internal fun TvTabStripRP287(tabs:List<Pair<String,String>>,open:String,modifier:Modifier=Modifier,onFocusOpen:Boolean=true,onOpen:(String)->Unit) {
    val current=remember {FocusRequester()}
    var candidate by remember {mutableStateOf<String?>(null)}
    val latest by rememberUpdatedState(onOpen)
    LaunchedEffect(candidate) {candidate?.takeIf {onFocusOpen && it!=open}?.let {delay(240);latest(it)}}
    Row(modifier.focusProperties {onEnter={runCatching {current.requestFocus()}}}.focusGroup(),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically) {
        tabs.forEach {(id,label)->
            TvTextTabRP287(label,id==open,if(id==open) Modifier.focusRequester(current) else Modifier,
                onFocus={if(it) candidate=id else if(candidate==id) candidate=null}) {candidate=null;latest(id)}
        }
    }
}

/** Restored or delayed navigation must never open an episode panel for a movie. */
internal fun tvDetailSectionRP321(type:String,section:String,kids:Boolean=false):String = when {
    section=="episodes" && type=="series" -> "episodes"
    section=="cast" && !kids -> "cast"
    section=="similar" || section=="info" -> section
    type=="series" -> "episodes"
    kids -> "similar"
    else -> "cast"
}

/** Right side of Detalle: one list at a time. */
@Composable
internal fun TvDetailPanelRP287(state:AppState,item:MediaSummary,details:MediaDetails?,cast:List<CastMember>,tab:String,modifier:Modifier,
        similar:List<MediaSummary>,similarLoading:Boolean,similarLoaded:Boolean,castFocus:FocusRequester,similarFocus:FocusRequester,
        episodeFocus:FocusRequester,onEpisodeOptions:(EpisodeSummary)->Unit) {
    val activeTab=tvDetailSectionRP321(item.type,tab,state.kidsMode)
    Column(modifier) {
        Text(when(activeTab) {
            "episodes"->tr("Episodios","Episodes")
            "cast"->tr("Reparto","Cast")
            "similar"->tr("Similares","Similar")
            else->if(state.kidsMode) tr("Información","Information") else tr("Información y comentarios","Info & comments")
        },color=Color.White,fontSize=18.sp,fontWeight=FontWeight.SemiBold,
            modifier=Modifier.fillMaxWidth().padding(start=6.dp,top=7.dp,bottom=10.dp))
        when(activeTab) {
            "episodes"->TvEpisodesRP287(state,item,details,episodeFocus,onEpisodeOptions)
            "cast"->if(cast.isEmpty()) TvNoteRP287(tr("El reparto no está disponible.","The cast is not available."),Modifier.padding(14.dp)) else
                LazyVerticalGrid(GridCells.Fixed(4),Modifier.fillMaxSize().tvFadeRP287(top=6.dp),contentPadding=PaddingValues(top=12.dp,bottom=60.dp),
                    horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    itemsIndexed(cast,key={_,it->"${it.creditRole}:${it.id}:${it.name}"}) {i,person->
                        CastCard(person,state,modifier=if(i==0) Modifier.focusRequester(castFocus) else Modifier)
                    }
                }
            "similar"->if(similar.isEmpty()) TvNoteRP287(if(similarLoading || !similarLoaded) tr("Buscando títulos similares…","Finding similar titles…") else tr("No hay sugerencias disponibles.","No similar titles are available."),Modifier.padding(14.dp)) else
                LazyVerticalGrid(GridCells.Fixed(3),Modifier.fillMaxSize().tvFadeRP287(top=6.dp),contentPadding=PaddingValues(start=8.dp,end=8.dp,top=12.dp,bottom=60.dp),
                    horizontalArrangement=Arrangement.spacedBy(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    itemsIndexed(similar,key={_,it->it.cloudId}) {i,title->
                        TvPosterRP287(title,if(i==0) Modifier.focusRequester(similarFocus) else Modifier) {state.launch {state.open(title)}}
                    }
                }
            else->LazyColumn(Modifier.fillMaxSize().tvFadeRP287(top=6.dp),contentPadding=PaddingValues(start=6.dp,end=6.dp,top=10.dp,bottom=60.dp),verticalArrangement=Arrangement.spacedBy(24.dp)) {
                item(key="info") {
                    Column(Modifier.fillMaxWidth().contentFocusBorder(14.dp).focusable().padding(8.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        if(item.overview.isNotBlank()) Text(item.overview,color=TvLookRP286.ink,fontSize=15.sp,lineHeight=22.sp)
                        for((label,value) in listOf(tr("Géneros","Genres") to details?.genres.orEmpty().joinToString(", "),tr("Estreno","Release Info") to details?.releaseInfo.orEmpty(),tr("Duración","Runtime") to details?.runtimeText.orEmpty(),
                            tr("País de origen","Origin Country") to details?.originCountry.orEmpty(),tr("Idioma original","Original Language") to details?.originalLanguage.orEmpty())) if(value.isNotBlank()) Row {
                            Text(label,color=TvSkinRP287.muted,fontSize=15.sp,lineHeight=21.sp,modifier=Modifier.width(138.dp))
                            Text(value,color=Color.White,fontSize=15.sp,lineHeight=21.sp,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
                        }
                    }
                }
                if(!state.kidsMode) item(key="reviews") {Box(Modifier.padding(horizontal=8.dp)) {TraktCommentsSection(state,item,compact=true)}}
            }
        }
    }
}

@Composable
private fun TvEpisodesRP287(state:AppState,item:MediaSummary,details:MediaDetails?,episodeFocus:FocusRequester,onOptions:(EpisodeSummary)->Unit) {
    if(item.type!="series") return
    val saved=state.progress[item.cloudId]
    val current=state.episodes.indexOfFirst {it.season==saved?.season && it.episode==saved.episode}
    val list=rememberLazyListState(initialFirstVisibleItemIndex=current.coerceAtLeast(0))
    val firstVisible by remember(list) {derivedStateOf {list.firstVisibleItemIndex}}
    LaunchedEffect(item.cloudId,state.currentSeason,state.episodes.size) {if(state.episodes.isNotEmpty()) list.scrollToItem(current.coerceAtLeast(0))}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {if((details?.seasonCount ?: 0)>0) SeasonSelector(state,details?.seasonCount ?: 0,Modifier.fillMaxWidth())}
        TvPillRP286(if(state.showUnwatchedDetailsRP20) tr("Ocultar spoilers","Hide spoilers") else tr("Mostrar detalles","Show details"),if(state.showUnwatchedDetailsRP20) "eyeRP287" else "eyeOffRP287",
            iconOnly=true) {state.saveShowUnwatchedDetailsRP20(!state.showUnwatchedDetailsRP20)}
    }
    LazyColumn(Modifier.fillMaxSize().tvFadeRP287(top=6.dp),state=list,contentPadding=PaddingValues(start=6.dp,end=6.dp,top=10.dp,bottom=60.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        itemsIndexed(state.episodes,key={_,it->"${it.season}:${it.episode}"}) {i,ep->
            TvEpisodeRowRP287(ep,state.hideEpisodeSpoilersRP20(item,ep),modifier=if(i==firstVisible) Modifier.focusRequester(episodeFocus) else Modifier,progress=saved?.percent?.takeIf {i==current},left=MobileHomeFormatRP274.minutesLeft(saved).takeIf {i==current},watched=state.episodeWatched(item,ep),onHold={onOptions(ep)}) {
                state.launch {state.socialAction {state.playEpisode(ep)}}
            }
        }
    }
}

/** Shared by Detalle and the player. */
@Composable
internal fun TvEpisodeRowRP287(ep:EpisodeSummary,hidden:Boolean,modifier:Modifier=Modifier,playing:Boolean=false,progress:Double?=null,left:Long?=null,watched:Boolean=false,onHold:()->Unit,onClick:()->Unit) {
    var focused by remember(ep.season,ep.episode) {mutableStateOf(false)}
    val number=if(ep.absoluteEpisodeRP102>0) ep.absoluteEpisodeRP102 else ep.displayEpisode
    Row(modifier.fillMaxWidth().onFocusChanged {focused=it.isFocused}.outlineRP286(focused,14.dp)
        .remotePressRP287(null,onClick,onHold).background(Color.White.copy(alpha=if(focused) .14f else if(playing) .1f else 0f),RoundedCornerShape(14.dp)).padding(6.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        Box(Modifier.width(132.dp).aspectRatio(16f/9f).clip(RoundedCornerShape(10.dp))) {
            EpisodeArtwork(ep,hidden,Modifier.fillMaxSize())
            TvProgressRP286(progress,8.dp)
            if(playing || watched) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).background(TvSkinRP287.dark.copy(alpha=.8f),androidx.compose.foundation.shape.CircleShape),contentAlignment=Alignment.Center) {
                MobileGlyphRP274(if(playing) "play" else "check",filled=playing,size=if(playing) 10.dp else 14.dp)
            }
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text("$number. "+if(hidden) tr("No visto","Not watched") else ep.title,color=Color.White,fontSize=15.sp,lineHeight=19.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.01).em,maxLines=1,overflow=TextOverflow.Ellipsis)
            val facts=listOfNotNull(if(playing) tr("Reproduciendo","Now playing") else if(watched) tr("Visto","Watched") else null,left?.let {tr("Quedan $it min","$it min left")} ?: ep.runtimeMinutesRP150.takeIf {it>0}?.let {"$it min"},
                ep.rating.takeIf {!hidden && it>0}?.let {"★ %.1f".format(it)},ep.airDate.takeIf {it.isNotBlank()}).joinToString(" · ")
            if(facts.isNotBlank()) Text(facts,color=TvLookRP286.ink,fontSize=13.sp,lineHeight=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(if(hidden) tr("Mantén pulsado para ver las opciones","Hold for episode options") else ep.overview.ifBlank {tr("Sin sinopsis disponible","Synopsis unavailable")},
                color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=17.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }
}

/** Left side of Detalle: name, facts, synopsis and the main actions. [panel] is the list on the right. */
@Composable
internal fun TvDetailLayoutRP287(state:AppState,item:MediaSummary,details:MediaDetails?,playFocus:FocusRequester,modifier:Modifier,onBack:()->Unit,onPlayFocus:(Boolean)->Unit,
        onPlay:()->Unit,onTrailer:()->Unit,onMore:()->Unit,tab:String,onTab:(String)->Unit,panel:@Composable (Modifier)->Unit) {
    val saved=state.progress[item.cloudId]
    val resume=(saved?.season ?: 0)>0 && (saved?.episode ?: 0)>0 && (saved?.percent ?: 0.0)<96.0
    BoxWithConstraints(modifier.fillMaxSize().padding(start=TvLookRP286.margin,end=TvLookRP286.margin-6.dp)) {
      val panelWidth=(maxWidth*.46f).coerceAtMost(414.dp)
      val compactHeight=maxHeight<390.dp
      val detailPillWidth=((maxWidth-panelWidth-24.dp-12.dp)/3f).coerceAtLeast(0.dp)
      Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.padding(top=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                BackIconButton(onClick=onBack)
                WatchedFriendsBadgeRP93(state,item)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(bottom=if(compactHeight) 16.dp else 32.dp),verticalArrangement=Arrangement.spacedBy(if(compactHeight) 6.dp else 8.dp)) {
                state.assistantDescriptionRP157?.let {Text(it,color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=18.sp,maxLines=2,overflow=TextOverflow.Ellipsis)}
                observeCardFreshness(item)?.let {CardFreshnessTag(it,Modifier)}
                TvTitleRP287(item.title,size=if(compactHeight) minOf(34,tvHeroSizeRP287(item.title)) else tvHeroSizeRP287(item.title),lines=if(!compactHeight && item.title.length>44) 3 else 2)
                val seasons=details?.seasonCount?.takeIf {item.type=="series" && it>0}?.let {if(it==1) tr("1 temporada","1 season") else "$it "+tr("temporadas","seasons")}
                val facts=listOfNotNull(details?.genres?.firstOrNull() ?: if(item.type=="series") tr("Serie","Series") else tr("Película","Movie"),item.year,seasons ?: details?.runtimeText,
                    item.rating.takeIf {it>0}?.let {"★ %.1f".format(it)}).filter {it.isNotBlank()}.joinToString("  ·  ")
                Text(facts,color=Color.White,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium,maxLines=2)
                if(state.selectedUpcoming && !details?.releaseDate.isNullOrBlank()) Text(tr("Próximamente","Coming soon")+" · ${details?.releaseDate}",color=Color.White,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.SemiBold)
                if(item.overview.isNotBlank()) Text(item.overview,color=TvLookRP286.ink,fontSize=15.sp,lineHeight=21.sp,maxLines=if(compactHeight) 2 else 3,overflow=TextOverflow.Ellipsis)
                val label=when {
                    state.selectedUpcoming->if(item.cloudId in state.favorites) tr("Te avisaremos","Reminder set") else tr("Avisarme","Notify me")
                    item.type=="movie" && (saved?.percent ?: 0.0) in 1.0..95.0->tr("Continuar","Resume")
                    item.type=="series" && resume->{
                        val shown=saved?.let {state.tmdb.displayEpisode(item.id,it.season,it.episode)}
                        tr("Continuar T","Continue S")+"${shown?.first} E${shown?.second}"
                    }
                    item.type=="series" && (saved?.percent ?: 0.0)>=96.0 && state.primaryEpisodeRP292(item)!=null->{
                        val canonical=state.primaryEpisodeRP292(item)!!
                        val shown=state.tmdb.displayEpisode(item.id,canonical.first,canonical.second)
                        tr("Reproducir T","Play S")+"${shown.first} E${shown.second}"
                    }
                    else->tr("Reproducir","Play")
                }
                // The captions have a fixed height: focus and translation never shift the circles.
                Row(Modifier.fillMaxWidth().padding(top=4.dp).focusGroup(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    TvDetailCaptionActionRP315(
                        if(state.selectedUpcoming) tr("Avisarme","Notify me") else if(label.startsWith(tr("Continuar","Resume")) || (item.type=="series" && resume)) tr("Continuar","Resume") else tr("Reproducir","Play"),
                        label,if(!state.selectedUpcoming) "play" else if(item.cloudId in state.favorites) "check" else "bell",
                        Modifier.width(detailPillWidth),buttonModifier=Modifier.focusRequester(playFocus).fillMaxWidth(),iconOnly=false,
                        displayLabel=if(item.type=="series" && !state.selectedUpcoming && (label.startsWith(tr("Continuar T","Continue S")) || label.startsWith(tr("Reproducir T","Play S")))) label.substringAfter(' ') else label,onFocus=onPlayFocus,onHold=onMore,onClick=onPlay)
                    val added=item.cloudId in state.favorites
                    TvDetailCaptionActionRP315(tr("Mi lista","My List"),if(added) tr("Quitar de Mi lista","Remove from My List") else tr("Mi lista","My List"),
                        if(added) "check" else "plus",Modifier.weight(1f)) {state.toggleFavorite(item)}
                    if(tvDetailShortcutRP315(item.type)=="episodes") {
                        TvDetailCaptionActionRP315(tr("Episodios","Episodes"),tr("Episodios","Episodes"),"episodes",Modifier.weight(1.1f),selected=tab=="episodes") {onTab("episodes")}
                    } else {
                        TvDetailCaptionActionRP315(tr("Tráiler","Trailer"),tr("Tráiler","Trailer"),"trailer",Modifier.weight(1f),onClick=onTrailer)
                    }
                    if(!state.kidsMode) TvDetailCaptionActionRP315(tr("Sala","Party"),tr("Sala","Party"),"friends",Modifier.weight(1f)) {state.screen=Screen.WATCH_PARTY}
                    TvDetailCaptionActionRP315(tr("Opciones","Options"),tr("Opciones","Options"),"more",Modifier.weight(1f),onClick=onMore)
                }
                // These are navigation controls, not a second set of buttons in the right panel.
                Row(Modifier.fillMaxWidth().focusGroup(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                    if(!state.kidsMode) TvDetailSectionRP326(tr("Reparto","Cast"),tab=="cast",Modifier.width(detailPillWidth)) {onTab("cast")}
                    TvDetailSectionRP326(tr("Similares","Similar"),tab=="similar",Modifier.width(detailPillWidth)) {onTab("similar")}
                    TvDetailSectionRP326("Info",tab=="info",Modifier.width(detailPillWidth)) {onTab("info")}
                }
                val left=MobileHomeFormatRP274.minutesLeft(saved)
                if(!state.selectedUpcoming && left!=null && (saved?.percent ?: 0.0) in 1.0..95.0) Row(Modifier.padding(top=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    MobileProgressRP274(saved?.percent ?: 0.0,Modifier.weight(1f))
                    Text(tr("Quedan $left min","$left min left"),color=TvLookRP286.ink,fontSize=14.sp,lineHeight=18.sp)
                }
            }
        }
        panel(Modifier.width(panelWidth).fillMaxHeight())
      }
    }
}

/** The dedicated episode shortcut is only available for series; movies retain Trailer. */
internal fun tvDetailShortcutRP315(type:String)=if(type=="series") "episodes" else "trailer"

@Composable
private fun TvDetailCaptionActionRP315(caption:String,label:String,icon:String,modifier:Modifier=Modifier,
    buttonModifier:Modifier=Modifier,iconOnly:Boolean=true,selected:Boolean=false,displayLabel:String=label,onFocus:(Boolean)->Unit={},
    onHold:(()->Unit)?=null,onClick:()->Unit) {
    var focused by remember {mutableStateOf(false)}
    val captionInk=if(focused || selected) Color.White else TvSkinRP287.muted
    Column(modifier, horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(32.dp),contentAlignment=Alignment.BottomCenter) {
            Text(caption,color=captionInk,fontSize=11.sp,lineHeight=13.sp,fontWeight=if(focused || selected) FontWeight.SemiBold else FontWeight.Medium,
                textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(bottom=4.dp))
        }
        val ink=if(focused) TvLookRP286.dark else Color.White
        Row(buttonModifier.height(44.dp).then(if(iconOnly) Modifier.width(44.dp) else Modifier)
            .onFocusChanged {if(focused!=it.isFocused) {focused=it.isFocused;onFocus(it.isFocused)}}
            .remotePressRP287(label,onClick,onHold)
            .background(if(focused) Color.White else TvLookRP286.glass,CircleShape)
            .then(if(selected && !focused) Modifier.border(1.dp,Color.White.copy(alpha=.8f),CircleShape) else Modifier)
            .padding(horizontal=if(iconOnly) 0.dp else 10.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally)) {
            MobileGlyphRP274(icon,tint=ink,filled=icon=="play",size=if(icon=="play") 14.dp else 19.dp)
            if(!iconOnly) Text(displayLabel,color=ink,fontSize=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TvDetailSectionRP326(label:String,selected:Boolean,modifier:Modifier=Modifier,onClick:()->Unit) {
    var focused by remember {mutableStateOf(false)}
    Box(modifier.height(44.dp).onFocusChanged {focused=it.isFocused}
        .remotePressRP287(label,onClick,null)
        .background(if(focused) Color.White else TvLookRP286.glass,CircleShape)
        .then(if(selected && !focused) Modifier.border(1.dp,Color.White.copy(alpha=.8f),CircleShape) else Modifier)
        .padding(horizontal=8.dp),contentAlignment=Alignment.Center) {
        Text(label,color=if(focused) TvLookRP286.dark else Color.White,fontSize=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
