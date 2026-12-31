package ca.shadowfoxtv.taskkiller

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import org.json.JSONObject
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

internal object InstallReports {
    private const val JOB = 7202
    private fun prefs(c: Context) = c.getSharedPreferences("install_reports", Context.MODE_PRIVATE)
    fun answered(c: Context) = prefs(c).contains("allowed")
    fun enabled(c: Context) = !BuildConfig.DEBUG && c.packageName == "ca.shadowfoxtv.taskkiller" &&
        prefs(c).getBoolean("allowed", false)

    @Synchronized fun choose(c: Context, yes: Boolean) {
        prefs(c).edit().putBoolean("allowed", yes).apply()
        if (yes) enqueue(c) else {
            c.getSystemService(JobScheduler::class.java)?.cancel(JOB)
            val edit = prefs(c).edit()
            prefs(c).all.keys.filter { it.startsWith("pending.") }.forEach { edit.remove(it) }
            edit.apply()
        }
    }

    // Keep the same receipt across retries and consent changes. Backups are disabled.
    @Synchronized fun enqueue(c: Context) {
        if (!enabled(c)) return
        runCatching {
            val p = prefs(c)
            val code = BuildConfig.VERSION_CODE
            if (!p.contains("sent.$code") && !p.contains("pending.$code")) {
                val info = c.packageManager.getPackageInfo(c.packageName, 0)
                val kind = if (info.lastUpdateTime > info.firstInstallTime) "update" else "new"
                val receipt = p.getString("id.$code", null) ?: UUID.randomUUID().toString()
                val body = JSONObject().put("build", code.toString()).put("version", BuildConfig.VERSION_NAME)
                    .put("kind", kind).put("receipt", receipt).toString()
                if (!p.edit().putString("id.$code", receipt).putString("pending.$code", body).commit()) return
            }
            if (p.all.keys.none { it.startsWith("pending.") }) return
            val scheduler = c.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.allPendingJobs.none { it.id == JOB }) {
                scheduler.schedule(JobInfo.Builder(JOB, ComponentName(c, InstallReportJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
                    .setBackoffCriteria(60000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL).build())
            }
        }
    }

    fun send(c: Context): Boolean {
        val p = prefs(c)
        for ((key, body) in p.all) {
            if (!key.startsWith("pending.") || body !is String) continue
            if (!enabled(c) || Thread.currentThread().isInterrupted) return false
            val conn = URL("https://autosetup-production.up.railway.app/api/cleaner/install").openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("User-Agent", "ShadowFox-Cleaner")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray()) }
                if (conn.responseCode != 204) return true
                p.edit().remove(key).putBoolean("sent." + key.substringAfter("."), true).apply()
            } finally {
                conn.disconnect()
            }
        }
        return false
    }
}

class InstallReportJob : JobService() {
    private var worker: Thread? = null
    override fun onStartJob(params: JobParameters): Boolean {
        worker = Thread {
            val retry = runCatching { InstallReports.send(this) }.getOrDefault(true)
            if (!Thread.currentThread().isInterrupted) jobFinished(params, retry)
        }.also { it.start() }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        worker?.interrupt()
        return InstallReports.enabled(this)
    }
}
