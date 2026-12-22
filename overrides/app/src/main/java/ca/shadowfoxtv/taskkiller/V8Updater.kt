package ca.shadowfoxtv.taskkiller

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.cert.CertificateFactory

/** Foreground checks and verified, in-place updates for the stable Platinum Setup channel. */
internal class V8Updater(private val activity:ComponentActivity) {
    var latest by mutableStateOf<V8Release?>(null);private set
    var status by mutableStateOf("Updates are checked when ShadowFox opens.");private set
    var working by mutableStateOf(false);private set
    private var envelope:ByteArray?=null
    private val directory=File(activity.filesDir,"cleaner-updates")
    private val pending get()=File(directory,"pending.json")
    private val key by lazy {
        activity.assets.open("cleaner-update-key.der").use { CertificateFactory.getInstance("X.509").generateCertificate(it).publicKey }
    }
    private fun parse(bytes:ByteArray):V8Release {
        require(bytes.size<=360000)
        val wrapper=JSONObject(String(bytes,Charsets.UTF_8))
        val payload=Base64.decode(wrapper.getString("payload"),Base64.DEFAULT)
        require(V8UpdatePolicy.verify(payload,Base64.decode(wrapper.getString("signature"),Base64.DEFAULT),key)) { "Update signature rejected" }
        require(payload.size in 1..262144)
        val catalogue = JSONObject(String(payload,Charsets.UTF_8))
        require(catalogue.getInt("schemaVersion")==1 && catalogue.getLong("catalogueVersion") > 0)
        val apps = catalogue.getJSONArray("apps")
        require(apps.length() in 1..60)
        val j = (0 until apps.length()).map { apps.getJSONObject(it) }.single { it.getString("id") == "cleaner" }
        return V8Release(j.getString("id"),j.getString("packageName"),j.getInt("versionCode"),j.getString("version"),
            j.getInt("minSdk"),j.getString("url"),j.getString("sha256"),j.getLong("size"),j.getString("certificateSha256")).also {
            V8UpdatePolicy.validate(it,activity.packageName,BuildConfig.VERSION_CODE,Build.VERSION.SDK_INT)
        }
    }
    private fun connection(url:String):HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects=false;connectTimeout=8000;readTimeout=20000
        setRequestProperty("User-Agent","ShadowFox-Ultra-Cleaner/${BuildConfig.VERSION_NAME}")
        setRequestProperty("Cache-Control","no-cache")
    }
    private fun readCatalogueFile(name: String, stamp: Long, limit: Int): ByteArray {
        val c=connection(V8UpdatePolicy.BASE+name+"?t="+stamp)
        try {
            require(c.responseCode==200)
            return c.inputStream.use { input ->
                val out=java.io.ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                while(true) {
                    val count=input.read(buffer)
                    if(count<0) break
                    require(out.size()+count<=limit)
                    out.write(buffer,0,count)
                }
                out.toByteArray()
            }
        } finally { c.disconnect() }
    }

    private fun signedCatalogue(): ByteArray {
        val stamp=System.currentTimeMillis()
        val body=readCatalogueFile("catalogue.json",stamp,262144)
        val signature=readCatalogueFile("catalogue.sig",stamp,1024)
        return JSONObject().put("payload",Base64.encodeToString(body,Base64.NO_WRAP))
            .put("signature",String(signature,Charsets.US_ASCII).trim()).toString().toByteArray()
    }

    private fun releaseConnection(source: String): HttpURLConnection {
        var url=URL(source)
        repeat(5) {
            require(V8UpdatePolicy.allowedRedirect(url))
            val c=connection(url.toString())
            try {
                if(c.responseCode==200) return c
                require(c.responseCode in setOf(301,302,303,307,308))
                url=URL(url,requireNotNull(c.getHeaderField("Location")))
            } catch(e:Exception) { c.disconnect();throw e }
            c.disconnect()
        }
        error("Too many release redirects")
    }

    fun check() {
        if(working)return
        working=true;status="Checking for updates…"
        activity.lifecycleScope.launch {
            try {
                val result=withContext(Dispatchers.IO) {
                    directory.listFiles()?.forEach { file ->
                        val code=file.name.removePrefix("v8-").removeSuffix(".apk").toIntOrNull()
                        if(code != null && code <= BuildConfig.VERSION_CODE) file.delete()
                    }
                    val bytes=signedCatalogue()
                    Pair(parse(bytes),bytes)
                }
                envelope=result.second
                latest=result.first.takeIf { it.code>BuildConfig.VERSION_CODE }
                status=latest?.let { "Version ${it.version} is available." } ?: "Up to date / ${BuildConfig.VERSION_NAME}"
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { status="Could not check for updates. Try again when connected." }
            finally { working=false }
        }
    }
    @Suppress("DEPRECATION")
    private fun signers(info:PackageInfo):List<String> {
        if(Build.VERSION.SDK_INT>=28) {
            info.signingInfo?.let {
                if(it.hasMultipleSigners())return emptyList()
                val values=it.apkContentsSigners
                if(!values.isNullOrEmpty())return values.map { signature -> V8UpdatePolicy.digest(signature.toByteArray()) }
            }
        }
        return info.signatures?.map { V8UpdatePolicy.digest(it.toByteArray()) }.orEmpty()
    }
    @Suppress("DEPRECATION")
    private fun verifyFile(file:File,release:V8Release) {
        require(file.length()==release.size)
        val hash=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val b=ByteArray(65536);while(true) { val n=input.read(b);if(n<0)break;hash.update(b,0,n) } }
        require(hash.digest().joinToString("") { "%02x".format(it) }==release.sha256) { "Update hash rejected" }
        val pm=activity.packageManager
        val flags=PackageManager.GET_SIGNATURES or if(Build.VERSION.SDK_INT>=28) PackageManager.GET_SIGNING_CERTIFICATES else 0
        val archive=pm.getPackageArchiveInfo(file.absolutePath,flags) ?: error("Cannot read APK")
        val installed=pm.getPackageInfo(activity.packageName,flags)
        val code=if(Build.VERSION.SDK_INT>=28) archive.longVersionCode else archive.versionCode.toLong()
        require(V8UpdatePolicy.archiveMatches(release,archive.packageName,code,archive.versionName,signers(archive),signers(installed))) { "Update signer or package rejected" }
    }
    private suspend fun download(release:V8Release):File = withContext(Dispatchers.IO) {
        directory.mkdirs()
        directory.listFiles()?.filter { it.name.endsWith(".apk") && it.name!="v8-${release.code}.apk" }?.forEach { it.delete() }
        val file=File(directory,"v8-${release.code}.apk")
        try {
            val c=releaseConnection(release.url)
            try {
                require(c.responseCode==200)
                c.inputStream.use { input -> file.outputStream().use { out ->
                    val b=ByteArray(65536);var total=0L
                    while(true) { ensureActive();val n=input.read(b);if(n<0)break;total+=n;require(total<=release.size);out.write(b,0,n) }
                } }
            } finally { c.disconnect() }
            verifyFile(file,release);file
        } catch(e:Exception) { file.delete();throw e }
    }
    private fun canInstall()=Build.VERSION.SDK_INT<26 || activity.packageManager.canRequestPackageInstalls()
    private fun openInstaller(file:File) {
        val uri=FileProvider.getUriForFile(activity,activity.packageName+".updates",file)
        activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        pending.delete()
        status="Finish the update in Android's installer."
    }
    fun install(root:Boolean) {
        val release=latest ?: return
        val signed=envelope ?: return
        if(working)return
        working=true;status="Downloading and verifying ${release.version}…"
        activity.lifecycleScope.launch {
            try {
                val file=download(release)
                if(root) {
                    status="Installing ${release.version}…"
                    val success=withContext(Dispatchers.IO) {
                        val path=file.absolutePath.replace("'","'\\''")
                        RootShell.exec("pm install -r --user 0 '$path' && am start -n '${activity.packageName}/ca.shadowfoxtv.taskkiller.MainActivity'",60).success
                    }
                    if(success) { status="Update installed.";return@launch }
                }
                withContext(Dispatchers.IO) { pending.writeBytes(signed) }
                if(canInstall())openInstaller(file)
                else {
                    status="Allow updates for ShadowFox, then return to finish."
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.packageName)))
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { status="Update could not be verified or installed. Please retry." }
            finally { working=false }
        }
    }
    fun resumePending() {
        if(working || !canInstall() || !pending.exists())return
        working=true
        activity.lifecycleScope.launch {
            try {
                val file=withContext(Dispatchers.IO) {
                    val release=parse(pending.readBytes())
                    require(release.code>BuildConfig.VERSION_CODE)
                    File(directory,"v8-${release.code}.apk").also { verifyFile(it,release) }
                }
                openInstaller(file)
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { pending.delete();status="Please check for updates again." }
            finally { working=false }
        }
    }
}
