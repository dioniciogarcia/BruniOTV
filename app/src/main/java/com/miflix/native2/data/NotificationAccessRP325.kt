package com.miflix.native2.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

internal object NotificationAccessRP325 {
    const val RELEASES="brunio_my_list_releases_rp164"
    const val EVENTS="brunio_events_rp120"
    fun mobile(c:Context)=c.packageName in setOf("com.brunio.mobile","com.brunio.mobile.fork")
    fun permission(c:Context)=Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(c,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
    fun createChannels(c:Context) {
        if(Build.VERSION.SDK_INT>=26) {
            val manager=c.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(RELEASES,"BruniO · My List releases",NotificationManager.IMPORTANCE_DEFAULT))
            manager.createNotificationChannel(NotificationChannel(EVENTS,"BruniO · Events",NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
    fun allowed(c:Context,channel:String):Boolean {
        if(!permission(c) || !NotificationManagerCompat.from(c).areNotificationsEnabled()) return false
        if(Build.VERSION.SDK_INT<26) return true
        createChannels(c)
        return c.getSystemService(NotificationManager::class.java).getNotificationChannel(channel)?.importance!=NotificationManager.IMPORTANCE_NONE
    }
    fun settings(c:Context) {
        val intent=if(Build.VERSION.SDK_INT>=26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName)
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+c.packageName))
        runCatching {c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
    }
}
