package com.miflix.native2.data

import com.miflix.native2.model.MediaSummary
import java.time.LocalDate

/** Discovery metadata only. Never probe streaming sources just to render Home. */
internal object HomeReleasePolicyRP309 {
    fun released(item:MediaSummary,today:LocalDate):Boolean =
        runCatching { !LocalDate.parse(item.releaseDate).isAfter(today) }.getOrDefault(false)

    fun visible(item:MediaSummary,confirmed:Set<String>,today:LocalDate):Boolean {
        if(item.type!="movie") return item.releaseDate.isBlank() || released(item,today)
        if(!released(item,today)) return false
        if(item.cloudId in confirmed) return true
        // Older catalog recommendations may lack regional release records. Hide recent
        // unconfirmed releases instead of promoting theatrical or announced movies.
        return !LocalDate.parse(item.releaseDate).isAfter(today.minusYears(1))
    }
}
