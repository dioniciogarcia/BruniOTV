package com.miflix.native2.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.miflix.native2.model.EpisodeSummary
import com.miflix.native2.model.MediaSummary
import kotlinx.coroutines.CancellationException

/** Use canonical coordinates, even when the displayed season differs (anime). */
internal object EpisodeDownloadSelectionRP310 {
    fun released(rows:List<EpisodeSummary>,today:String)=rows.filter {
        it.season>0 && it.episode>0 && it.airDate.isNotBlank() && it.airDate<=today
    }.distinctBy {it.season to it.episode}
}

@Composable
internal fun MobileEpisodeDownloadSheetRP310(state:AppState,item:MediaSummary,seasonCount:Int,close:()->Unit) {
    val maxSeason=seasonCount.coerceAtLeast(1)
    var season by remember(item.cloudId) {mutableIntStateOf(state.currentSeason.coerceIn(1,maxSeason))}
    var seasonPicker by remember {mutableStateOf(false)}
    var rows by remember(item.cloudId,season) {mutableStateOf<List<EpisodeSummary>>(emptyList())}
    var checked by remember(item.cloudId,season) {mutableStateOf(setOf<Pair<Int,Int>>())}
    var busy by remember(item.cloudId,season) {mutableStateOf(true)}
    var failed by remember(item.cloudId,season) {mutableStateOf(false)}
    var retry by remember {mutableIntStateOf(0)}
    LaunchedEffect(item.cloudId,season,retry) {
        busy=true;failed=false;rows=emptyList();checked=emptySet()
        try {
            rows=EpisodeDownloadSelectionRP310.released(state.tmdb.browseSeason(item,season),java.time.LocalDate.now().toString())
        } catch(e:CancellationException) {throw e}
        catch(_:Exception) {failed=true}
        finally {busy=false}
    }
    val all=rows.map {it.season to it.episode}.toSet()
    MobileSheetRP274(tr("Descargar episodios","Download episodes"),close,detail=item.title) {
        MobileSheetRowRP274(tr("Temporada ","Season ")+season,"caret") {seasonPicker=!seasonPicker}
        if(seasonPicker) (1..maxSeason).forEach {n->
            MobileSheetRowRP274(tr("Temporada ","Season ")+n,if(n==season) "check" else null) {season=n;seasonPicker=false}
        }
        if(busy) MobileNoteRP276(tr("Cargando episodios…","Loading episodes…"),Modifier.padding(horizontal=20.dp))
        else if(failed) MobileSheetRowRP274(tr("Volver a cargar","Reload"),"refresh") {retry++}
        else if(rows.isEmpty()) MobileNoteRP276(tr("No hay episodios estrenados.","No released episodes."),Modifier.padding(horizontal=20.dp))
        else {
            val selected=checked.intersect(all)
            MobileEpisodeDownloadCheckRP310(tr("Temporada completa","Complete season"),all.isNotEmpty() && selected==all) {
                checked=if(selected==all) emptySet() else all
            }
            MobilePillRP274(tr("Descargar","Download")+" ("+selected.size+")",Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp),
                "download",enabled=selected.isNotEmpty() && !state.mobileDownloadBusyRP134) {
                val chosen=rows.filter {(it.season to it.episode) in selected}
                val whole=selected==all
                close();state.launch {state.downloadMobileSelectionRP310(item,chosen,whole)}
            }
            rows.forEach {ep->
                val key=ep.season to ep.episode
                MobileEpisodeDownloadCheckRP310("${ep.displayEpisode}. ${ep.title}",key in selected) {
                    checked=if(key in checked) checked-key else checked+key
                }
            }
        }
    }
}

@Composable
private fun MobileEpisodeDownloadCheckRP310(label:String,checked:Boolean,toggle:()->Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value=checked,role=Role.Checkbox,onValueChange={toggle()})
        .padding(horizontal=20.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)),
            contentAlignment=Alignment.Center) {
            if(checked) MobileGlyphRP274("check",size=22.dp)
            else androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
                drawRoundRect(Color.White.copy(alpha=.65f),cornerRadius=androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            }
        }
        Text(label,color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
    }
}
