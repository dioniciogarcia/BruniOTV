@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.miflix.native2.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import com.miflix.native2.data.SourceFactsRP307
import com.miflix.native2.data.SourcePaginationRP12
import com.miflix.native2.data.SourcePickerGroupingRP259
import com.miflix.native2.data.sourceLabelRP298
import com.miflix.native2.model.PartyRole
import com.miflix.native2.model.StreamChoice

internal fun sourceLanguageRP307(code:String)=when(code) {
    "ES-LAT"->tr("Latino","Latin Spanish");"ES-ES"->tr("Castellano","Castilian");"ES"->tr("Español","Spanish");"EN"->tr("Inglés","English")
    "IT"->tr("Italiano","Italian");"FR"->tr("Francés","French");"DE"->tr("Alemán","German");"PT"->tr("Portugués","Portuguese")
    "JA"->tr("Japonés","Japanese");"KO"->tr("Coreano","Korean");"RU"->tr("Ruso","Russian");"UK"->tr("Ucraniano","Ukrainian");"HI"->"Hindi"
    "MULTI"->tr("Varios idiomas","Multiple languages");"Dual audio"->tr("Audio dual","Dual audio");else->code
}

@Composable
private fun SourceTagRP307(text:String,ink:Color,fill:Color) {
    Box(Modifier.heightIn(min=21.dp).clip(RoundedCornerShape(5.dp)).background(fill).padding(horizontal=7.dp,vertical=2.dp),contentAlignment=Alignment.Center) {
        Text(text,color=ink,fontSize=12.sp,lineHeight=16.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
    }
}

/** Quality first, then sound, then where it comes from. The same on every screen that lists links. */
@Composable
internal fun SourceFactsViewRP307(stream:StreamChoice,facts:SourceFactsRP307,ink:Color,paper:Color,modifier:Modifier,lines:Int) {
    val soft=ink.copy(alpha=.7f)
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        if(facts.bare) Text(facts.title.ifBlank {tr("Fuente","Source")},color=ink,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.01).em,maxLines=lines,overflow=TextOverflow.Ellipsis)
        else FlowRow(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalArrangement=Arrangement.spacedBy(5.dp),maxLines=lines) {
            if(facts.quality.isNotBlank()) SourceTagRP307(facts.quality,paper,ink)
            (facts.range+facts.codec).forEach {SourceTagRP307(it,ink,ink.copy(alpha=.13f))}
        }
        val sound=(facts.audio+facts.channels.let {if(it=="2.0") tr("Estéreo","Stereo") else it}).filter {it.isNotBlank()}.joinToString(" · ")
        if(sound.isNotBlank()) Text(sound,color=ink,fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium,maxLines=lines,overflow=TextOverflow.Ellipsis)
        val languages=facts.languages.map(::sourceLanguageRP307).let {if(it.size>3) it.take(3).joinToString(", ")+" +"+(it.size-3) else it.joinToString(", ")}
        val origin=listOf(facts.origin,languages,sourceNameRP298(stream)).filter {it.isNotBlank()}.joinToString(" · ")
        if(origin.isNotBlank()) Text(origin,color=soft,fontSize=13.sp,lineHeight=17.sp,maxLines=lines,overflow=TextOverflow.Ellipsis)
    }
}

