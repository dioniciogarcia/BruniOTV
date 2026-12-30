package com.miflix.native2.data

/** SDH is a caption preference, not evidence of timing or language. */
internal object SubtitleSdhRP317 {
    private val marker = Regex("(?i)(?<![a-z0-9])(?:sdh|cc|hi|hearing[ ._-]*impaired|closed[ ._-]*captions?)(?![a-z0-9])")
    fun matches(label:String?):Boolean = label != null && marker.containsMatchIn(label)
    fun rank(label:String?):Int = if(matches(label)) 0 else 1
}
