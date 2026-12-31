package com.miflix.native2.data

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.miflix.native2.BuildConfig
import com.miflix.native2.MainActivity
import com.miflix.native2.R
import com.miflix.native2.model.ReleaseNotice
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.*
import java.util.concurrent.TimeUnit

internal object ReleaseAlertsRP164 {
 val lock=Mutex()
 private const val WORK="brunio_release_alerts_rp164"
 private const val CHANNEL="brunio_my_list_releases_rp164"
 private fun prefs(c:Context)=c.getSharedPreferences("brunio_release_alerts_rp164",0)
 fun enabled(c:Context)=NotificationAccessRP325.mobile(c)
 fun configure(c:Context,owner:String,name:String,ids:List<String>,token:String,language:String,isEnabled:Boolean,force:Boolean=false) {
  if(!enabled(c) || c is GuestContextRP150) return
  val p=prefs(c)
  if(!isEnabled) {p.edit().remove("active").apply();WorkManager.getInstance(c).cancelUniqueWork(WORK);WorkManager.getInstance(c).cancelUniqueWork("${WORK}_initial");return}
  NotificationAccessRP325.createChannels(c)
  val old=p.getString("ids:$owner","");val rows=JSONArray(ids.filter(FavoriteSyncRP164::valid).distinct()).toString()
  val changed=old!=rows || p.getString("active","")!=owner
  p.edit().putString("active",owner).putString("ids:$owner",rows).putString("token:$owner",token).putString("language:$owner",language).putString("name:$owner",name).apply()
  val constraints=Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK,ExistingPeriodicWorkPolicy.UPDATE,PeriodicWorkRequestBuilder<ReleaseWorkerRP164>(30,TimeUnit.MINUTES).setConstraints(constraints).build())
  if((changed || force) && ids.isNotEmpty()) WorkManager.getInstance(c).enqueueUniqueWork("${WORK}_initial",ExistingWorkPolicy.KEEP,OneTimeWorkRequestBuilder<ReleaseWorkerRP164>().setConstraints(constraints).build())
 }
 fun allowed(c:Context)=NotificationAccessRP325.allowed(c,CHANNEL)
 @Synchronized fun notify(c:Context,owner:String,release:ReleaseNotice) {
  if(!enabled(c) || !allowed(c) || prefs(c).getString("active","")!=owner) return
  val delivered=prefs(c).getStringSet("delivered:$owner",emptySet()).orEmpty()
  if(release.id in delivered) return
  val manager=c.getSystemService(NotificationManager::class.java)
  if(Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(NotificationChannel(CHANNEL,"BruniO · My List releases",NotificationManager.IMPORTANCE_DEFAULT))
  if(!NotificationAccessRP325.allowed(c,CHANNEL)) return
  val intent=Intent(c,MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(android.net.Uri.parse("brunio://content/${release.item.type}/${release.item.id}"))
  val pi=PendingIntent.getActivity(c,(owner+release.id).hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val notification=NotificationCompat.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_release_rp164).setContentTitle(release.item.title).setContentText(release.message).setStyle(NotificationCompat.BigTextStyle().bigText(release.message)).setContentIntent(pi).setAutoCancel(true).build()
  try {manager.notify((owner+release.id).hashCode(),notification);prefs(c).edit().putStringSet("delivered:$owner",(delivered+release.id).toList().takeLast(1000).toSet()).apply()} catch(_:SecurityException) {}
 }
 fun clearGeneration(prefs: SharedPreferences, key: String): Long =
  prefs.getLong("clear_generation:$key", 0L)

 @Synchronized fun clearHistory(prefs: SharedPreferences, key: String) {
  prefs.edit().remove(key)
   .putLong("clear_generation:$key", clearGeneration(prefs, key) + 1).apply()
 }

 @Synchronized fun saveHistory(
  prefs: SharedPreferences, key: String, generation: Long, knownKey: String, known: JSONObject, rows: JSONArray
 ): Boolean {
  if (clearGeneration(prefs, key) != generation) return false
  prefs.edit().putString(knownKey, known.toString()).putString(key, rows.toString()).apply()
  return true
 }

 suspend fun scan(c:Context)=lock.withLock {
  val p=prefs(c);val owner=p.getString("active","") ?: return@withLock
  val local=LocalStore(c);val current="${local.loadSession()?.userId ?: "local"}:${local.profileId() ?: "default"}"
  if(owner!=current) return@withLock
  val token=p.getString("token:$owner","").orEmpty().ifBlank {BuildConfig.MIFLIX_TMDB_TOKEN};if(token.isBlank()) return@withLock
  val a=JSONArray(p.getString("ids:$owner","[]"));val ids=(0 until a.length()).map {a.optString(it)}
  val cursor=p.getInt("cursor:$owner",0);val batch=ReleasePolicyRP164.batch(ids,cursor)
  val repo=TmdbRepository(token).apply {language=p.getString("language:$owner","en-US").orEmpty()}
  val noticesPrefs=c.getSharedPreferences(PLAYBACK_PREFS,0)
  val knownKey="known_${owner.replaceFirst(':','_')}";val noticesKey="notices_${owner.replaceFirst(':','_')}"
  val generation = clearGeneration(noticesPrefs, noticesKey)
  val known=runCatching {JSONObject(noticesPrefs.getString(knownKey,"{}"))}.getOrDefault(JSONObject())
  val old=runCatching {JSONArray(noticesPrefs.getString(noticesKey,"[]"))}.getOrDefault(JSONArray());val rows=objectsRP164(old).toMutableList()
  // Replay only recent, actually detected events missed while system permission was blocked.
  val today=java.time.LocalDate.now()
  if(allowed(c)) rows.take(100).forEach {row->
   if(p.getString("active","")!=owner || row.optString("cloud") !in ids) return@forEach
   val date=runCatching {java.time.LocalDate.parse(row.optString("date"))}.getOrNull() ?: return@forEach
   if(date.isBefore(today.minusDays(2)) || date.isAfter(today)) return@forEach
   val parts=row.optString("cloud").split(':')
   val type=parts.getOrNull(1)?.takeIf {it in setOf("movie","series")} ?: return@forEach
   val id=parts.getOrNull(2)?.toIntOrNull() ?: return@forEach
   val noticeId=row.optString("id").takeIf {it.isNotBlank()} ?: return@forEach
   val item=com.miflix.native2.model.MediaSummary(id,type,row.optString("title"),row.optString("overview"),null,row.optString("poster").takeIf {it.isNotBlank()},0.0,"")
   notify(c,owner,ReleaseNotice(noticeId,item,row.optString("message"),date.toString()))
  }
  for(id in batch) {
   if(p.getString("active","")!=owner) return@withLock
   try {
    val item=repo.byCloudId(id) ?: continue;val release=repo.latestRelease(item)
    if(ReleasePolicyRP164.changed(known.optString(id).takeIf {known.has(id)},release?.id) && release!=null) {
     if(rows.none {it.optString("id")==release.id}) rows.add(0,JSONObject().put("id",release.id).put("cloud",item.cloudId).put("title",item.title).put("overview",item.overview).put("poster",item.poster).put("message",release.message).put("date",release.date))
     notify(c,owner,release)
    }
    known.put(id,release?.id ?: "pending")
   } catch(e:CancellationException) {throw e} catch(_:Exception) {}
  }
  if (!saveHistory(noticesPrefs, noticesKey, generation, knownKey, known, JSONArray(rows))) return@withLock
  p.edit().putInt("cursor:$owner",if(ids.isEmpty()) 0 else (cursor+batch.size)%ids.size).apply()
 }
 private fun objectsRP164(a:JSONArray)=(0 until a.length()).mapNotNull {a.optJSONObject(it)}
 const val PLAYBACK_PREFS="miflix_playback"
}
class ReleaseWorkerRP164(c:Context,p:WorkerParameters):CoroutineWorker(c,p) {
 override suspend fun doWork():Result {return try {withTimeout(8*60_000L) {ReleaseAlertsRP164.scan(applicationContext)};Result.success()} catch(_:TimeoutCancellationException) {Result.retry()} catch(e:CancellationException) {throw e} catch(_:Exception) {Result.retry()}}
}
