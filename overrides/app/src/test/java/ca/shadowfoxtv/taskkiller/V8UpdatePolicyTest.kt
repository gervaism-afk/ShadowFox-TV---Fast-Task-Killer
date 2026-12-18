package ca.shadowfoxtv.taskkiller

import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature

class V8UpdatePolicyTest {
    private val valid=V8Release("cleaner-v8-beta",V8UpdatePolicy.PACKAGE,80008,"8.0.0-beta.8",23,
        V8UpdatePolicy.BASE+"ShadowFox-Ultra-Cleaner-8.0.0-beta.8.apk","a".repeat(64),10783025,V8UpdatePolicy.CERT)
    private fun accepts(r:V8Release)=V8UpdatePolicy.validate(r,V8UpdatePolicy.PACKAGE,80007,34)
    private fun rejects(r:V8Release) { assertThrows(IllegalArgumentException::class.java) { accepts(r) } }
    @Test fun signedMetadataRejectsTamperingAndWrongKeys() {
        val generator=KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val pair=generator.generateKeyPair();val payload="trusted release metadata".toByteArray()
        val signature=Signature.getInstance("SHA256withRSA").run { initSign(pair.private);update(payload);sign() }
        assertTrue(V8UpdatePolicy.verify(payload,signature,pair.public))
        assertFalse(V8UpdatePolicy.verify("modified".toByteArray(),signature,pair.public))
        assertFalse(V8UpdatePolicy.verify(payload,signature,generator.generateKeyPair().public))
        assertFalse(V8UpdatePolicy.verify(payload,byteArrayOf(1,2),pair.public))
    }
    @Test fun acceptsOnlyForwardVersions() {
        assertTrue(accepts(valid));assertFalse(accepts(valid.copy(code=80007)));assertFalse(accepts(valid.copy(code=80006)))
    }
    @Test fun isolatesBetaPackageAndChannel() {
        rejects(valid.copy(packageName="ca.shadowfoxtv.taskkiller"));rejects(valid.copy(channel="production"))
        assertThrows(IllegalArgumentException::class.java) { V8UpdatePolicy.validate(valid,"wrong.package",1,34) }
    }
    @Test fun boundsVersionSourceAndFileSize() {
        rejects(valid.copy(version="../../other"));rejects(valid.copy(url="http://example.com/file.apk"))
        rejects(valid.copy(url=valid.url+"?other.apk"));rejects(valid.copy(size=0));rejects(valid.copy(size=104857601))
        rejects(valid.copy(minSdk=35));rejects(valid.copy(minSdk=1))
    }
    @Test fun requiresPinnedCertificateAndFullHash() {
        rejects(valid.copy(certificateSha256="b".repeat(64)));rejects(valid.copy(sha256="abc"))
    }
    @Test fun checksArchiveIdentityAndInstalledSigner() {
        fun matches(pkg:String?=V8UpdatePolicy.PACKAGE,code:Long=80008,version:String?=valid.version,
            signed:List<String> = listOf(V8UpdatePolicy.CERT),installed:List<String> = listOf(V8UpdatePolicy.CERT))=
            V8UpdatePolicy.archiveMatches(valid,pkg,code,version,signed,installed)
        assertTrue(matches());assertFalse(matches(pkg="ca.shadowfoxtv.taskkiller"));assertFalse(matches(code=80007));assertFalse(matches(version="other"))
        assertFalse(matches(signed=emptyList()));assertFalse(matches(installed=emptyList()))
        assertFalse(matches(signed=listOf(V8UpdatePolicy.CERT,"other")));assertFalse(matches(installed=listOf("other")))
    }
    @Test fun sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",V8UpdatePolicy.digest("abc".toByteArray()))
    }
}
