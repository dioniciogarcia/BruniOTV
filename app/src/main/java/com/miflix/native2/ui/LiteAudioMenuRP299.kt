package com.miflix.native2.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.tv.material3.Text
import com.miflix.native2.data.MandanguitaLanguage

internal object LiteAudioNames {
    fun language(language:String?,label:String?):String {
        val code=MandanguitaLanguage.canonical(language).ifBlank {MandanguitaLanguage.canonical(label)}
        return when(code.lowercase()) {
            "es-419" -> "Español latino"
            "es-es" -> "Español de España"
            "es" -> "Español"
            "en","eng","english" -> "Inglés"
            "","und","unknown","mul" -> label?.takeIf {it.isNotBlank()} ?: "Idioma sin identificar"
            else -> java.util.Locale.forLanguageTag(code).getDisplayLanguage(java.util.Locale.forLanguageTag("es")).ifBlank {code}.replaceFirstChar {it.uppercase()}
        }
    }
    /** Plain language names. Only tracks that would read the same get something to tell them apart. */
    fun of(tracks:List<Format>):List<String> {
        val names=tracks.map {language(it.language,it.label)}
        val sound=names.mapIndexed {i,name->if(names.count {it==name}<2 || tracks[i].channelCount<=0) name else name+if(tracks[i].channelCount>2) " · Envolvente" else " · Estéreo"}
        return sound.mapIndexed {i,name->if(sound.count {it==name}<2) name else "$name · Opción "+(sound.take(i+1).count {it==name})}
    }
}

/** Lite-only presentation. Manual selection lasts for this playback, never the family profile. */
@Composable
internal fun LiteAudioMenuRP299(player:Player,tracks:Tracks,manual:TrackSelectionOverride?,
    onSelect:(TrackSelectionOverride?)->Unit,onClose:()->Unit) {
    val first=remember {FocusRequester()}
    val rows=remember(tracks) {
        tracks.groups.filter {it.type==C.TRACK_TYPE_AUDIO}.flatMap {group ->
            (0 until group.length).filter {group.isTrackSupported(it)}.map {group to it}
        }
    }
    val names=remember(rows) {LiteAudioNames.of(rows.map {(group,index)->group.getTrackFormat(index)})}
    // The remote starts on the choice in use.
    val start=remember {if(manual==null) 0 else rows.indexOfFirst {(group,index)->group.mediaTrackGroup==manual.mediaTrackGroup && index in manual.trackIndices}+1}
    val list=rememberLazyListState(start)
    PlayerMenuDialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        LiteFirstFocus(first)
        Column(Modifier.fillMaxSize().padding(horizontal=24.dp,vertical=22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text("Idioma de audio",color=Color.White,fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold)
            LazyColumn(Modifier.weight(1f),list,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                item {LiteChoice("Español automático",if(start==0) Modifier.focusRequester(first) else Modifier,selected=manual==null) {onSelect(null)}}
                itemsIndexed(rows) {i,(group,index) ->
                    val chosen=manual!=null && group.mediaTrackGroup==manual.mediaTrackGroup && index in manual.trackIndices
                    LiteChoice(names[i],if(start==i+1) Modifier.focusRequester(first) else Modifier,selected=chosen) {
                        val current=player.currentTracks.groups.firstOrNull {it.mediaTrackGroup==group.mediaTrackGroup}
                        if(current!=null && index in 0 until current.length && current.isTrackSupported(index)) {
                            onSelect(TrackSelectionOverride(current.mediaTrackGroup,index))
                        } else onClose()
                    }
                }
            }
            LiteChoice("Volver",onClick=onClose)
        }
    }
}
