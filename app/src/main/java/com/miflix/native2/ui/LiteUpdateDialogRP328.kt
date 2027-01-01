package com.miflix.native2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import com.miflix.native2.BuildConfig

/** A single, large next action; relies on the existing signature-verified updater. */
@Composable
internal fun LiteUpdateDialogRP328(state:AppState,beta:Boolean,close:()->Unit) {
    val context=LocalContext.current
    val focus=remember {FocusRequester()}
    var started by remember(beta) {mutableStateOf(false)}
    LaunchedEffect(beta) {
        started=true
        state.checkForUpdates(beta)
    }
    val checking=!started || state.updateChecking || state.updateIsBeta!=beta && state.updateDownloading.not()
    val info=state.updateInfo.takeIf {started && state.updateIsBeta==beta}
    val downloaded=state.downloadedUpdate!=null && info?.isNewer==true
    val downloading=state.updateDownloading
    val label=when {
        downloading -> "Cancelar descarga"
        checking -> "Cerrar"
        downloaded -> "Instalar actualización"
        info?.isNewer==true -> "Descargar actualización"
        info!=null -> "Cerrar"
        else -> "Buscar de nuevo"
    }
    LaunchedEffect(label) {withFrameNanos {};runCatching {focus.requestFocus()}}
    Dialog(onDismissRequest=close) {
        Column(Modifier.width(520.dp).background(Color(0xFF141414),RoundedCornerShape(22.dp)).padding(24.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text("Actualizar BruniO Lite",fontSize=27.sp,color=Color.White,fontWeight=FontWeight.Bold)
            Text("Versión instalada: "+BuildConfig.VERSION_NAME,fontSize=17.sp,color=Muted)
            val message=when {
                downloading -> if(state.updateTotal>0) "Descargando… "+(state.updateBytes*100/state.updateTotal).coerceIn(0,100)+"%" else "Descargando…"
                checking -> "Buscando actualizaciones…"
                downloaded -> "Descarga lista. Pulsa Instalar."
                info?.isNewer==true -> "Nueva versión disponible: "+info.version
                info!=null -> "Ya tienes la última versión."
                else -> "No se pudo buscar la actualización. Inténtalo de nuevo."
            }
            Text(message,fontSize=21.sp,color=Color.White)
            if(!checking && !downloading && state.updateStatus.isNotBlank()) Text(state.updateStatus,fontSize=17.sp,color=Muted)
            FocusButton(label,Modifier.fillMaxWidth().focusRequester(focus),primary=true) {
                when {
                    downloading -> state.cancelUpdateDownload()
                    checking -> close()
                    downloaded -> state.installUpdate(context)
                    info?.isNewer==true -> state.downloadUpdate()
                    info!=null -> close()
                    else -> state.launch {state.checkForUpdates(beta)}
                }
            }
            if(label!="Cerrar") FocusButton("Volver",Modifier.fillMaxWidth()) {close()}
        }
    }
}