/** One link on TV. Its height never changes, so the list stays still while the remote moves. */
@Composable
internal fun TvSourceCardRP307(stream:StreamChoice,playing:Boolean,modifier:Modifier=Modifier,note:String="",onHold:()->Unit,onClick:()->Unit) {
    val facts=remember(stream) {SourceFactsRP307.read(stream)}
    var focused by remember {mutableStateOf(false)}
    val lit=actionFocusVisibleRP64(focused)
    val fill by animateColorAsState(if(lit) Color.White else Color.White.copy(alpha=if(playing) .14f else .05f),tween(130),label="sourceFill")
    val ink=if(lit) TvSkinRP287.dark else Color.White
    val shape=RoundedCornerShape(16.dp)
    Row(modifier.fillMaxWidth().height(88.dp).onFocusChanged {focused=it.isFocused}.remotePressRP287(null,onClick,onHold).semantics {selected=playing}
        .background(fill,shape).border(1.dp,if(playing && !lit) Color.White.copy(alpha=.4f) else TvSkinRP287.line,shape).padding(horizontal=16.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        SourceFactsViewRP307(stream,facts,ink,if(lit) Color.White else TvSkinRP287.dark,Modifier.weight(1f),1)
        Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(4.dp)) {
            if(facts.size.isNotBlank()) Text(facts.size,color=ink,fontSize=15.sp,lineHeight=19.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
            SourceStateRP307(playing,facts.ready,note,ink)
        }
    }
}

@Composable
private fun SourceStateRP307(playing:Boolean,ready:Boolean,note:String,ink:Color) {
    val label=if(playing) tr("Reproduciendo","Playing") else if(note.isNotBlank()) note else if(ready) tr("Lista","Ready") else return
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        MobileGlyphRP274(if(playing) "play" else if(note.isNotBlank()) "friends" else "check",tint=ink.copy(alpha=.8f),filled=playing,size=if(playing) 11.dp else 14.dp)
        Text(label,color=ink.copy(alpha=.8f),fontSize=13.sp,lineHeight=17.sp,fontWeight=FontWeight.Medium,maxLines=1)
    }
}

/** One link on a phone or tablet: a tap plays it, the info button shows the original name. */
@Composable
internal fun MobileSourceCardRP307(stream:StreamChoice,playing:Boolean,download:(()->Unit)?,side:androidx.compose.ui.unit.Dp=20.dp,play:()->Unit) {
    val facts=remember(stream) {SourceFactsRP307.read(stream)}
    var expanded by remember(stream.url) {mutableStateOf(false)}
    val shape=RoundedCornerShape(16.dp)
    Column(Modifier.padding(horizontal=side,vertical=4.dp).fillMaxWidth().clip(shape).background(Color.White.copy(alpha=if(playing) .12f else .055f))
        .border(1.dp,if(playing) Color.White.copy(alpha=.4f) else MobileLookRP274.line,shape).clickable(onClickLabel=tr("Reproducir","Play"),role=Role.Button,onClick=play).semantics {selected=playing}) {
        Row(Modifier.fillMaxWidth().padding(start=14.dp,end=4.dp,top=11.dp,bottom=11.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                SourceFactsViewRP307(stream,facts,Color.White,MobileLookRP274.dark,Modifier.fillMaxWidth(),3)
                if(facts.size.isNotBlank() || playing || facts.ready) FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),itemVerticalAlignment=Alignment.CenterVertically) {
                    if(facts.size.isNotBlank()) Text(facts.size,color=Color.White,fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold)
                    SourceStateRP307(playing,facts.ready,"",Color.White)
                }
            }
            if(download!=null) MobileGlyphButtonRP274("download",tr("Descargar archivo","Download file"),click=download)
            if(facts.names.isNotEmpty()) MobileGlyphButtonRP274("info",if(expanded) tr("Ocultar nombre original","Hide original release") else tr("Ver nombre original","View original release")) {expanded=!expanded}
        }
        if(expanded) Text(facts.names.joinToString("\n"),color=MobileLookRP274.soft,fontSize=12.sp,lineHeight=17.sp,modifier=Modifier.padding(start=14.dp,end=14.dp,bottom=13.dp))
    }
}

/** Side panel whose body scrolls on its own: links, episodes, messages. */
@Composable
internal fun TvListSideRP307(title:String,close:()->Unit,subtitle:String="",width:Dp=500.dp,action:(@Composable ()->Unit)?=null,content:@Composable ColumnScope.()->Unit) {
    Dialog(close,DialogProperties(usePlatformDefaultWidth=false,dismissOnClickOutside=false)) {
        PlayerWindowClearRP298()
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(14.dp).consumeOpeningPress().width(width).tvPanelRP287().padding(horizontal=12.dp)) {
                Row(Modifier.fillMaxWidth().padding(start=14.dp,end=6.dp,top=18.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        TvTitleRP287(title,size=22)
                        if(subtitle.isNotBlank()) Text(subtitle,color=TvSkinRP287.muted,fontSize=14.sp,lineHeight=19.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    action?.invoke()
                }
                content()
            }
        }
    }
}

