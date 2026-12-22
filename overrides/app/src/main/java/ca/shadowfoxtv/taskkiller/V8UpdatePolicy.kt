package ca.shadowfoxtv.taskkiller

import java.security.PublicKey
import java.security.Signature
import java.security.MessageDigest

internal data class V8Release(val channel:String,val packageName:String,val code:Int,val version:String,
    val minSdk:Int,val url:String,val sha256:String,val size:Long,val certificateSha256:String)

internal object V8UpdatePolicy {
    const val CERT="dbeaa730922e43d84ac91a7ae2c9f22ee317884b36527ca2a05c8972a6e6d84a"
    const val PACKAGE="ca.shadowfoxtv.taskkiller"
    const val BASE="https://raw.githubusercontent.com/gervaism-afk/shadowfox-tv-releases/setup-installer/setup-installer/"
    fun apkUrl(version: String) =
        "https://github.com/gervaism-afk/ShadowFox-TV---Fast-Task-Killer/releases/download/v$version/ShadowFox-TV-Cache-Cleaner-v$version.apk"

    fun allowedRedirect(url: java.net.URL): Boolean =
        url.protocol == "https" && url.port in setOf(-1,443) && url.userInfo == null &&
            url.host in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    fun verify(payload:ByteArray,signature:ByteArray,key:PublicKey):Boolean = runCatching {
        Signature.getInstance("SHA256withRSA").run { initVerify(key);update(payload);verify(signature) }
    }.getOrDefault(false)
    fun validate(release:V8Release,installedPackage:String,installedCode:Int,sdk:Int):Boolean {
        require(installedPackage==PACKAGE && release.packageName==PACKAGE && release.channel=="cleaner") { "Wrong update channel" }
        require(Regex("[0-9]+\\.[0-9]+\\.[0-9]+").matches(release.version)) { "Invalid version" }
        require(release.code>0 && release.minSdk in 23..sdk && release.size in 1..104857600L) { "Unsupported update" }
        require(release.url==apkUrl(release.version)) { "Unexpected update source" }
        require(Regex("[0-9a-f]{64}").matches(release.sha256) && release.certificateSha256==CERT) { "Invalid update identity" }
        return release.code>installedCode
    }
    fun digest(bytes:ByteArray):String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    fun archiveMatches(release:V8Release,pkg:String?,code:Long,version:String?,signers:List<String>,installedSigners:List<String>):Boolean =
        release.certificateSha256==CERT && pkg==PACKAGE && code==release.code.toLong() && version==release.version && signers==listOf(CERT) && installedSigners==listOf(CERT)
}
