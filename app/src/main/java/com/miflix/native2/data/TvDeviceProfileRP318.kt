package com.miflix.native2.data

import android.content.Context
import android.os.Build
import android.view.Display
import java.util.Locale

/** Named panel profiles are a ceiling, not a promise about the attached HDMI receiver or decoder. */
internal enum class TvDeviceProfileRP318(val label:String,val height:Int,val hdrTypes:Set<Int>?) {
    AUTO("Auto",0,null),
    TCL_Q77K("TCL Q77K / 65Q77K",2160,setOf(1,2,3,4)),
    SAMSUNG_7000("Samsung CU7000 / TU7000",2160,setOf(2,3,4)),
    TCL_S446("TCL S446 / 55S446",2160,setOf(2,3));

    companion object {
        private const val STORE="brunio_tv_panel_rp318"
        fun read(context:Context):TvDeviceProfileRP318=runCatching {
            valueOf(context.getSharedPreferences(STORE,Context.MODE_PRIVATE).getString("panel","AUTO") ?: "AUTO")
        }.getOrDefault(AUTO)
        fun save(context:Context,profile:TvDeviceProfileRP318) {
            context.getSharedPreferences(STORE,Context.MODE_PRIVATE).edit().putString("panel",profile.name).apply()
        }
        fun detect(vararg names:String?):TvDeviceProfileRP318 {
            val id=names.filterNotNull().joinToString(" ").uppercase(Locale.ROOT)
            return when {
                Regex("(?<![A-Z0-9])(?:[0-9]{2})?Q77K(?![A-Z0-9])").containsMatchIn(id)->TCL_Q77K
                Regex("(?<![A-Z0-9])(?:[0-9]{2})?S446(?![A-Z0-9])").containsMatchIn(id)->TCL_S446
                // Samsung retail identifiers can have UN/UE/UA prefixes and regional suffixes.
                Regex("(?<![A-Z0-9])(?:(?:UN|UE|UA|GU|GQ)?[0-9]{2})?(?:CU|TU)7000[A-Z0-9]*(?![A-Z0-9])").containsMatchIn(id)->SAMSUNG_7000
                else->AUTO
            }
        }
        fun nativePanel()=detect(Build.MODEL,Build.DEVICE,Build.PRODUCT)
        fun effective(context:Context,display:Display?):TvDeviceProfileRP318 {
            val selected=read(context)
            return if(selected!=AUTO) selected else nativePanel().takeUnless {it==AUTO} ?: detect(display?.name)
        }
        /** A known built-in panel may render its UI at 1080p. Never invent HDMI modes for external players. */
        fun targetHeight(active:Int,advertised:Int,panel:TvDeviceProfileRP318,native:TvDeviceProfileRP318,highest:Boolean):Int {
            val measured=maxOf(active,if(highest) advertised else active)
            val target=if(highest && native!=AUTO && native==panel) maxOf(measured,native.height) else measured
            return if(panel==AUTO || !highest) target else minOf(target,panel.height)
        }
        fun effectiveHdr(reported:Set<Int>?,panel:TvDeviceProfileRP318):Set<Int>? {
            val limit=panel.hdrTypes ?: return reported
            return reported?.intersect(limit) ?: limit
        }
    }
}
