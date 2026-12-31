package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice

/** Bound retained results after eligibility/ranking, keeping different kinds of fallback. */
internal object SourceLimitRP326 {
    const val MAX_RESULTS=24
    fun retain(ranked:List<StreamChoice>,deviceRanked:List<StreamChoice>):List<StreamChoice> {
        if(ranked.size<=MAX_RESULTS) return ranked
        val chosen=linkedSetOf<StreamChoice>()
        fun add(rows:Iterable<StreamChoice>) {
            for(row in rows) {
                if(chosen.size>=MAX_RESULTS) break
                chosen.add(row)
            }
        }
        val compatible=deviceRanked.ifEmpty {ranked}
        add(compatible.take(8))
        add(ranked.take(4))
        // Keep a ready fallback for each active provider, including the native fallback.
        add(compatible.distinctBy {SourcePickerGroupingRP259.rowKey(it)})
        // Keep lower-resolution alternatives even if most of the catalog is UHD.
        val tiers=compatible.groupBy {
            when(StreamOrdering.quality(it)) {
                0->0
                in 1..719->480
                720->720
                in 721..2159->1080
                else->2160
            }
        }
        for(rows in tiers.values) add(rows.take(2))
        // A bounded mobile download still needs a known-size eligible option.
        add(compatible.filter {StreamOrdering.bytes(it) in 1L..8_000_000_000L}.take(2))
        add(compatible)
        add(ranked)
        return ranked.filter {it in chosen}.take(MAX_RESULTS)
    }
}
