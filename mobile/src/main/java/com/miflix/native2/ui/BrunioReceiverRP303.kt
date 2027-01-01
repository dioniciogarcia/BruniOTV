package com.miflix.native2.ui

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.miflix.native2.data.LocalCastServer
import com.miflix.native2.data.LocalCastDiscoveryRP323
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.DatagramSocket
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Proxy
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

internal data class BrunioTargetRP303(val name:String,val host:String) {
    val id get()="brunio:$host"
    private val root get()="http://$host:8765"
    private suspend fun post(path:String,fields:Map<String,String>,token:String?=null):JSONObject=withContext(Dispatchers.IO) {
        require(path in setOf("/connect","/connect-direct","/disconnect","/status","/send","/remote","/pair-request"))
        val url=URL(root+path)
        val c=url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            c.instanceFollowRedirects=false;c.connectTimeout=2500;c.readTimeout=3500;c.requestMethod="POST";c.doOutput=true
            c.setRequestProperty("Content-Type","application/x-www-form-urlencoded")
            if(path=="/connect-direct") c.setRequestProperty("X-Brunio-Cast","native")
            if(token!=null) c.setRequestProperty("Authorization","Bearer $token")
            val body=fields.entries.joinToString("&") {URLEncoder.encode(it.key,"UTF-8")+"="+URLEncoder.encode(it.value,"UTF-8")}
            c.outputStream.use {it.write(body.toByteArray(Charsets.UTF_8))}
            val response=c.responseCode
            if(path=="/connect-direct" && response==403) throw DirectCastDisabledRP327()
            check(response in 200..299)
            val data=c.inputStream.use {input->
                val bytes=ByteArray(131072);var offset=0
                while(offset<bytes.size) {val count=input.read(bytes,offset,bytes.size-offset);if(count<0) break;offset+=count}
                check(offset<bytes.size);String(bytes,0,offset,Charsets.UTF_8)
            }
            JSONObject(data)
        } finally {c.disconnect()}
    }
    suspend fun connectDirectRP327():BrunioSessionRP303 {
        val token=post("/connect-direct",mapOf("client" to "app")).getString("token")
        require(token.matches(Regex("[0-9a-f]{48}")))
        return BrunioSessionRP303(this,token)
    }
    internal suspend fun releaseRP327(token:String) {post("/disconnect",mapOf("client" to "app"),token)}
    suspend fun requestPairingRP323() {post("/pair-request",mapOf("client" to "app"))}
    suspend fun pair(code:String):BrunioSessionRP303 {
        require(code.matches(Regex("[0-9]{6}")))
        val result=post("/connect",mapOf("code" to code,"client" to "app"))
        val token=result.getString("token");require(token.matches(Regex("[0-9a-f]{48}")))
        return BrunioSessionRP303(this,token)
    }
    internal suspend fun status(token:String)=post("/status",mapOf("request" to UUID.randomUUID().toString()),token)
    internal suspend fun send(token:String,req:PlayerRequest) {
        require(!req.live && req.item.id>0 && req.item.type in setOf("movie","series"))
        val result=post("/send",mapOf("cloud" to req.item.cloudId,"action" to "play","season" to req.season.coerceAtLeast(1).toString(),
            "episode" to req.episode.coerceAtLeast(1).toString(),"request" to UUID.randomUUID().toString()),token)
        check(result.optBoolean("accepted"))
    }
    internal suspend fun command(token:String,action:String,value:String="") {
        val result=post("/remote",mapOf("action" to action,"value" to value,"request" to UUID.randomUUID().toString()),token)
        check(result.optBoolean("accepted"))
    }
}
internal class DirectCastDisabledRP327:Exception()
internal class BrunioSessionRP303(private val target:BrunioTargetRP303,private val token:String) {
    suspend fun status()=target.status(token)
    suspend fun releaseRP327()=target.releaseRP327(token)
    suspend fun play(req:PlayerRequest)=target.send(token,req)
    suspend fun command(action:String,value:String="")=target.command(token,action,value)
}

