package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice

/** Release type is useful evidence for packs, but is not proof of exact subtitle timing. */
internal object SubtitleReleaseRP307 {
    fun kind(value:String):String? {
        val clean=" ${NativeSourceMatching.normalize(value)} "
        return when {
            Regex(" (?:web dl|webdl) ").containsMatchIn(clean)->"WEB-DL"
            Regex(" (?:web rip|webrip) ").containsMatchIn(clean)->"WEBRip"
            Regex(" (?:blu ray|bluray|bdrip|brrip|bdremux|remux) ").containsMatchIn(clean)->"BluRay"
            Regex(" hdtv ").containsMatchIn(clean)->"HDTV"
            Regex(" (?:dvd|dvdrip|dvd rip) ").containsMatchIn(clean)->"DVD"
            else->null
        }
    }
    fun match(stream:StreamChoice?,release:String,remoteHash:String,hashExact:Boolean,nameExact:Boolean,fileQuery:Boolean):String {
        if(hashExact) return "hash match"
        val videoHash=stream?.videoHash.orEmpty()
        val hashConflict=videoHash.matches(Regex("(?i)[a-f0-9]{16}")) &&
            remoteHash.matches(Regex("(?i)[a-f0-9]{16}")) && !videoHash.equals(remoteHash,true)
        if(hashConflict) return "different file hash"
        val leaf=stream?.filename.orEmpty().substringAfterLast('/').substringAfterLast('\\')
        val leafKind=kind(leaf)
        // The episode may be named only S01E06 while the enclosing pack says HDTV/WEB-DL.
        val videoKind=leafKind ?: kind(stream?.filename.orEmpty()) ?: kind(stream?.title.orEmpty())
        val releaseKind=kind(release)
        if(videoKind!=null && releaseKind!=null && videoKind!=releaseKind) return "different release type"
        if(nameExact && leafKind!=null) return "file match"
        if(videoKind!=null && releaseKind==videoKind) return "same release type"
        if(nameExact) return "episode filename match"
        return if(fileQuery) "file search" else "episode search"
    }
    fun rank(source:String):Int=when {
        source.endsWith("different file hash")->7
        source.endsWith("different release type")->6
        source.endsWith("hash match")->0
        source.endsWith("file match")->1
        source.endsWith("same release type")->2
        source.endsWith("episode filename match")->3
        source.endsWith("file search")->4
        else->5
    }
}
