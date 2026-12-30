package com.miflix.native2.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Text

/** Big value with its − and + steps in two columns. The remote starts on the first one. */
@Composable
internal fun TvStepperRP307(value:String,first:FocusRequester,steps:List<Pair<String,()->Unit>>) {
    Text(value,color=Color.White,fontSize=34.sp,lineHeight=40.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.02).em,maxLines=1,modifier=Modifier.padding(start=14.dp,top=4.dp,bottom=8.dp))
    CompositionLocalProvider(LocalTvListRP287 provides false) {
        Column(Modifier.padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            steps.chunked(2).forEachIndexed {row,pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed {i,(label,run)->FocusButton(label,modifier=Modifier.weight(1f).then(if(row==0 && i==0) Modifier.focusRequester(first) else Modifier),onClick=run)}
            }}
        }
    }
}

/** Read-only values. Each group takes the remote once, so Down moves through the panel. */
@Composable
internal fun TvFactsRP307(title:String,facts:List<Pair<String,String>>,modifier:Modifier=Modifier) {
    Column(modifier.fillMaxWidth().contentFocusBorder(14.dp).focusable().padding(horizontal=14.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(title,color=Color.White,fontSize=16.sp,lineHeight=21.sp,fontWeight=FontWeight.SemiBold)
        facts.forEach {(label,value)->Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top) {
            Text(label,color=TvSkinRP287.muted,fontSize=14.sp,lineHeight=19.sp,modifier=Modifier.width(150.dp))
            Text(value,color=Color.White,fontSize=14.sp,lineHeight=19.sp,modifier=Modifier.weight(1f))
        }}
    }
}
