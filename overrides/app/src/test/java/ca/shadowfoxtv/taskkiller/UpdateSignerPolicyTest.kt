package ca.shadowfoxtv.taskkiller
import org.junit.Assert.*
import org.junit.Test
class UpdateSignerPolicyTest {
 @Test fun unknownCertificatesNeverMatch() {
  assertFalse(matchingUpdateSigners(emptySet(), emptySet()))
  assertFalse(matchingUpdateSigners(setOf("original"), emptySet()))
  assertFalse(matchingUpdateSigners(emptySet(), setOf("original")))
 }
 @Test fun acceptsOriginalSignerAndRejectsDifferentSigner() {
  assertTrue(matchingUpdateSigners(setOf("original"), setOf("original")))
  assertFalse(matchingUpdateSigners(setOf("original"), setOf("other")))
 }
 @Test fun requiresTheCompleteOriginalSignerSet() {
  assertTrue(matchingUpdateSigners(setOf("a","b"), setOf("b","a")))
  assertFalse(matchingUpdateSigners(setOf("a","b"), setOf("a")))
 }
}
