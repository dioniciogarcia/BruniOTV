package com.miflix.native2.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.miflix.native2.data.AbsoluteEpisodeRP102
import com.miflix.native2.model.EpisodeSummary
import com.miflix.native2.model.MediaSummary
import com.miflix.native2.model.PartyRole

internal data class EpisodeMarkRP307(val watched:Boolean,val percent:Double?,val left:Long?)

/** Same rule on every screen: a finished episode is "watched", a started one shows how much is left. */
internal fun episodeMarkRP307(state:AppState,item:MediaSummary,ep:EpisodeSummary):EpisodeMarkRP307 {
    val watched=state.episodeWatched(item,ep)
    val saved=MobileDetailFormatRP275.episodeProgress(state.progress,item.cloudId,ep).takeIf {!watched && MobileDetailFormatRP275.unfinished(it)}
    return EpisodeMarkRP307(watched,saved?.percent,MobileHomeFormatRP274.minutesLeft(saved))
}

/** Opening the list always starts on the season being watched, whatever was browsed before. Playback is not touched. */
@Composable
internal fun EpisodesStartRP307(state:AppState,request:PlayerRequest) {
    LaunchedEffect(request.playbackId) {
        if(!AbsoluteEpisodeRP102.enabled(request.item.id) && request.season>0 && state.selected?.cloudId==request.item.cloudId && state.currentSeason!=request.season) state.launch {state.loadSeason(request.season)}
    }
}

/** Episodes beside the video, which keeps playing until one is chosen. */
@Composable
internal fun TvEpisodesPanelRP307(state:AppState,request:PlayerRequest,close:()->Unit) {
    var options by remember {mutableStateOf<EpisodeSummary?>(null)}
    val seasonFocus=remember {FocusRequester()}
    val playing=remember {FocusRequester()}
    val list=rememberLazyListState()
    val index=state.episodes.indexOfFirst {it.season==request.season && it.episode==request.episode}
    val start=index.coerceAtLeast(0)
    var entered by remember {mutableStateOf(false)}
    EpisodesStartRP307(state,request)
    LaunchedEffect(state.currentSeason,state.episodes.size) {
        if(state.episodes.isEmpty()) return@LaunchedEffect
        list.scrollToItem(start)
        if(!entered) {entered=true;playing.settleRP307()}
    }
    LaunchedEffect(Unit) {kotlinx.coroutines.delay(500);if(!entered) seasonFocus.settleRP307()}
    TvListSideRP307(tr("Episodios","Episodes"),close,request.item.title,width=520.dp,action=if(state.partyRole==PartyRole.GUEST) null else ({
        TvPillRP286(tr("Aleatorio","Random"),"shuffleRP307",Modifier.focusRequester(seasonFocus)) {close();state.launch {state.playRandomEpisode(request.item)}}
    })) {
        SeasonSelector(state,state.details?.seasonCount ?: 0,Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth().tvFadeRP287(top=6.dp),state=list,contentPadding=PaddingValues(start=6.dp,end=6.dp,top=10.dp,bottom=44.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            if(state.episodes.isEmpty()) item(key="loading") {TvNoteRP287(tr("Cargando episodios…","Loading episodes…"),Modifier.padding(8.dp))}
            itemsIndexed(state.episodes,key={_,it->"${it.season}:${it.episode}"}) {i,ep->
                val mark=episodeMarkRP307(state,request.item,ep)
                TvEpisodeRowRP287(ep,state.hideEpisodeSpoilersRP20(request.item,ep),if(i==start) Modifier.focusRequester(playing) else Modifier,playing=i==index,progress=mark.percent,left=mark.left,watched=mark.watched,onHold={options=ep}) {
                    close()
                    if(i!=index) state.launch {runCatching {state.stopRandomEpisodes();state.playEpisode(ep)}.onFailure {state.error=it.message}}
                }
            }
        }
    }
    options?.let {ep->EpisodeActionsDialog(state,request.item,ep,beforePlayback=close) {options=null}}
}