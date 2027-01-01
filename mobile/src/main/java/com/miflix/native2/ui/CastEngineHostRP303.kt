package com.miflix.native2.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.*
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID
import java.util.concurrent.Executors

private val castWorkerRP303 by lazy {Executors.newSingleThreadExecutor()}
private const val SCAN_MS=16000L
/** Own numbering, far from the ids a receiver gives to tracks it finds itself. */
private const val TEXT_TRACKS=5001L

@Composable
internal fun CastEngineHostRP303(state:AppState) {
    val context=LocalContext.current.applicationContext
    val owner=state.localExtrasScope()
    val offline=OfflineModeRP291.active(state)
    val scope=rememberCoroutineScope()
    val engine=remember(state,owner) {ActiveCastRP303(context,state,scope)}
    DisposableEffect(engine) {
        CastBridgeRP291.engine=engine
        onDispose {engine.close();if(CastBridgeRP291.engine===engine) {CastBridgeRP291.engine=null;CastBridgeRP291.sheetOpen=false}}
    }
    LaunchedEffect(offline,state.watchParty!=null,state.kidsMode) {
        if(offline || state.watchParty!=null || state.kidsMode) engine.disconnect()
    }
    LaunchedEffect(state.playerRequest?.playbackId,state.screen,engine.ready,offline,state.watchParty!=null,state.kidsMode) {
        val req=state.playerRequest ?: return@LaunchedEffect
        if(state.screen==Screen.PLAYER && engine.ready!=null && !offline && state.watchParty==null && !state.kidsMode)
            engine.startPlayback(req)
    }
}

private class ActiveCastRP303(private val context:Context,private val state:AppState,private val scope:CoroutineScope):CastEngineRP291 {
    override val ui=MutableStateFlow(CastUiRP291())
    override val media=MutableStateFlow<CastMediaRP291?>(null)
    var ready by mutableStateOf<CastDeviceRP291?>(null); private set
    private var blocked by mutableStateOf<String?>(null)
    private var loadedId by mutableStateOf<String?>(null)
    private var localOfferId by mutableStateOf<String?>(null)
    private var localPosition:(()->Long)?=null
    private var active:PlayerRequest?=null
    private var scanJob:Job?=null
    private var connectJob:Job?=null
    private var watchJob:Job?=null
    private val routes=linkedMapOf<String,MediaRouter.RouteInfo>()
    private val lan=linkedMapOf<String,Receiver267>()
    private val nativeTargets=linkedMapOf<String,BrunioTargetRP303>()
    private var native:BrunioSessionRP303?=null
    private var cast:CastContext?=null
    private var session:CastSession?=null
    private var receiver:Receiver267?=null
    private var inFlight:String?=null
    private var closed=false
    // RP312: what the Audio and Subtitles buttons offer while a title plays on the TV.
    private var texts:CastTextServerRP312?=null
    private var subtitles=emptyList<com.miflix.native2.model.SubtitleChoice>()
    private var loadedTexts=emptyList<String>()
    private var links=emptyList<Pair<com.miflix.native2.model.StreamChoice,CastTrackRP291>>()
    private var rowsFound=emptyList<com.miflix.native2.model.StreamChoice>()
    /** Standing notice of the current title; short notices give way to it. */
    private var notice=""
    private var findJob:Job?=null
    private var trackJob:Job?=null
    private var changing=false
    private val router get()=MediaRouter.getInstance(context)
    private fun allowed()=!closed && !OfflineModeRP291.active(state) && state.watchParty==null && !state.kidsMode
    private fun message(text:String) {ui.value=ui.value.copy(message=text)}
    private fun list()=CastFormatRP291.ordered(routes.values.map {CastDeviceRP291("google:"+it.id,it.name,CastKindRP291.GOOGLE)}+
        lan.values.map {CastDeviceRP291(it.id,it.name,CastKindRP291.DLNA)}+nativeTargets.values.map {CastDeviceRP291(it.id,it.name,CastKindRP291.BRUNIO)}+listOfNotNull(ready))
    private fun publish(link:CastLinkRP291=ui.value.link,device:CastDeviceRP291?=ui.value.device,note:String=ui.value.message) {
        ui.value=CastUiRP291(link,list(),device,note)
    }
    override fun offerLocal(request:PlayerRequest,position:()->Long) {
        if(loadedId!=request.playbackId) {localOfferId=request.playbackId;localPosition=position}
    }
    override fun intercept(request:PlayerRequest):Boolean =
        (loadedId==request.playbackId) ||
        (allowed() && ready!=null && blocked!=request.playbackId && localOfferId!=request.playbackId)