/** The panel is its own window: ask again until the first choice is on screen. */
internal suspend fun FocusRequester.settleRP307() {for(attempt in 0 until 10) {withFrameNanos {};if(runCatching {requestFocus()}.getOrDefault(false)) return}}

@Composable
internal fun TvSourceNamesRP307(stream:StreamChoice,close:()->Unit) {
    TvSideRP287(tr("Nombre original","Original release"),close,sourceNameRP298(stream),width=460.dp) {first->
        SourceFactsRP307.read(stream).names.ifEmpty {listOf("—")}.forEachIndexed {i,name->
            Text(name,color=Color.White,fontSize=15.sp,lineHeight=22.sp,modifier=Modifier.fillMaxWidth().then(if(i==0) Modifier.focusRequester(first) else Modifier).contentFocusBorder(12.dp).focusable().padding(12.dp))
        }
    }
}

/** Every link for a title on TV. The choice, order, paging and refresh are the ones the app already had. */
@Composable
internal fun TvSourcesRP307(state:AppState,selection:SourceSelection) {
    var group by remember(selection.item.cloudId,selection.season,selection.episode) {mutableStateOf("")}
    var names by remember {mutableStateOf<StreamChoice?>(null)}
    val native=com.miflix.native2.data.TvSourceLookup.NATIVE
    val groups=SourcePickerGroupingRP259.groups(state.orderedSourceAddonsRP2(),selection.streams).toMutableList()
    if(native in selection.providerReports && groups.none {it.id==native}) groups.add(SourcePickerGroupingRP259.Group(native,"BruniO + TorBox"))
    if(state.nativePriorityRP295) groups.sortBy {it.id!=native}
    val matching=SourcePickerGroupingRP259.filtered(selection.streams,group)
    // Films and series list the largest file first; live links keep their own order.
    val filtered=remember(matching,selection.item.type) {if(selection.item.type in listOf("movie","series")) SourcePickerGroupingRP259.largestFirst(matching) else matching}
    val pages=remember(selection.workGeneration,selection.workSequence) {mutableStateMapOf<String,Int>()}
    val sizes=state.sourcePageSizesRP12()
    val rowKey=SourcePickerGroupingRP259::rowKey
    LaunchedEffect(selection.workGeneration,selection.workSequence) {state.inspectAddonOrderRP2()}
    LaunchedEffect(groups) {if(group.isNotBlank() && groups.none {it.id==group}) group=""}
    val playingUrl=state.playerRequest?.takeIf {it.item.cloudId==selection.item.cloudId && it.season==selection.season && it.episode==selection.episode}?.stream?.let {it.sourceUrl.ifBlank {it.url}}
    val links=SourcePaginationRP12.visible(filtered,sizes,pages,playingUrl,groupBy=rowKey)
    val current=links.indexOfFirst {it.sourceUrl.ifBlank {it.url}==playingUrl}
    val start=current.coerceAtLeast(0)
    val list=rememberLazyListState(initialFirstVisibleItemIndex=start)
    val firstLink=remember(selection.workGeneration,selection.workSequence) {FocusRequester()}
    val nextLink=remember {FocusRequester()}
    val tabs=remember {FocusRequester()}
    var nextKey by remember {mutableStateOf<String?>(null)}
    LaunchedEffect(nextKey,links.size) {
        val index=links.indexOfFirst {SourcePaginationRP12.key(it)==(nextKey ?: return@LaunchedEffect)}
        if(index>=0) {list.scrollToItem(index);nextLink.settleRP307();nextKey=null}
    }
    LaunchedEffect(selection.workSequence,links.isNotEmpty()) {
        if(links.isNotEmpty()) {list.scrollToItem(start);firstLink.settleRP307()} else tabs.settleRP307()
    }
    LaunchedEffect(group) {list.scrollToItem(start)}
    val code=if(selection.season>0 && selection.episode>0) " · "+tr("T","S")+selection.season+" E"+selection.episode else ""
    TvListSideRP307(tr("Elegir enlace","Choose a link"),state::closeSourcePicker,selection.item.title+code,width=520.dp,action={
        TvPillRP286(tr("Actualizar enlaces","Refresh links"),"refresh",iconOnly=true) {state.launch {state.refreshPlaybackLinks(selection)}}
    }) {
        val rail=rememberLazyListState()
        LazyRow(Modifier.fillMaxWidth().tvEdgeRP287(rail),state=rail,horizontalArrangement=Arrangement.spacedBy(2.dp)) {
            item(key="") {TvTextTabRP287(tr("Todos","All"),group.isBlank(),Modifier.focusRequester(tabs)) {group=""}}
            items(groups,key={it.id}) {row->TvTextTabRP287(sourceLabelRP298(row.label),group==row.id) {group=row.id}}
        }
        // Two lines are always kept here: the text changes while add-ons answer.
        val status=noticeRP264(sourceProviderStatus(selection,group,groups,links.size)).ifBlank {
            if(links.size<filtered.size) tr("${links.size} de ${filtered.size} enlaces","${links.size} of ${filtered.size} links") else tr("${links.size} enlaces","${links.size} links")}
        Box(Modifier.fillMaxWidth().height(44.dp).padding(horizontal=14.dp),contentAlignment=Alignment.CenterStart) {
            Text(status,color=TvSkinRP287.muted,fontSize=13.sp,lineHeight=17.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        val guest=state.partyRole==PartyRole.GUEST
        if(guest) {
            TvNoteRP287(tr("Este enlace se cambia solo para ti · sigues sincronizado con el anfitrión","This link changes only for you · You stay synced with the host"),Modifier.padding(start=14.dp,end=14.dp,bottom=8.dp))
            if(state.watchParty?.sourceName?.isNotBlank()==true && state.watchParty?.shareStream==true)
                TvRowRP287(tr("Usar fuente de la sala","Use party source"),detail=state.watchParty?.sourceName.orEmpty(),detailLines=1,lead={ink,_->MobileGlyphRP274("friends",tint=ink,size=19.dp)}) {state.launch {state.socialAction {state.usePartySource()}}}
        }
        if(nativeHiddenByLanguageRP297(selection)) TvRowRP287(tr("Mostrar todos los idiomas","Show all languages"),lead={ink,_->MobileGlyphRP274("globe",tint=ink,size=19.dp)}) {state.launch {state.showAllNativeLanguagesRP297(selection)}}
        LazyColumn(Modifier.weight(1f).fillMaxWidth().tvFadeRP287(),state=list,verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(top=4.dp,bottom=44.dp)) {
            items(links.size,key={SourcePaginationRP12.key(links[it])}) {index->
                val stream=links[index]
                TvSourceCardRP307(stream,index==current,if(SourcePaginationRP12.key(stream)==nextKey) Modifier.focusRequester(nextLink) else if(index==start) Modifier.focusRequester(firstLink) else Modifier,
                    note=if(guest && com.miflix.native2.data.PartySourcePolicy.key(stream)==state.watchParty?.sourceKey) tr("Fuente de la sala","Party source") else "",
                    onHold={names=stream}) {state.launch {state.playSelectedSource(selection,stream)}}
            }
            if(links.size<filtered.size) item(key="load-more-sources") {
                TvRowRP287(tr("Cargar más enlaces","Load more links"),lead={ink,_->MobileGlyphRP274("plus",tint=ink,size=19.dp)}) {
                    val before=links.map {SourcePaginationRP12.key(it)}.toSet()
                    filtered.map(rowKey).distinct().forEach {name->pages[name]=(pages[name] ?: 1)+1}
                    nextKey=SourcePaginationRP12.visible(filtered,sizes,pages,playingUrl,groupBy=rowKey).firstOrNull {SourcePaginationRP12.key(it) !in before}?.let {SourcePaginationRP12.key(it)}
                }
            }
        }
    }
    names?.let {TvSourceNamesRP307(it) {names=null}}
}