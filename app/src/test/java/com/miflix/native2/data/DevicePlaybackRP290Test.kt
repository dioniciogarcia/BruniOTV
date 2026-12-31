package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice
import org.junit.Assert.*
import org.junit.Test

class DevicePlaybackRP290Test {
    private fun row(id:String,text:String)=StreamChoice("test","https://example.test/$id",text)
    @Test fun compatibleSourcesBeforeOversizedOrUnsupported() {
        val device=DevicePlaybackRP290(1080,mapOf("video/avc" to 1080,"video/hevc" to 2160,"video/av01" to 0),false)
        val hd=row("hd","1080p H264")
        val uhd=row("uhd","2160p HEVC")
        val av1=row("av1","1080p AV1")
        assertEquals(listOf(hd,uhd,av1),StreamOrdering.sorted(listOf(uhd,av1,hd),devicePenalty=device::penalty))
        assertEquals(3,StreamOrdering.sorted(listOf(uhd,av1,hd),devicePenalty=device::penalty).size)
    }
    @Test fun languageRemainsFirstAndManualSortingUnchanged() {
        val device=DevicePlaybackRP290(1080,emptyMap(),true)
        val en=row("en","1080p English AAC")
        val es=row("es","2160p Latino TrueHD")
        assertEquals(es,StreamOrdering.best(listOf(en,es),"es",devicePenalty=device::penalty))
        assertEquals(es,StreamOrdering.best(listOf(en,es)))
        assertTrue(device.penalty(es)>device.penalty(en))
    }
    @Test fun tvSelectsHighestSupportedResolutionAcrossProviders() {
        val device=DevicePlaybackRP290(2160,mapOf("video/avc" to 2160,"video/hevc" to 2160,"video/av01" to 0),false,preferHighestQuality=true)
        val hd=row("hd","1080p H264 English").copy(addonName="first")
        val uhd=row("uhd","2160p HEVC English").copy(addonName="second")
        val unsupported=row("av1","2160p AV1 English").copy(addonName="first")
        val rows=listOf(hd,unsupported,uhd)
        val order=listOf("first","second")
        assertEquals(uhd,StreamOrdering.best(rows,"en",providerOrder=order,devicePenalty=device::penalty,preferHighestQuality=true))
        assertEquals(hd,StreamOrdering.best(rows,"en",providerOrder=order,devicePenalty=device::penalty))
        assertEquals(hd,StreamOrdering.best(rows,"en",providerOrder=order,devicePenalty=device.copy(height=1080)::penalty,preferHighestQuality=true))
        assertTrue(device.reachesDisplay(uhd))
        assertFalse(device.reachesDisplay(hd))
        assertFalse(device.reachesDisplay(unsupported))
    }
    @Test fun tvQualityStillHonorsAudioAndCompatibility() {
        val device=DevicePlaybackRP290(2160,mapOf("video/hevc" to 2160,"video/dolby-vision" to 0),false,setOf(2),preferHighestQuality=true)
        val hd=row("hd","1080p HEVC Latino")
        val uhd=row("uhd","2160p HEVC English")
        val unsupported=row("dv","2160p HEVC Dolby Vision P5 Latino")
        assertEquals(listOf(hd,uhd),device.compatible(listOf(hd,uhd,unsupported)))
        assertEquals(hd,StreamOrdering.best(device.compatible(listOf(hd,uhd,unsupported)),"es",devicePenalty=device::penalty,preferHighestQuality=true))
    }
    @Test fun detectKnownPanelModelsAndRespectHdmiModes() {
        val q=TvDeviceProfileRP318.TCL_Q77K
        val samsung=TvDeviceProfileRP318.SAMSUNG_7000
        val lucy=TvDeviceProfileRP318.TCL_S446
        val auto=TvDeviceProfileRP318.AUTO
        assertEquals(q,TvDeviceProfileRP318.detect("TCL","65Q77K"))
        assertEquals(samsung,TvDeviceProfileRP318.detect("UN65CU7000FXZA"))
        assertEquals(samsung,TvDeviceProfileRP318.detect("UN65TU7000DFXZA"))
        assertEquals(lucy,TvDeviceProfileRP318.detect("TCL 55S446"))
        assertEquals(auto,TvDeviceProfileRP318.detect("Google TV Streamer"))
        assertEquals(2160,TvDeviceProfileRP318.targetHeight(1080,2160,samsung,auto,true))
        assertEquals(1080,TvDeviceProfileRP318.targetHeight(1080,1080,samsung,auto,true))
        assertEquals(2160,TvDeviceProfileRP318.targetHeight(1080,1080,lucy,lucy,true))
        assertEquals(setOf(2,3,4),TvDeviceProfileRP318.effectiveHdr(setOf(1,2,3,4),samsung))
        assertEquals(setOf(2,3),TvDeviceProfileRP318.effectiveHdr(setOf(1,2,3,4),lucy))
        assertEquals(setOf(2),TvDeviceProfileRP318.effectiveHdr(setOf(2),q))
        assertEquals(emptySet<Int>(),TvDeviceProfileRP318.effectiveHdr(emptySet(),q))
    }
    @Test fun headphonesDoNotDowngradeACompatible4kTv() {
        val device=DevicePlaybackRP290(2160,mapOf("video/hevc" to 2160),true,preferHighestQuality=true)
        val hd=row("hd","1080p HEVC AAC")
        val uhd=row("uhd","2160p HEVC TrueHD")
        assertEquals(uhd,StreamOrdering.best(listOf(hd,uhd),devicePenalty=device::penalty,preferHighestQuality=true))
    }
    @Test fun dolbyResolutionUsesDolbyDecoderAndUnderscoreQualityTags() {
        val device=DevicePlaybackRP290(2160,mapOf("video/hevc" to 2160,"video/dolby-vision" to 1080),false,setOf(1,2),preferHighestQuality=true)
        val dv=row("dv","Movie_4K_HEVC_DV_P5")
        val hdr=row("hdr","Movie_4K_HEVC_HDR10")
        assertEquals(2160,StreamOrdering.quality(dv))
        assertEquals(hdr,StreamOrdering.best(listOf(dv,hdr),devicePenalty=device::penalty,preferHighestQuality=true))
    }
    @Test fun regularTvTriesUntaggedUhdBeforeConfirmedEnglishHd() {
        val device=DevicePlaybackRP290(2160,mapOf("video/hevc" to 2160,"video/dolby-vision" to 0),false,setOf(2),preferHighestQuality=true)
        val hd=row("hd","1080p HEVC English Italian")
        val uhd=row("uhd","4K HEVC Blu-ray")
        val another=row("known","4K HEVC English")
        val foreign=row("foreign","4K HEVC Italian").copy(audioLanguages=listOf("it"))
        val dv=row("dv","4K HEVC DV P5")
        val candidates=device.compatible(listOf(hd,foreign,dv,uhd))
        assertTrue(StreamOrdering.unknownAudioRP320(uhd))
        assertFalse(StreamOrdering.unknownAudioRP320(foreign))
        assertEquals(uhd,StreamOrdering.best(candidates,"en",devicePenalty=device::penalty,preferHighestQuality=true))
        assertEquals(another,StreamOrdering.best(candidates+another,"en",devicePenalty=device::penalty,preferHighestQuality=true))
        assertEquals(hd,StreamOrdering.best(candidates,"en",devicePenalty=device::penalty,preferHighestQuality=false))
        assertEquals(hd,StreamOrdering.best(candidates,"en",devicePenalty=device.copy(height=1080)::penalty,preferHighestQuality=true))
    }
    @Test fun tvResolutionWinsOverEstimatedBandwidth() {
        val device=DevicePlaybackRP290(2160,mapOf("video/hevc" to 2160),false,preferHighestQuality=true)
        val hd=row("hd","1080p HEVC English 1 GB")
        val uhd=row("uhd","4K HEVC English 40 GB")
        val rows=listOf(hd,uhd)
        assertEquals(uhd,StreamOrdering.best(rows,"en",bandwidthBps=8_000_000,durationSeconds=7200,devicePenalty=device::penalty,preferHighestQuality=true))
        assertEquals(hd,StreamOrdering.best(rows,"en",bandwidthBps=8_000_000,durationSeconds=7200,devicePenalty=device::penalty,preferHighestQuality=false))
    }
    @Test fun startupIsNotCountedAsRebuffering() {
        val trace=InstantPlayTraceRP287(100)
        trace.bufferState(200,true)
        trace.firstFrame(500)
        trace.bufferState(600,false)
        trace.bufferState(1000,true)
        trace.bufferState(1200,true)
        trace.bufferState(1500,false)
        trace.recordError()
        assertEquals(InstantPlayTraceRP287.Health(1,500,1),trace.health(2000))
    }
}
