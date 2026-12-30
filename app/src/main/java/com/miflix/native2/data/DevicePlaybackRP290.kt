package com.miflix.native2.data

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.view.Display
import com.miflix.native2.model.StreamChoice
import com.miflix.native2.player.hasHeadphoneOutput

/** Metadata-based compatibility. Unknown metadata is retained; ALL offers a manual escape hatch. */
internal data class DevicePlaybackRP290(val height:Int,val decoderHeights:Map<String,Int>,val headphones:Boolean,val hdrTypes:Set<Int>?=null,val compatibility:VideoCompatibilityRP302=VideoCompatibilityRP302.AUTO,val preferHighestQuality:Boolean=false,val modelLabel:String="") {
    fun accepts(row:StreamChoice):Boolean = compatibility==VideoCompatibilityRP302.ALL || !VideoFormatRP302.incompatibleDolby(VideoFormatRP302.label(row),hdrTypes,decoderHeights["video/dolby-vision"],decoderHeights["video/hevc"])
    fun compatible(rows:List<StreamChoice>):List<StreamChoice> = rows.filter(::accepts)
    fun penalty(row:StreamChoice):Int {
        val label="${row.name} ${row.title} ${row.filename}"
        val codec=when {
            VideoFormatRP302.hasDolby(label) && !VideoFormatRP302.hasCompatibleBase(label,hdrTypes)->"video/dolby-vision"
            HEVC.containsMatchIn(label)->"video/hevc"
            AVC.containsMatchIn(label)->"video/avc"
            AV1.containsMatchIn(label)->"video/av01"
            VP9.containsMatchIn(label)->"video/x-vnd.on2.vp9"
            else->null
        }
        val q=StreamOrdering.quality(row)
        val codecHeight=codec?.let {decoderHeights[it]} ?: Int.MAX_VALUE
        return (if(codecHeight==0 || q>codecHeight) 8 else 0) +
            (if(q>height) 2 else 0) + (if(headphones && !preferHighestQuality && SURROUND.containsMatchIn(label)) 1 else 0) +
            (if(!accepts(row)) 100 else if(compatibility==VideoCompatibilityRP302.SAFE && VideoFormatRP302.hasHdr(label)) 12 else if(compatibility==VideoCompatibilityRP302.AUTO && hdrTypes?.isEmpty()==true && VideoFormatRP302.hasHdr(label)) 4 else 0)
    }
    fun reachesDisplay(row:StreamChoice):Boolean=accepts(row) && penalty(row)<2 && StreamOrdering.quality(row)>=height
    companion object {
        private val HEVC=Regex("(?<![a-z0-9])(?:hevc|[xh][ ._-]?265)(?![a-z0-9])",RegexOption.IGNORE_CASE)
        private val AVC=Regex("(?<![a-z0-9])(?:avc|[xh][ ._-]?264)(?![a-z0-9])",RegexOption.IGNORE_CASE)
        private val AV1=Regex("(?<![a-z0-9])av1(?![a-z0-9])",RegexOption.IGNORE_CASE)
        private val VP9=Regex("(?<![a-z0-9])vp9(?![a-z0-9])",RegexOption.IGNORE_CASE)
        private val SURROUND=Regex("(?<![a-z0-9])(?:true[ ._-]?hd|dts(?:[ ._-]?hd)?|7[ .]1)(?![a-z0-9])",RegexOption.IGNORE_CASE)
        private val codecs by lazy { decoderHeights(false) }
        private val tvCodecs by lazy { decoderHeights(true) }
        private fun decoderHeights(hardwareOnly:Boolean)=runCatching {
                val list=MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filterNot {it.isEncoder}
                    .filter { !hardwareOnly || android.os.Build.VERSION.SDK_INT<29 || it.isHardwareAccelerated }
                listOf("video/avc","video/hevc","video/av01","video/x-vnd.on2.vp9","video/dolby-vision").associateWith {mime->
                    list.filter {it.supportedTypes.any {type->type.equals(mime,true)}}.maxOfOrNull {info->
                        runCatching {
                            val caps=info.getCapabilitiesForType(mime).videoCapabilities
                            listOf(4320,2160,1440,1080,720,480,360).firstOrNull {h->caps.isSizeSupported(h*16/9,h)} ?: 0
                        }.getOrDefault(if(hardwareOnly) 0 else Int.MAX_VALUE)
                    } ?: 0
                }
            }.getOrDefault(emptyMap())
        fun regularTv(context:Context)=!LiteEdition.enabled && !InstantPlayRP287.mobile(context.packageName)
        fun displayHeight(context:Context,highest:Boolean):Int {
            val display=runCatching {context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)}.getOrNull()
            val active=display?.mode?.let {minOf(it.physicalWidth,it.physicalHeight)} ?: 1080
            // Android TV may render the app UI at 1080p even when the display accepts UHD video.
            val advertised=display?.supportedModes?.maxOfOrNull {minOf(it.physicalWidth,it.physicalHeight)} ?: active
            val panel=if(highest) TvDeviceProfileRP318.effective(context,display) else TvDeviceProfileRP318.AUTO
            val native=if(highest) TvDeviceProfileRP318.nativePanel() else TvDeviceProfileRP318.AUTO
            return TvDeviceProfileRP318.targetHeight(active,advertised,panel,native,highest)
        }
        fun capture(context:Context):DevicePlaybackRP290 {
            val display=runCatching {context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)}.getOrNull()
            val bestTv=regularTv(context)
            val height=displayHeight(context,bestTv)
            val hdr=if(android.os.Build.VERSION.SDK_INT>=24) runCatching {display?.hdrCapabilities?.supportedHdrTypes?.toSet()}.getOrNull() else null
            val lowRam=runCatching {context.getSystemService(ActivityManager::class.java)?.isLowRamDevice==true}.getOrDefault(false)
            val panel=if(bestTv) TvDeviceProfileRP318.effective(context,display) else TvDeviceProfileRP318.AUTO
            val effectiveHdr=TvDeviceProfileRP318.effectiveHdr(hdr,panel)
            val model=if(panel==TvDeviceProfileRP318.AUTO) listOf(android.os.Build.MANUFACTURER,android.os.Build.MODEL).distinct().joinToString(" ") else panel.label
            return DevicePlaybackRP290(if(lowRam && !bestTv) minOf(height,1080) else height,if(bestTv) tvCodecs else codecs,hasHeadphoneOutput(context),effectiveHdr,if(LiteEdition.enabled) VideoCompatibilityRP302.SAFE else VideoCompatibilityRP302.read(context),bestTv,model)
        }
    }
}