    private suspend fun context():CastContext {
        cast?.let {return it}
        val result=CompletableDeferred<CastContext>()
        CastContext.getSharedInstance(context,castWorkerRP303).addOnSuccessListener {result.complete(it)}
            .addOnFailureListener {result.completeExceptionally(it)}
        val value=withTimeout(8000L) {result.await()}
        cast=value;return value
    }
    override fun scan() {
        if(!allowed()) {publish(CastLinkRP291.UNAVAILABLE,note=tr("Desactiva el modo sin conexión o sal de la sala para transmitir.","Leave offline mode or Watch Party to cast."));return}
        stopScan()
        routes.clear();lan.clear();nativeTargets.clear()
        if(ready==null) publish(CastLinkRP291.SCANNING,null,"")
        else publish(CastLinkRP291.CONNECTED,ready,"")
        scanJob=scope.launch {
            try {
                withTimeoutOrNull(SCAN_MS) {
                    supervisorScope {
                        launch {
                            try {
                                val ctx=context();val selector=ctx.mergedSelector ?: return@launch
                                val r=router
                                fun update() {
                                    routes.clear()
                                    r.routes.filter { !it.isDefault && it.isEnabled && it.matchesSelector(selector) }.forEach {routes[it.id]=it}
                                    publish()
                                }
                                val cb=object:MediaRouter.Callback() {
                                    override fun onRouteAdded(router:MediaRouter,route:MediaRouter.RouteInfo)=update()
                                    override fun onRouteChanged(router:MediaRouter,route:MediaRouter.RouteInfo)=update()
                                    override fun onRouteRemoved(router:MediaRouter,route:MediaRouter.RouteInfo)=update()
                                }
                                r.addCallback(selector,cb,MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
                                try {update();awaitCancellation()} finally {r.removeCallback(cb)}
                            } catch(e:CancellationException) {throw e} catch(_:Exception) { /* DLNA discovery still works. */ }
                        }
                        launch {
                            try {discoverBrunioRP303(context) {nativeTargets[it.id]=it;publish()}}
                            catch(e:CancellationException) {throw e} catch(_:Exception) {}
                        }
                        launch {
                            try {discoverBrunioBroadcastRP323(context) {if(it.id !in nativeTargets) {nativeTargets[it.id]=it;publish()}}}
                            catch(e:CancellationException) {throw e} catch(_:Exception) {}
                        }
                        launch {
                            try {discover267(context) {if(it.kind=="DLNA") {lan[it.id]=it;publish()}}}
                            catch(e:CancellationException) {throw e} catch(_:Exception) {}
                        }
                    }
                }
            } finally {
                if(ui.value.link==CastLinkRP291.SCANNING) publish(CastLinkRP291.IDLE,null,"")
            }
        }
    }
    override fun stopScan() {scanJob?.cancel();scanJob=null;if(ui.value.link==CastLinkRP291.SCANNING) publish(CastLinkRP291.IDLE,null,"")}
    override fun connectIp(ip:String) {
        if(!allowed() || connectJob?.isActive==true || inFlight!=null) return
        val host=runCatching {java.net.URI(com.miflix.native2.data.RemotePolicyRP167.endpoint(ip)).host}.getOrNull()
        if(host.isNullOrBlank()) {message(tr("Introduce la IP privada de la TV (por ejemplo 192.168.1.20).","Enter the TV private IP (for example 192.168.1.20)."));return}
        val target=BrunioTargetRP303("BruniO TV · $host",host)
        nativeTargets[target.id]=target;connect(CastDeviceRP291(target.id,target.name,CastKindRP291.BRUNIO))
    }
    override fun connect(device:CastDeviceRP291) {
        if(!allowed() || connectJob?.isActive==true || inFlight!=null || ready?.id==device.id) return
        if(device.kind==CastKindRP291.BRUNIO) {
            val target=nativeTargets[device.id] ?: run {message(tr("Busca el dispositivo de nuevo.","Scan for the device again."));return}
            publish(CastLinkRP291.CONNECTING,device,tr("Conectando a BruniO TV…","Connecting to BruniO TV…"))
            connectJob=scope.launch {
                var connected:BrunioSessionRP303?=null
                try {
                    connected=withTimeout(10000L) {target.connectDirectRP327()}
                    ensureActive()
                    stopCurrent()
                    native=connected;ready=device;blocked=null
                    publish(CastLinkRP291.CONNECTED,device,tr("Elige una película o serie.","Choose a movie or show."))
                    watchNativeRP322(checkNotNull(connected))
                } catch(e:Exception) {
                    if(e is CancellationException && e !is TimeoutCancellationException) throw e
                    val note=if(e is DirectCastDisabledRP327)
                        tr("En BruniO TV, abre Conectar teléfono / PC y activa Sin código una sola vez.","On BruniO TV, open Connect phone / PC and turn on Without code once.")
                    else tr("No se pudo conectar. Actualiza BruniO TV y comprueba la red.","Unable to connect. Update BruniO TV and check the network.")
                    if(ready!=null) publish(CastLinkRP291.CONNECTED,ready,note)
                    else publish(CastLinkRP291.DISCONNECTED,device,note)
                } finally {
                    connected?.let {orphan->if(native!==orphan) withContext(NonCancellable) {runCatching {withTimeout(1500L) {orphan.releaseRP327()}}}}
                    if(ui.value.link==CastLinkRP291.CONNECTING) publish(if(ready==null) CastLinkRP291.IDLE else CastLinkRP291.CONNECTED,ready,"")
                }
            }
            return
        }
        val route=routes[device.id.removePrefix("google:")]
        val target=lan[device.id]
        if(device.kind==CastKindRP291.GOOGLE && route==null || device.kind==CastKindRP291.DLNA && target==null || device.kind==CastKindRP291.BRUNIO) {
            message(tr("Busca el dispositivo de nuevo.","Scan for the device again."));return
        }
        connectJob=scope.launch {
            val previous=active;val previousPosition=media.value?.positionMs
            stopCurrent()
            publish(CastLinkRP291.CONNECTING,device,"")
            try {
                withTimeout(20000L) {
                    if(device.kind==CastKindRP291.GOOGLE) {
                        val sessions=context().sessionManager
                        val selected=checkNotNull(route)
                        val old=sessions.currentCastSession
                        val switching=router.selectedRoute.id!=selected.id
                        if(switching) selected.select()
                        while(true) {
                            val candidate=sessions.currentCastSession
                            if(candidate?.isConnected==true && router.selectedRoute.id==selected.id && (!switching || old!==candidate)) {
                                session=candidate;break
                            }
                            delay(200)
                        }
                    } else {
                        val dlna=checkNotNull(target)
                        dlna.status303()
                        receiver=dlna
                    }
                }
                ensureActive();ready=device;blocked=null
                publish(CastLinkRP291.CONNECTED,device,tr("Elige una película o serie para reproducirla en la TV.","Choose a movie or show to play on the TV."))
                if(previous!=null && state.screen!=Screen.PLAYER) {
                    state.playerRequest=previous.copy(resumeMs=previousPosition ?: previous.resumeMs,playbackId=UUID.randomUUID().toString())
                    state.miniPlayer=false;state.screen=Screen.PLAYER
                }
            } catch(e:CancellationException) {throw e}
            catch(_:Exception) {
                ready=null;session=null;receiver=null
                publish(CastLinkRP291.DISCONNECTED,device,tr("No se pudo conectar. Busca el dispositivo de nuevo.","Unable to connect. Scan for the device again."))
            }
        }
    }
    private fun matchesNative(req:PlayerRequest,status:org.json.JSONObject):Boolean = status.optBoolean("active") && status.optString("cloud")==req.item.cloudId && (req.item.type!="series" || status.optInt("season")==req.season && status.optInt("episode")==req.episode)
    private fun direct(req:PlayerRequest):Boolean = castDirectRP303(req.stream.url,req.stream.requestHeaders.isNotEmpty())
    private fun client():RemoteMediaClient?=session?.takeIf {it.isConnected}?.remoteMediaClient
    private fun mime(req:PlayerRequest)=CastAudioPolicyRP310.mime(req.stream,req.liveMime)
    suspend fun startPlayback(original:PlayerRequest) {
        var req=original
        var warning=""
        val device=ready ?: return
        if(!allowed() || blocked==req.playbackId || loadedId==req.playbackId || inFlight!=null) return
        val at=if(req.live) 0L else if(localOfferId==req.playbackId) runCatching {localPosition?.invoke()}.getOrNull() ?: req.resumeMs else req.resumeMs
        if((native==null && !direct(req)) || (native!=null && req.live)) {
            blocked=req.playbackId
            message(tr("Esta fuente requiere encabezados privados o un archivo local. Reproduciendo aquí.","This source needs private headers or a local file. Playing here."))
            return
        }
        inFlight=req.playbackId
        try {
            watchJob?.cancel();watchJob=null
            val currentClient=client()
            val dlna=receiver
            withTimeout(30000L) {
                val localNative=native
                if(localNative==null && !req.live && CastAudioPolicyRP310.risky(req.stream)) {
                    val alternative=try {
                        state.castAudioAlternativeRP310(req) {
                            ready?.id==device.id && allowed() && state.playerRequest?.playbackId==req.playbackId
                        }
                    } catch(e:CancellationException) {throw e} catch(_:Exception) {null}
                    if(alternative!=null) req=req.copy(stream=alternative)
                    else warning=tr("El formato de audio puede no ser compatible con este receptor.","The receiver may not support this audio format.")
                }
                if(localNative!=null) {
                    localNative.play(req)
                    while(!matchesNative(req,localNative.status())) delay(700)
                    if(at>0) {
                        while(localNative.status().optBoolean("loading")) delay(700)
                        localNative.command("seek_to",at.toString())
                    }
                } else if(currentClient!=null) {
                    find(req)
                    // Usually ready already; a slow search never holds the video back.
                    withTimeoutOrNull(2500L) {while(subtitles.isEmpty() && findJob?.isActive==true) delay(100)}
                    loadGoogle(currentClient,req,at)
                } else if(dlna!=null) {
                    dlna.play(req.stream.url,at,0)
                    while(dlna.status303().state !in setOf("PLAYING","TRANSITIONING","PAUSED_PLAYBACK")) delay(700)
                } else error("Receiver unavailable")
            }
            currentCoroutineContext().ensureActive()
            if(state.playerRequest?.playbackId!=req.playbackId || ready?.id!=device.id || !allowed()) return
            active=req;loadedId=req.playbackId;localOfferId=null;localPosition=null;blocked=null
            val detail=state.details?.takeIf {it.summary.cloudId==req.item.cloudId}
            media.value=CastMediaRP291(req.item.title,req.item.poster,req.item.year,detail?.runtimeMinutes ?: 0,detail?.genres?.firstOrNull().orEmpty(),
                req.season,req.episode,state.episodes.firstOrNull {it.season==req.season && it.episode==req.episode}?.takeUnless {state.hideEpisodeSpoilersRP20(req.item,it)}?.title.orEmpty(),
                CastOffersRP312.badges(req.stream),positionMs=at.coerceAtLeast(0),seekable=!req.live,buffering=true,
                choices=!req.live && currentClient!=null && native==null,audioLabel=CastOffersRP312.audioLabel(req.stream),
                audioNote=if(req.live || native!=null || currentClient==null) "" else tr("Este receptor no permite cambiar entre las pistas dentro del archivo. Para verlas todas, abre BruniO TV en el televisor y transmite a BruniO TV.","This receiver cannot switch between the tracks inside the file. To choose any of them, open BruniO TV on the TV and cast to BruniO TV."),
                hasNext=req.item.type=="series" && state.episodes.any {it.season>req.season || it.season==req.season && it.episode>req.episode})
            state.abortPlaybackLoading()
            state.miniPlayer=false
            state.screen=req.returnScreen ?: if(req.live) Screen.LIVE_TV else Screen.DETAILS
            notice=warning
            publish(CastLinkRP291.CONNECTED,device,warning)
            offer()
            watch(req)
            if(currentClient!=null && native==null) CastOffersRP312.automatic(subtitles,state.subtitleLanguage).takeIf {it>=0 && subtitles[it].url in loadedTexts}?.let {pickText(CastOffersRP312.TEXT+it)}
        } catch(e:CancellationException) {
            throw e
        } catch(_:Exception) {
            blocked=req.playbackId;findJob?.cancel()
            message(tr("La TV no aceptó esta fuente. Reproduciendo en este dispositivo.","The TV did not accept this source. Playing on this device."))
            val current=client()
            if(current?.mediaInfo?.contentId==req.stream.url) runCatching {current.stop()}
            if(receiver!=null) runCatching {receiver?.stop303()}
            native?.let {n->runCatching {if(matchesNative(req,n.status())) n.command("home")}}
            if(state.playerRequest?.playbackId==req.playbackId) {
                localOfferId=null;localPosition=null
            }
        } finally {
            inFlight=null
            native?.takeIf {ready!=null && watchJob?.isActive!=true}?.let {watchNativeRP322(it)}
        }
    }
    private fun offer() {
        val now=media.value ?: return
        if(now.choices) media.value=now.copy(links=links.map {it.second},searching=findJob?.isActive==true)
    }
    /** Subtitles and other links are looked up side by side; either may arrive after the video started. */
    private fun find(req:PlayerRequest) {
        findJob?.cancel();subtitles=CastOffersRP312.texts(req.stream.subtitles);links=emptyList();loadedTexts=emptyList()
        if(req.live) return
        findJob=scope.launch {
            supervisorScope {
                launch {
                    val found=try {state.playbackSubtitles(req)} catch(e:CancellationException) {throw e} catch(_:Exception) {emptyList()}
                    CastOffersRP312.texts(found).takeIf {it.isNotEmpty()}?.let {subtitles=it}
                }
                launch {
                    val rows=try {state.castLinksRP312(req)} catch(e:CancellationException) {throw e} catch(_:Exception) {emptyList()}
                    rowsFound=rows;links=CastOffersRP312.links(rows,active?.takeIf {it.playbackId==req.playbackId}?.stream ?: req.stream);offer()
                }
            }
        }.also {job->job.invokeOnCompletion {scope.launch {if(findJob===job) offer()}}}
    }
    private fun trackId(url:String)=loadedTexts.indexOf(url).takeIf {it>=0}?.let {TEXT_TRACKS+it}
    private suspend fun loadGoogle(remote:RemoteMediaClient,req:PlayerRequest,at:Long,text:String?=null,play:Boolean=true) {
        val metadata=MediaMetadata(if(req.season>0) MediaMetadata.MEDIA_TYPE_TV_SHOW else MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE,req.item.title)
        }
        val server=if(req.live || subtitles.isEmpty()) null else texts ?: withContext(Dispatchers.IO) {CastTextServerRP312.open(context)}?.also {texts=it}
        val offered=if(server==null) emptyList() else subtitles
        loadedTexts=offered.map {it.url}
        val tracks=offered.mapIndexed {i,t->MediaTrack.Builder(TEXT_TRACKS+i,MediaTrack.TYPE_TEXT).setContentId(server!!.link(t.url)).setContentType("text/vtt")
            .setName(t.label.ifBlank {t.lang}).setLanguage(t.lang.ifBlank {"und"}).setSubtype(MediaTrack.SUBTYPE_SUBTITLES).build()}
        val style=TextTrackStyle().apply {
            foregroundColor=state.subtitleColor or 0xFF000000.toInt();backgroundColor=android.graphics.Color.TRANSPARENT
            edgeType=TextTrackStyle.EDGE_TYPE_OUTLINE;edgeColor=android.graphics.Color.BLACK;fontScale=state.subtitleScale
        }
        val info=MediaInfo.Builder(req.stream.url).setContentType(mime(req)).setMetadata(metadata)
            .setStreamType(if(req.live) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED)
            .setMediaTracks(tracks).setTextTrackStyle(style).build()
        val data=MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(play).setCurrentTime(at.coerceAtLeast(0))
        text?.let(::trackId)?.let {data.setActiveTrackIds(longArrayOf(it))}
        val result=CompletableDeferred<Boolean>()
        remote.load(data.build()).setResultCallback {result.complete(it.status.isSuccess)}
        check(result.await())
        while(remote.mediaInfo?.contentId!=req.stream.url ||
            remote.playerState !in setOf(MediaStatus.PLAYER_STATE_PLAYING,MediaStatus.PLAYER_STATE_BUFFERING,MediaStatus.PLAYER_STATE_PAUSED)) delay(200)
    }
    private fun shownText():String? = client()?.mediaStatus?.activeTrackIds?.toList()?.firstNotNullOfOrNull {loadedTexts.getOrNull((it-TEXT_TRACKS).toInt())}
    /** Fetches the text on the phone first, so a broken subtitle is reported instead of silently showing nothing. */
    private fun pickText(id:String) {
        val req=active ?: return;val remote=client() ?: return
        val choice=subtitles.getOrNull(id.removePrefix(CastOffersRP312.TEXT).toIntOrNull() ?: -1) ?: return
        if(changing) return
        trackJob?.cancel()
        trackJob=scope.launch {
            try {
                message(tr("Cargando subtítulos…","Loading subtitles…"))
                val server=texts ?: withContext(Dispatchers.IO) {CastTextServerRP312.open(context)}?.also {texts=it}
                    ?: run {message(tr("Conecta el celular a la misma red Wi-Fi que la TV para usar subtítulos.","Connect this device to the same Wi-Fi as the TV to use subtitles."));return@launch}
                if(!server.ready(choice.url)) {
                    val vtt=com.miflix.native2.player.fetchSubtitleTextRP206(choice.url)?.let {withContext(Dispatchers.Default) {CastTextRP312.webVtt(it)}}
                    if(vtt==null) {message(tr("No se pudo abrir este subtítulo. Prueba otro.","This subtitle could not be opened. Try another."));return@launch}
                    server.put(choice.url,vtt)
                }
                if(active?.playbackId!=req.playbackId) return@launch
                val track=trackId(choice.url)
                if(track!=null) {
                    val done=CompletableDeferred<Boolean>()
                    remote.setActiveMediaTracks((keptTracks(remote,MediaTrack.TYPE_TEXT)+track).toLongArray()).setResultCallback {done.complete(it.status.isSuccess)}
                    check(withTimeoutOrNull(8000L) {done.await()}==true)
                } else {
                    // Found after the video started: the receiver only learns new tracks by loading again, at the same minute.
                    changing=true
                    withTimeout(30000L) {loadGoogle(remote,req,remote.approximateStreamPosition,choice.url,media.value?.paused!=true)}
                }
                message(notice)
            } catch(e:TimeoutCancellationException) {message(tr("La TV no respondió. Inténtalo de nuevo.","The TV did not respond. Try again."))}
            catch(e:CancellationException) {throw e}
            catch(_:Exception) {message(tr("La TV no aceptó este subtítulo. Prueba otro.","The TV did not accept this subtitle. Try another."))}
            finally {changing=false}
        }
    }
    private fun keptTracks(remote:RemoteMediaClient,type:Int):List<Long> {
        val on=remote.mediaStatus?.activeTrackIds?.toSet().orEmpty()
        return remote.mediaInfo?.mediaTracks.orEmpty().filter {it.type!=type && it.id in on}.map {it.id}
    }
    /** Another link of the same title, usually in another language. The previous one comes back if the TV refuses it. */
    private fun pickLink(id:String) {
        val req=active ?: return;val remote=client() ?: return
        val choice=links.firstOrNull {it.second.id==id}?.first ?: return
        if(changing) return
        trackJob?.cancel();changing=true
        trackJob=scope.launch {
            val at=media.value?.positionMs ?: req.resumeMs;val text=shownText();val play=media.value?.paused!=true
            var tried=false
            try {
                message(tr("Cambiando el audio…","Changing the audio…"))
                val next=withTimeout(45000L) {
                    val stream=checkNotNull(state.castLinkRP312(choice) {allowed() && active?.playbackId==req.playbackId})
                    req.copy(stream=stream,resumeMs=at).also {tried=true;loadGoogle(remote,it,at,text,play)}
                }
                active=next
                if(state.playerRequest?.playbackId==req.playbackId) state.playerRequest=next
                media.value=media.value?.copy(quality=CastOffersRP312.badges(next.stream),audioLabel=CastOffersRP312.audioLabel(next.stream),audio=emptyList())
                links=CastOffersRP312.links(rowsFound,next.stream);offer()
                notice="";message("");changing=false;watch(next)
            } catch(e:Exception) {
                if(e is CancellationException && e !is TimeoutCancellationException) throw e
                if(tried) try {withTimeout(30000L) {loadGoogle(remote,req,at,text,play)}} catch(x:TimeoutCancellationException) {} catch(x:CancellationException) {throw x} catch(_:Exception) {}
                message(tr("La TV no aceptó ese enlace. Sigue el anterior.","The TV did not accept that link. Back to the previous one."))
            } finally {changing=false}
        }
    }
    /** Follow the TV's actual player, even when the TV remote started or changed the title. */
    private fun watchNativeRP322(paired:BrunioSessionRP303) {
        watchJob?.cancel()
        watchJob=scope.launch {
            var failed=0
            while(isActive && allowed() && native===paired && ready!=null) {
                if(!state.appForeground) {delay(2500);continue}
                if(inFlight!=null) {delay(250);continue}
                try {
                    val status=paired.status()
                    if(native!==paired || inFlight!=null) continue
                    failed=0
                    val local=active?.takeIf {matchesNative(it,status)}
                    if(local==null) active=null
                    media.value=nativeCastMediaRP322(status,local!=null)
                    // TV owns its watch progress; do not write a phone profile or a stale episode.
                    if(media.value!=null && ui.value.message.isNotBlank()) message("")
                } catch(e:CancellationException) {throw e}
                catch(_:Exception) {
                    if(++failed>=3) {
                        val lost=ready;ready=null;native=null;active=null;loadedId=null;media.value=null
                        publish(CastLinkRP291.DISCONNECTED,lost,tr("Se perdió la conexión. Vuelve a conectar la TV.","Connection lost. Connect to the TV again."));break
                    }
                }
                delay(if(media.value==null) 2000L else 1000L)
            }
        }
    }
    private fun watch(req:PlayerRequest) {
        native?.let {watchNativeRP322(it);return}
        watchJob?.cancel()
        watchJob=scope.launch {
            var failed=0;var lastSave=0L
            while(isActive && allowed() && active?.playbackId==req.playbackId) {
                if(changing) {delay(500);continue}
                val before=media.value ?: break
                try {
                    val remote=client()
                    val dlna=receiver
                    val fresh=if(remote!=null) {
                        val status=remote.mediaStatus
                        val ids=status?.activeTrackIds?.toSet().orEmpty()
                        val tracks=remote.mediaInfo?.mediaTracks.orEmpty()
                        fun list(type:Int)=tracks.filter {it.type==type && it.id !in TEXT_TRACKS until TEXT_TRACKS+100}.map {t->
                            val language=t.language?.takeIf {it.isNotBlank() && it!="und"}?.let(CastOffersRP312::language).orEmpty()
                            CastTrackRP291(t.id.toString(),t.name?.takeIf {it.isNotBlank()} ?: language.ifBlank {tr("Pista ","Track ")+t.id},if(t.name.isNullOrBlank()) "" else language,t.id in ids)}
                        val shown=shownText()
                        val found=if(req.live) emptyList() else subtitles.mapIndexed {i,s->CastTrackRP291(CastOffersRP312.TEXT+i,CastOffersRP312.language(s.lang.ifBlank {s.label}),s.label.takeUnless {it.equals(s.lang,true)}.orEmpty(),s.url==shown)}
                        val player=remote.playerState
                        check(remote.mediaInfo?.contentId==req.stream.url)
                        before.copy(positionMs=remote.approximateStreamPosition.coerceAtLeast(0),durationMs=remote.streamDuration.coerceAtLeast(0),
                            paused=player==MediaStatus.PLAYER_STATE_PAUSED || player==MediaStatus.PLAYER_STATE_IDLE,
                            buffering=player==MediaStatus.PLAYER_STATE_BUFFERING,seekable=!req.live && remote.streamDuration>0,
                            runtimeMinutes=if(before.runtimeMinutes==0 && !req.live && remote.streamDuration>0) (remote.streamDuration/60000L).toInt() else before.runtimeMinutes,
                            volume=session?.let {s->runCatching {s.volume.toFloat().coerceIn(0f,1f)}.getOrNull()},
                            audio=list(MediaTrack.TYPE_AUDIO),subtitles=list(MediaTrack.TYPE_TEXT)+found)
                    } else if(dlna!=null) {
                        val now=dlna.status303()
                        if(!now.uri.isNullOrBlank() && now.uri!=req.stream.url) error("Receiver changed media")
                        before.copy(positionMs=now.position ?: before.positionMs,durationMs=now.duration ?: before.durationMs,
                            buffering=now.state=="TRANSITIONING",paused=now.state in setOf("PAUSED_PLAYBACK","STOPPED"),seekable=!req.live && (now.duration ?: 0)>0)
                    } else error("Disconnected")
                    // A change of audio that began meanwhile owns the screen until it ends.
                    if(changing) continue
                    failed=0;media.value=fresh.copy(links=media.value?.links.orEmpty(),searching=media.value?.searching==true)
                    val now=android.os.SystemClock.elapsedRealtime()
                    if(now-lastSave>=15000L && fresh.durationMs>0) {state.updateProgress(req,fresh.positionMs,fresh.durationMs);lastSave=now}
                } catch(e:CancellationException) {throw e} catch(_:Exception) {
                    if(++failed>=3) {val lost=ready;ready=null;publish(CastLinkRP291.DISCONNECTED,lost,tr("Se perdió la conexión.","Connection lost."));break}
                }
                delay(if(receiver!=null) 2500 else 1000)
            }
        }
    }
    private fun saveProgress() {if(native!=null) return;val req=active ?: return;val value=media.value ?: return;if(value.durationMs>0) state.updateProgress(req,value.positionMs,value.durationMs)}
    private suspend fun stopCurrent(stopNativePlayback:Boolean=false) {
        watchJob?.cancel();watchJob=null;saveProgress()
        findJob?.cancel();trackJob?.cancel();changing=false;subtitles=emptyList();links=emptyList();loadedTexts=emptyList()
        texts?.close();texts=null
        val oldSession=session;val oldReceiver=receiver;val oldNative=native;val oldReq=active
        ready=null;loadedId=null;session=null;receiver=null;native=null;active=null;media.value=null
        if(stopNativePlayback && oldNative!=null && oldReq!=null) try {withTimeoutOrNull(5000L) {if(matchesNative(oldReq,oldNative.status())) oldNative.command("home")}} catch(e:CancellationException) {throw e} catch(_:Exception) {}
        if(oldNative!=null) try {withTimeoutOrNull(1500L) {oldNative.releaseRP327()}} catch(e:CancellationException) {throw e} catch(_:Exception) {}
        if(oldSession!=null) runCatching {
            oldSession.remoteMediaClient?.stop()
            cast?.sessionManager?.endCurrentSession(true)
        }
        if(oldReceiver!=null) try {withTimeoutOrNull(5000L) {oldReceiver.stop303()}} catch(e:CancellationException) {throw e} catch(_:Exception) {}
    }
    override fun disconnect() {
        connectJob?.cancel();connectJob=null
        scope.launch {
            blocked=state.playerRequest?.playbackId
            stopCurrent();localOfferId=null;localPosition=null
            publish(CastLinkRP291.IDLE,null,"")
        }
    }
    private fun action(block:suspend (RemoteMediaClient?,Receiver267?)->Unit) {
        if(!allowed() || ready==null || media.value==null || (native==null && active==null)) return
        scope.launch {try {block(client(),receiver)} catch(e:CancellationException) {throw e}
            catch(_:Exception) {message(tr("El receptor no admitió esta acción.","The receiver did not support this action."))}}
    }
    override fun playPause()=action {remote,dlna->
        val paused=media.value?.paused==true
        if(native!=null) native?.command(if(paused) "cast_play" else "cast_pause")
        else if(remote!=null) {if(paused) remote.play() else remote.pause()}
        else if(dlna!=null) {if(paused) dlna.resume303() else dlna.pause303()}
    }
    override fun seek(positionMs:Long)=action {remote,dlna->
        val at=positionMs.coerceIn(0,media.value?.durationMs?.coerceAtLeast(0) ?: 0)
        if(native!=null) native?.command("seek_to",at.toString()) else if(remote!=null) remote.seek(MediaSeekOptions.Builder().setPosition(at).build()) else dlna?.seek303(at)
    }
    override fun volume(value:Float) {
        if(native!=null) action {_,_->native?.command("cast_volume",(value.coerceIn(0f,1f)*100).toInt().toString())}
        else if(allowed()) runCatching {session?.volume=value.toDouble().coerceIn(0.0,1.0)}
    }
    private fun selectTrack(type:Int,id:String?)=action {remote,_->
        if(native!=null) native?.command(if(type==MediaTrack.TYPE_AUDIO) "cast_audio" else "cast_subtitle",id ?: "off")
        else if(remote!=null) {
            val all=remote.mediaInfo?.mediaTracks.orEmpty()
            val selected=remote.mediaStatus?.activeTrackIds?.toSet().orEmpty()
            val other=all.filter {it.type!=type && it.id in selected}.map {it.id}
            val chosen=all.firstOrNull {it.type==type && it.id.toString()==id}?.id
            remote.setActiveMediaTracks((other+listOfNotNull(chosen)).toLongArray())
        }
    }
    override fun audio(id:String) {if(id.startsWith(CastOffersRP312.LINK)) pickLink(id) else selectTrack(MediaTrack.TYPE_AUDIO,id)}
    override fun subtitles(id:String?) {if(id?.startsWith(CastOffersRP312.TEXT)==true && native==null) pickText(id) else {if(!changing && trackJob?.isActive==true) {trackJob?.cancel();message(notice)};selectTrack(MediaTrack.TYPE_TEXT,id)}}
    override fun next() {
        if(native!=null) {if(media.value?.hasNext==true) action {_,_->native?.command("cast_next")};return}
        val req=active ?: return
        if(!allowed() || ready==null) return
        scope.launch {state.nextEpisode(req)?.let {state.playNext(req,it)}}
    }
    override fun transfer() {
        val req=active ?: return;val at=media.value?.positionMs ?: req.resumeMs
        scope.launch {
            stopCurrent(stopNativePlayback=true);blocked=null;localOfferId=null;localPosition=null
            state.playerRequest=req.copy(resumeMs=at,playbackId=UUID.randomUUID().toString())
            state.selected=req.item;state.miniPlayer=false;state.screen=Screen.PLAYER
            publish(CastLinkRP291.IDLE,null,"")
        }
    }
    fun close() {
        closed=true;stopScan();connectJob?.cancel();watchJob?.cancel();findJob?.cancel();trackJob?.cancel();texts?.close();texts=null
        runCatching {if(session!=null) cast?.sessionManager?.endCurrentSession(true)}
        val old=receiver
        if(old!=null) scope.launch {runCatching {old.stop303()}}
        ready=null;loadedId=null;localPosition=null;active=null;media.value=null
    }
}

