package com.fabrictex.hr

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * التحديث التلقائي: بيسأل GitHub عن آخر Release في الريبو،
 * ولو رقم النسخة (من الـ tag زي v1.0.7 → 10007) أكبر من النسخة اللي على الموبايل
 * بيطلع "يتوفر تحديث الآن" وينزّل الـ APK ويثبّته.
 */
object Updater {
    private const val PREFS = "upd"

    fun codeFromTag(tag: String): Int {
        val p = tag.trimStart('v', 'V').split(".").mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val a = p.getOrElse(0) { 0 }; val b = p.getOrElse(1) { 0 }; val c = p.getOrElse(2) { 0 }
        return a * 10000 + b * 100 + c
    }

    fun check(act: Activity, manual: Boolean = false) {
        val repo = BuildConfig.UPDATE_REPO
        if (repo.startsWith("OWNER/")) return
        val prefs = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong("last", 0)
        if (!manual && System.currentTimeMillis() - last < 3 * 60 * 60 * 1000L) return // كل 3 ساعات بالكتير
        thread {
            try {
                val c = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
                c.setRequestProperty("Accept", "application/vnd.github+json")
                c.connectTimeout = 10000; c.readTimeout = 10000
                if (c.responseCode != 200) return@thread
                val j = JSONObject(c.inputStream.bufferedReader().readText())
                prefs.edit().putLong("last", System.currentTimeMillis()).apply()
                val tag = j.optString("tag_name")
                val remote = codeFromTag(tag)
                if (remote <= BuildConfig.VERSION_CODE) {
                    if (manual) act.runOnUiThread { Toast.makeText(act, "عندك آخر نسخة ✓", Toast.LENGTH_SHORT).show() }
                    return@thread
                }
                val assets = j.optJSONArray("assets") ?: return@thread
                var apk: String? = null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break }
                }
                apk ?: return@thread
                val notes = j.optString("body").take(600)
                act.runOnUiThread {
                    if (act.isFinishing) return@runOnUiThread
                    AlertDialog.Builder(act)
                        .setTitle("🎉 يتوفر تحديث الآن")
                        .setMessage("النسخة الجديدة ${tag.trimStart('v')} جاهزة.\n\n$notes")
                        .setPositiveButton("حدّث دلوقتي") { _, _ -> download(act, apk, tag) }
                        .setNegativeButton("بعدين", null)
                        .show()
                }
            } catch (_: Exception) { }
        }
    }

    private fun download(act: Activity, url: String, tag: String) {
        if (Build.VERSION.SDK_INT >= 26 && !act.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(act, "اسمح للأبليكيشن يثبّت التحديث، وارجع دوس حدّث تاني", Toast.LENGTH_LONG).show()
            act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}")))
            return
        }
        val name = "FabricTexHR-$tag.apk"
        val dir = act.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        File(dir, name).delete()
        val dm = act.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle("تحديث فابريك تكس HR")
            .setDescription("بينزل النسخة ${tag.trimStart('v')}")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(act, Environment.DIRECTORY_DOWNLOADS, name)
        val id = dm.enqueue(req)
        Toast.makeText(act, "بينزل التحديث…", Toast.LENGTH_SHORT).show()
        val rx = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) {
                if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return
                try { act.unregisterReceiver(this) } catch (_: Exception) {}
                val f = File(dir, name)
                if (!f.exists()) { Toast.makeText(act, "التحديث مانزلش، جرّب تاني", Toast.LENGTH_LONG).show(); return }
                val uri = FileProvider.getUriForFile(act, "${act.packageName}.files", f)
                act.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
        ContextCompat.registerReceiver(act, rx, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED)
    }
}
