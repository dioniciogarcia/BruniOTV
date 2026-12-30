package com.miflix.native2.ui

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The broadcast is only a wake-up: pump independently checks our actual DownloadManager rows. */
class MobileDownloadCompleteRP311 : BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action!=DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val result=goAsync()
        val app=context.applicationContext
        Thread {
            try {runCatching {MobileDownloadsRP134.pump(app)}} finally {result.finish()}
        }.start()
    }
}
