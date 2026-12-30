package com.miflix.native2.data

import org.json.JSONObject
import java.util.Locale

/**
 * Public metadata discovery only. This service never receives a TorBox credential,
 * account identifier, playback URL or file payload. Native availability and file
 * identity checks are mandatory for every candidate, including this provider.
 */
internal object NativeDiscoveryRP308 {
    private const val HOST="https://comet.feels.legal"
    // Credential-free Comet config: every resolution, no size or per-resolution limit,
    // no language restrictions; metadata mode only. Playback remains TorBox-native.
    private const val CONFIG="eyJkZWJyaWRTZXJ2aWNlIjoidG9ycmVudCIsImRlYnJpZFNlcnZpY2VzIjpbXSwiZW5hYmxlVG9ycmVudCI6dHJ1ZSwiY2FjaGVkT25seSI6ZmFsc2UsImRlZHVwbGljYXRlU3RyZWFtcyI6ZmFsc2UsInJlbW92ZVRyYXNoIjp0cnVlLCJtYXhSZXN1bHRzUGVyUmVzb2x1dGlvbiI6MCwibWF4U2l6ZSI6MCwicmVzdWx0Rm9ybWF0IjpbImFsbCJdLCJyZXNvbHV0aW9ucyI6eyJyMjE2MHAiOnRydWUsInIxNDQwcCI6dHJ1ZSwicjEwODBwIjp0cnVlLCJyNzIwcCI6dHJ1ZSwicjU3NnAiOnRydWUsInI0ODBwIjp0cnVlLCJyMzYwcCI6dHJ1ZSwicjI0MHAiOnRydWUsInVua25vd24iOnRydWV9LCJsYW5ndWFnZXMiOnsicmVxdWlyZWQiOltdLCJleGNsdWRlIjpbXSwicHJlZmVycmVkIjpbXX0sIm9wdGlvbnMiOnsicmVtb3ZlX3Vua25vd25fbGFuZ3VhZ2VzIjpmYWxzZSwiYWxsb3dfZW5nbGlzaF9pbl9sYW5ndWFnZXMiOnRydWUsInJlbW92ZV9yYW5rc191bmRlciI6LTEwMDAwMDAwMDAwfX0="
    fun url(imdb:String,type:String,season:Int,episode:Int):String? {
        if(!imdb.matches(Regex("tt[0-9]{5,12}")) || type !in setOf("movie","series")) return null
        if(type=="series" && (season<1 || episode<1)) return null
        val id=if(type=="series") "$imdb:$season:$episode" else imdb
        return "$HOST/$CONFIG/stream/$type/$id.json"
    }

    fun parse(text:String):List<JSONObject> {
        val streams=JSONObject(text).optJSONArray("streams") ?: error("Discovery · invalid response")
        return (0 until streams.length()).mapNotNull {index->
            val row=streams.optJSONObject(index) ?: return@mapNotNull null
            val hash=row.optString("infoHash").lowercase(Locale.ROOT)
            if(!hash.matches(Regex("[a-f0-9]{40}"))) return@mapNotNull null
            val hints=row.optJSONObject("behaviorHints")
            val firstLine=row.optString("description").lineSequence().firstOrNull().orEmpty()
            val title=hints?.optString("filename").orEmpty().ifBlank {
                firstLine.substringAfter("📄 ","").trim()
            }.trim()
            if(title.isBlank() || title.length>1024) return@mapNotNull null
            // Never propagate provider-supplied URLs, trackers, or arbitrary headers.
            JSONObject().put("hash",hash).put("title",title)
        }
    }
}