@Suppress("DEPRECATION")
internal suspend fun discoverBrunioRP303(context:Context,found:(BrunioTargetRP303)->Unit):Unit=coroutineScope {
    val nsd=context.getSystemService(NsdManager::class.java) ?: return@coroutineScope
    val queue=Channel<NsdServiceInfo>(16)
    val listener=object:NsdManager.DiscoveryListener {
        override fun onServiceFound(info:NsdServiceInfo) {queue.trySend(info)}
        override fun onServiceLost(info:NsdServiceInfo) {}
        override fun onDiscoveryStarted(type:String) {}
        override fun onDiscoveryStopped(type:String) {}
        override fun onStartDiscoveryFailed(type:String,code:Int) {queue.close()}
        override fun onStopDiscoveryFailed(type:String,code:Int) {}
    }
    try {
        nsd.discoverServices("_brunio-cast._tcp.",NsdManager.PROTOCOL_DNS_SD,listener)
        for(info in queue) {
            val result=CompletableDeferred<NsdServiceInfo?>()
            runCatching {nsd.resolveService(info,object:NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo:NsdServiceInfo,errorCode:Int) {result.complete(null)}
                override fun onServiceResolved(serviceInfo:NsdServiceInfo) {result.complete(serviceInfo)}
            })}.onFailure {result.complete(null)}
            val resolved=withTimeoutOrNull(3500L) {result.await()} ?: continue
            val ip=resolved.host as? Inet4Address ?: continue
            if(resolved.port==8765 && LocalCastServer.isPrivate(ip.address))
                found(BrunioTargetRP303(resolved.serviceName.take(80),ip.hostAddress ?: continue))
        }
    } finally {runCatching {nsd.stopServiceDiscovery(listener)};queue.close()}
}

/** One bounded local UDP discovery pass alongside mDNS, including Wi-Fi to Ethernet. */
internal suspend fun discoverBrunioBroadcastRP323(context:Context,found:(BrunioTargetRP303)->Unit)=withContext(Dispatchers.IO) {
    val manager=context.getSystemService(ConnectivityManager::class.java) ?: return@withContext
    val network=manager.allNetworks.sortedBy {it!=manager.activeNetwork}.firstOrNull {n->
        val caps=manager.getNetworkCapabilities(n)
        caps!=null && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) &&
            manager.getLinkProperties(n)?.linkAddresses?.any {it.address is Inet4Address && LocalCastServer.isPrivate(it.address.address)}==true
    } ?: return@withContext
    val addresses=manager.getLinkProperties(network)?.linkAddresses.orEmpty().filter {
        it.address is Inet4Address && LocalCastServer.isPrivate(it.address.address) && it.prefixLength in 8..30
    }
    if(addresses.isEmpty()) return@withContext
    val destinations=addresses.map {entry->
        val bytes=entry.address.address.copyOf()
        for(i in bytes.indices) {
            val bits=(entry.prefixLength-i*8).coerceIn(0,8)
            val hostMask=if(bits==0) 255 else (1 shl (8-bits))-1
            bytes[i]=((bytes[i].toInt() and 255) or hostMask).toByte()
        }
        InetAddress.getByAddress(bytes)
    }.distinct()
    val nonce=UUID.randomUUID().toString().replace("-","")
    val query=LocalCastDiscoveryRP323.query(nonce).toByteArray(Charsets.US_ASCII)
    DatagramSocket().use {socket->
        network.bindSocket(socket);socket.broadcast=true;socket.soTimeout=350
        val seen=mutableSetOf<String>()
        repeat(3) {
            currentCoroutineContext().ensureActive()
            destinations.forEach {target->runCatching {socket.send(DatagramPacket(query,query.size,target,8765))}}
            val deadline=android.os.SystemClock.elapsedRealtime()+1300L
            while(isActive && android.os.SystemClock.elapsedRealtime()<deadline) {
                val packet=DatagramPacket(ByteArray(128),128)
                try {socket.receive(packet)} catch(_:SocketTimeoutException) {continue}
                val host=packet.address.hostAddress ?: continue
                if(packet.port!=8765 || addresses.none {LocalCastServer.sameSubnet(it.address.address,packet.address.address,it.prefixLength)}) continue
                if(!LocalCastDiscoveryRP323.matches(String(packet.data,packet.offset,packet.length,Charsets.US_ASCII),nonce) || !seen.add(host)) continue
                withContext(Dispatchers.Main) {found(BrunioTargetRP303("BruniO TV · $host",host))}
            }
        }
    }
}
