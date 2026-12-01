package com.pakat.app

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pakat.core.data.aicore.AiCoreInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

/**
 * M3a step 7: the AI Core install chain against signed fixture
 * packages — happy path, activation, anti-downgrade, rollback, and
 * the tamper cases (wrong signing key, stale digests, wrong package
 * hash). Fixtures were produced with openssl + the documented
 * PACKAGE-FORMAT layout under a throwaway test key.
 */
@RunWith(AndroidJUnit4::class)
class AiCoreInstallerTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun installer(): AiCoreInstaller {
        val publicKey = Base64.decode(TEST_PUBLIC_KEY_B64, Base64.DEFAULT)
        return AiCoreInstaller(
            context,
            mapOf("test-1" to publicKey),
            appVersionCode = 1,
        )
    }

    private fun asset(name: String): ByteArray =
        // Fixture packages live in the TEST apk's assets, not the app's.
        InstrumentationRegistry.getInstrumentation().context.assets
            .open(name).readBytes()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    @Before
    fun clean() {
        File(context.filesDir, "aicore").deleteRecursively()
    }

    @Test
    fun stageActivateAndRollback() {
        val installer = installer()
        val v7 = asset("aicore_v7.pakat-ai")
        val staged = installer.stagePackage(v7, sha256(v7))
        assertTrue("v7 stages: $staged", staged is AiCoreInstaller.StageResult.Staged)
        assertTrue(installer.activateStaged())
        assertEquals(7, installer.installedVersionCode())
        assertTrue(installer.activeRulesFile()?.exists() == true)

        // Anti-downgrade: the same version cannot be staged again.
        val again = installer.stagePackage(v7, sha256(v7))
        assertTrue(again is AiCoreInstaller.StageResult.Rejected)

        // v8 stages + activates; rollback returns to v7.
        val v8 = asset("aicore_v8.pakat-ai")
        assertTrue(
            installer.stagePackage(v8, sha256(v8))
                is AiCoreInstaller.StageResult.Staged,
        )
        assertTrue(installer.activateStaged())
        assertEquals(8, installer.installedVersionCode())
        assertTrue(installer.rollback())
        assertEquals(7, installer.installedVersionCode())
    }

    @Test
    fun wrongKeySignatureIsRejected() {
        val installer = installer()
        val bad = asset("aicore_badsig.pakat-ai")
        val result = installer.stagePackage(bad, sha256(bad))
        assertTrue(result is AiCoreInstaller.StageResult.Rejected)
        assertEquals(0, installer.installedVersionCode())
    }

    @Test
    fun tamperedRulesAreRejectedByDigests() {
        val installer = installer()
        val tampered = asset("aicore_tampered.pakat-ai")
        val result = installer.stagePackage(tampered, sha256(tampered))
        assertTrue(result is AiCoreInstaller.StageResult.Rejected)
        assertEquals(0, installer.installedVersionCode())
    }

    @Test
    fun wrongPackageHashIsRejected() {
        val installer = installer()
        val v7 = asset("aicore_v7.pakat-ai")
        val v8 = asset("aicore_v8.pakat-ai")
        val result = installer.stagePackage(v7, sha256(v8))
        assertTrue(result is AiCoreInstaller.StageResult.Rejected)
    }

    @Test
    fun modelPackInstallsAndBadModelSetsAreRejected() {
        val installer = installer()
        // The v2 pack carries the full model set and installs.
        val v9 = asset("aicore_v9_model.pakat-ai")
        val staged = installer.stagePackage(v9, sha256(v9))
        assertTrue("v9 stages: $staged", staged is AiCoreInstaller.StageResult.Staged)
        assertTrue(installer.activateStaged())
        assertEquals(9, installer.installedVersionCode())
        // The installed artefacts parse through the strict loaders.
        val artefacts = com.pakat.core.data.aicore.ModelRepository(context).active()
        assertTrue("installed model set resolves", artefacts != null)
        assertEquals(0.93, artefacts!!.calibrator.tQuarantine, 1e-9)

        // A partial model set rejects the whole pack.
        val v10 = asset("aicore_v10_partial.pakat-ai")
        val partial = installer.stagePackage(v10, sha256(v10))
        assertTrue(
            "partial model set rejected: $partial",
            partial is AiCoreInstaller.StageResult.Rejected,
        )

        // A structurally invalid model rejects the whole pack.
        val v11 = asset("aicore_v11_badmodel.pakat-ai")
        val bad = installer.stagePackage(v11, sha256(v11))
        assertTrue(
            "invalid model rejected: $bad",
            bad is AiCoreInstaller.StageResult.Rejected,
        )
        assertEquals(9, installer.installedVersionCode())
    }

    private companion object {
        // Fixtures are regenerated by tools/build_fixtures.py, which
        // prints the key to sync here (throwaway test key only).
        const val TEST_PUBLIC_KEY_B64 = "0cHbGyqunhTR35mEyMiYVgwRCt7T1osdpsy+3JcYl2g="
    }
}
