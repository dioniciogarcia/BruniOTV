package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice

/** A manifest label may change when metadata arrives after playback rows.
 *  Group by its stable local identity, not by the mutable label. */
internal object SourcePickerGroupingRP259 {
    data class Group(val id:String,val label:String)

    fun installedKey(id:String)="manifest:$id"

    fun rowKey(row:StreamChoice):String =
        row.sourceAddonId.takeIf {it.isNotBlank()}?.let(::installedKey)
            ?: "label:"+SourcePaginationRP12.name(row)

    fun groups(installed:List<InstalledSourceAddonRP2>,rows:List<StreamChoice>):List<Group> =
        (installed.map {Group(installedKey(it.id),it.name)} +
            rows.map {Group(rowKey(it),SourcePaginationRP12.name(it))}).distinctBy {it.id}

    /** Manual presentation only: unknown sizes last; automatic playback ranking is untouched. */
    fun largestFirst(rows:List<StreamChoice>):List<StreamChoice> = rows.sortedByDescending {
        it.nativeSource?.fileSize?.takeIf {size->size>0} ?: StreamOrdering.bytes(it)
    }

    fun filtered(rows:List<StreamChoice>,groupId:String):List<StreamChoice> =
        if(groupId.isBlank()) rows else rows.filter {rowKey(it)==groupId}
}
