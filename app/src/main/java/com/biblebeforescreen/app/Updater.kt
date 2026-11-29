package com.biblebeforescreen.app
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Updater {
    private fun open(u: String) = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 60000; setRequestProperty("Accept", "application/vnd.github+json") }
    fun current(c: Context) = c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode.toInt()
    /** (versionCode, apkUrl) when a newer release exists, else null. Run off the main thread. */
    fun latestNewer(c: Context): Pair<Int, String>? {
        if (!BuildConfig.DIRECT || BuildConfig.GH_REPO.isBlank()) return null
        return try {
            val j = JSONObject(open("https://api.github.com/repos/${BuildConfig.GH_REPO}/releases/latest").inputStream.bufferedReader().readText())
            val v = j.getString("tag_name").trimStart('v').toInt()
            val a = j.getJSONArray("assets"); var url = ""
            for (i in 0 until a.length()) if (a.getJSONObject(i).getString("name").endsWith(".apk")) url = a.getJSONObject(i).getString("browser_download_url")
            if (url.isEmpty() || v <= current(c)) null else v to url
        } catch (e: Exception) { null }
    }
    fun download(c: Context, url: String): File? = try {
        val f = File(File(c.cacheDir, "update").apply { mkdirs() }, "bbs.apk")
        open(url).inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; f
    } catch (e: Exception) { null }
    fun install(c: Context, f: File) {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".fp", f)
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