/** Map only authenticated receiver metadata; never expose the video's private URL. */
internal fun nativeCastMediaRP322(status:org.json.JSONObject,canTransfer:Boolean):CastMediaRP291? {
    if(!status.optBoolean("active") || status.optString("title").isBlank()) return null
    fun string(key:String)=status.optString(key,"").takeUnless {it=="null"}.orEmpty()
    fun tracks(key:String):List<CastTrackRP291> {
        val rows=status.optJSONArray(key) ?: return emptyList()
        return (0 until minOf(rows.length(),64)).mapNotNull {i->rows.optJSONObject(i)?.let {t->
            val id=t.optString("id")
            if(!id.matches(Regex("[0-9]{1,3}:[0-9]{1,3}"))) null else CastTrackRP291(id,t.optString("label"),t.optString("detail"),t.optBoolean("selected"))
        }}
    }
    val duration=status.optLong("duration").coerceAtLeast(0)
    val quality=status.optInt("quality").takeIf {it in listOf(360,480,576,720,1080,1440,2160,4320)}
    val position=status.optLong("position").coerceAtLeast(0)
    val volume=status.optDouble("volume",Double.NaN).takeIf {it.isFinite() && it in 0.0..1.0}?.toFloat()
    return CastMediaRP291(title=string("title"),poster=string("poster").takeIf {it.isNotBlank()},year=string("year"),
        runtimeMinutes=(duration/60000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        season=status.optInt("season").coerceAtLeast(0),episode=status.optInt("episode").coerceAtLeast(0),episodeTitle=string("episodeTitle"),
        quality=quality?.let {listOf(if(it==2160) "4K" else "${it}p")}.orEmpty(),
        positionMs=if(duration>0) position.coerceAtMost(duration) else position,durationMs=duration,seekable=status.optBoolean("seekable") && duration>0,
        paused=!status.optBoolean("playing"),buffering=status.optBoolean("loading"),volume=volume,
        audio=tracks("audio"),subtitles=tracks("subtitles"),hasNext=status.optBoolean("hasNext"),canTransfer=canTransfer)
}

internal fun castDirectRP303(url:String,hasHeaders:Boolean):Boolean = !hasHeaders && runCatching {val u=java.net.URI(url);u.scheme in setOf("http","https") && !u.host.isNullOrBlank() && u.userInfo==null && url.none {it<' '}}.getOrDefault(false)
