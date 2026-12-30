package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice

/** What one link says about itself, for the cards. Only shows what the link states; ranking and playback never read it. */
internal data class SourceFactsRP307(
    val quality:String="",
    val size:String="",
    val range:List<String> = emptyList(),
    val codec:List<String> = emptyList(),
    val audio:List<String> = emptyList(),
    val channels:String="",
    val languages:List<String> = emptyList(),
    val origin:String="",
    /** True only for a file TorBox verified or an add-on that marks the link as cached. */
    val ready:Boolean=false,
    val title:String="",
    val names:List<String> = emptyList()
) {
    val bare get()=quality.isBlank() && range.isEmpty() && codec.isEmpty()

    companion object {
        private val ranges=listOf("HDR10+","HDR10","HDR","HLG","SDR")
        private val cachedMark=Regex("(?i)\\[\\s*(?:RD|AD|PM|TB|ED|DL|OC)\\s*[+⚡]\\s*]|⚡\\s*(?:RD|AD|PM|TB|ED|DL|OC)(?![a-z])|(?<![a-z])(?:instant|cached|en caché)(?![a-z])")
        private val notCached=Regex("(?i)uncached|not cached|no cached|⏳|(?<![a-z])download(?![a-z])")

        fun read(stream:StreamChoice):SourceFactsRP307 {
            val parser=MobileNativeSourcePresentation
            val native=parser.native(stream)
            val main=parser.info(stream)
            // Add-ons spread their details over the name and the lines below the file; each part is read on its own.
            val parts=if(native) listOf(main) else listOf(main,parser.info(StreamChoice(stream.name,"","")),
                parser.info(StreamChoice(stream.title.lineSequence().filter {it.isNotBlank()}.drop(1).joinToString(" "),"","")))
            val video=parts.flatMap {it.video}
            val range=listOfNotNull("Dolby Vision".takeIf {it in video},ranges.firstOrNull {it in video})
            val sound=parts.flatMap {it.audio}.distinct()
            val channels=parts.map {part->part.audio.filter {it.first().isDigit()}}.firstOrNull {it.isNotEmpty()}?.maxOrNull().orEmpty()
            val names=sound.filterNot {it.first().isDigit()}
            val spoken=if(native) main.languages else {
                val declared=if(stream.audioLanguages.isEmpty()) emptyList() else parser.info(StreamChoice("","","",audioLanguages=stream.audioLanguages)).languages
                // A sentence is not a release name: "la" or "es" in it says nothing about the audio.
                declared.ifEmpty {if(main.resolution>0 && main.release.count {it=='.'}>3) main.languages else emptyList()}
            }
            val text=stream.name+"\n"+stream.title
            return SourceFactsRP307(
                quality=parts.firstOrNull {it.resolution>0}?.qualityLabel.orEmpty(),
                size=main.sizeLabel,
                range=if(range.size>1 && range[1]=="SDR") range.take(1) else range,
                codec=listOfNotNull(parts.firstNotNullOfOrNull {part->part.video.firstOrNull {it in listOf("AV1","HEVC","H.264","VP9")}},"10-bit".takeIf {it in video}),
                audio=names.filterNot {(it=="Dolby Digital" && "Dolby Digital Plus" in names) || (it=="DTS" && names.any {other->other.startsWith("DTS") && other!="DTS"})}
                    .map {when(it) {"Dolby Atmos"->"Atmos";"Dolby Digital Plus"->"DD+";"Dolby Digital"->"DD";else->it}},
                channels=channels,
                languages=spoken,
                origin=parts.map {it.source}.withIndex().firstOrNull {(i,value)->value.isNotBlank() && (value!="WEB" || (i==0 && (main.resolution>0 || main.video.isNotEmpty())))}?.value.orEmpty(),
                ready=native || (cachedMark.containsMatchIn(text) && !notCached.containsMatchIn(text)),
                title=main.title,
                names=listOf(stream.nativeSource?.fileName.orEmpty(),stream.name.takeIf {!native}.orEmpty(),stream.title,stream.filename).map {it.trim()}.filter {it.isNotBlank()}.distinct()
            )
        }
    }
}