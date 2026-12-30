package com.miflix.native2.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Lite keeps its own dialogs; everything here draws the TV or the phone look. */
internal val liteRP307:Boolean get()=com.miflix.native2.data.LiteEdition.enabled

/**
 * One frame for every dialog: side panel on TV, sheet or side panel on phones and tablets.
 * Lite gets the box it always had, with [legacy] as its look and [legacyTitle] on top.
 */
@Composable
internal fun FrameRP307(title:String,close:()->Unit,legacy:Modifier=Modifier,gap:Dp=0.dp,subtitle:String="",width:Dp=480.dp,scroll:Boolean=false,
        legacyTitle:(@Composable ColumnScope.()->Unit)?=null,body:@Composable ColumnScope.()->Unit) {
    if(liteRP307) {
        PlayerMenuDialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
            Column(legacy,verticalArrangement=Arrangement.spacedBy(gap)) {legacyTitle?.invoke(this);body()}
        }
        return
    }
    if(LocalMobileBrunioRP133.current) {
        MobilePanelRP279(title,close) {
            if(subtitle.isNotBlank()) MobileNoteRP276(subtitle,Modifier.padding(horizontal=20.dp))
            Column(Modifier.weight(1f).fillMaxWidth().then(if(scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(bottom=if(scroll) 18.dp else 0.dp),verticalArrangement=Arrangement.spacedBy(gap),content=body)
        }
        return
    }
    val panel=remember {FocusRequester()}
    var inside by remember {mutableStateOf(false)}
    TvListSideRP307(title,close,width=width) {
        // The remote always starts inside, on the first thing that can be chosen, unless the dialog already picked one.
        LaunchedEffect(Unit) {for(attempt in 0 until 120) {withFrameNanos {};if(inside) break;if(attempt>1) runCatching {panel.requestFocus()};if(attempt>12) kotlinx.coroutines.delay(100)}}
        CompositionLocalProvider(LocalTvListRP287 provides true) {
            Column(Modifier.weight(1f).fillMaxWidth().focusRequester(panel).onFocusChanged {inside=it.hasFocus}.focusGroup()
                .then(if(scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(bottom=14.dp),verticalArrangement=Arrangement.spacedBy(gap.coerceAtMost(10.dp))) {
                TvNoteRP287(subtitle,Modifier.padding(start=14.dp,end=14.dp,bottom=6.dp))
                body()
            }
        }
    }
}

/** Room at both sides of anything that is not a row. */
internal val sideRP307:Dp @Composable get()=if(LocalMobileBrunioRP133.current) 20.dp else 14.dp

@Composable
internal fun NoteRP307(text:String,modifier:Modifier=Modifier) {
    if(text.isBlank()) return
    if(LocalMobileBrunioRP133.current) MobileNoteRP276(text,modifier.padding(horizontal=20.dp)) else TvNoteRP287(text,modifier.padding(horizontal=14.dp,vertical=6.dp))
}

@Composable
internal fun HeadingRP307(text:String) {
    if(LocalMobileBrunioRP133.current) MobileGroupRP279(text) else TvHeadingRP287(text,Modifier.padding(start=14.dp,top=12.dp,bottom=4.dp))
}

/** One choice, the same words and icon on every screen. */
@Composable
internal fun RowRP307(label:String,icon:String?=null,detail:String="",modifier:Modifier=Modifier,selected:Boolean=false,enabled:Boolean=true,danger:Boolean=false,lead:(@Composable ()->Unit)?=null,onClick:()->Unit) {
    if(LocalMobileBrunioRP133.current) {
        if(lead==null) Box(modifier) {MobileChoiceRP279(label,detail,selected,enabled,icon,onClick)}
        else Row(modifier.fillMaxWidth().padding(start=20.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {lead();Box(Modifier.weight(1f)) {MobileChoiceRP279(label,detail,selected,enabled,icon,onClick)}}
    } else TvRowRP287(label,modifier,detail=detail,enabled=enabled,selected=false,
        lead=if(lead!=null) ({_,_->lead()}) else icon?.let {name->({ink,lit->MobileGlyphRP274(name,tint=if(danger && !lit) TvSkinRP287.danger else ink,size=19.dp)})},
        end=if(selected) ({ink,_->MobileGlyphRP274("check",tint=ink,size=18.dp)}) else null) {if(enabled) onClick()}
}

@Composable
internal fun IconRP307(icon:String,label:String,modifier:Modifier=Modifier,onClick:()->Unit) {
    if(LocalMobileBrunioRP133.current) MobileGlyphButtonRP274(icon,label,modifier,click=onClick) else TvPillRP286(label,icon,modifier,iconOnly=true,onClick=onClick)
}

/** Main answer of a dialog. */
@Composable
internal fun PrimaryRP307(label:String,icon:String="check",modifier:Modifier=Modifier,enabled:Boolean=true,onClick:()->Unit) {
    if(LocalMobileBrunioRP133.current) MobilePillRP274(label,modifier.padding(horizontal=20.dp).fillMaxWidth(),icon,enabled=enabled,click=onClick) else RowRP307(label,icon,modifier=modifier,enabled=enabled,onClick=onClick)
}

@Composable
internal fun TabsRP307(options:List<Pair<String,String>>,selected:String,choose:(String)->Unit) {
    if(LocalMobileBrunioRP133.current) {MobileTabsRP277(options,selected,20.dp,small=true,choose=choose);return}
    val rail=rememberLazyListState((options.indexOfFirst {it.first==selected}-1).coerceAtLeast(0))
    LazyRow(Modifier.fillMaxWidth().tvEdgeRP287(rail),state=rail,horizontalArrangement=Arrangement.spacedBy(2.dp)) {
        items(options,key={it.first}) {(id,label)->TvTextTabRP287(label,id==selected) {choose(id)}}
    }
}

/** Short question or notice. Leaving it with Back never does anything. */
@Composable
internal fun AskRP307(title:String,text:String,close:()->Unit,actions:@Composable ColumnScope.(FocusRequester)->Unit) {
    if(LocalMobileBrunioRP133.current) {val unused=remember {FocusRequester()};MobilePlayerAskRP279(title,text,close) {actions(unused)}}
    else TvSideRP287(title,close,text,width=400.dp,content=actions)
}

/** Answer inside [AskRP307]: a pill on phones, a row on TV. */
@Composable
internal fun AnswerRP307(label:String,icon:String?=null,modifier:Modifier=Modifier,primary:Boolean=false,onClick:()->Unit) {
    if(LocalMobileBrunioRP133.current) MobilePillRP274(label,Modifier.fillMaxWidth(),icon,primary=primary,click=onClick) else RowRP307(label,icon,modifier=modifier,onClick=onClick)
}

/** Same frame for a dialog that keeps its body: Lite draws [old], its box from before, around the very same content. */
@Composable
internal fun BoxRP307(title:String,close:()->Unit,old:@Composable (@Composable ColumnScope.()->Unit)->Unit,subtitle:String="",width:Dp=480.dp,scroll:Boolean=false,
        center:Boolean=false,gap:Dp=10.dp,modifier:Modifier=Modifier,body:@Composable ColumnScope.()->Unit) {
    if(liteRP307) {old(body);return}
    FrameRP307(title,close,subtitle=subtitle,width=width,scroll=scroll) {
        Column((if(scroll) Modifier else Modifier.weight(1f)).fillMaxWidth().then(modifier).padding(horizontal=sideRP307),
            verticalArrangement=Arrangement.spacedBy(gap),horizontalAlignment=if(center) androidx.compose.ui.Alignment.CenterHorizontally else androidx.compose.ui.Alignment.Start,content=body)
    }
}
