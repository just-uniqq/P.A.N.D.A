package com.jaswanth.panda

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Unit Test Suite for Stage 8: Privacy Proof.
 * Verifies:
 * 1. AndroidManifest.xml enforces allowBackup="false" and zero network permissions.
 * 2. data_extraction_rules.xml excludes everything.
 * 3. backup_rules.xml excludes everything.
 */
class Stage8PrivacyProofTest {

    @Test
    fun testManifestHasNoNetworkPermissions() {
        val manifest = File("src/main/AndroidManifest.xml")
        val content = if (manifest.exists()) manifest.readText() else File("app/src/main/AndroidManifest.xml").readText()

        assertFalse("Manifest must not declare INTERNET permission", content.contains("android.permission.INTERNET"))
        assertFalse("Manifest must not declare ACCESS_NETWORK_STATE", content.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertTrue("Manifest must declare allowBackup='false'", content.contains("android:allowBackup=\"false\""))
    }

    @Test
    fun testDataExtractionRulesExcludeAll() {
        val file = File("src/main/res/xml/data_extraction_rules.xml")
        val content = if (file.exists()) file.readText() else File("app/src/main/res/xml/data_extraction_rules.xml").readText()

        assertTrue("Must exclude root", content.contains("domain=\"root\""))
        assertTrue("Must exclude file", content.contains("domain=\"file\""))
        assertTrue("Must exclude database", content.contains("domain=\"database\""))
        assertTrue("Must exclude sharedpref", content.contains("domain=\"sharedpref\""))
        assertTrue("Must exclude external", content.contains("domain=\"external\""))
    }

    @Test
    fun testBackupRulesExcludeAll() {
        val file = File("src/main/res/xml/backup_rules.xml")
        val content = if (file.exists()) file.readText() else File("app/src/main/res/xml/backup_rules.xml").readText()

        assertTrue("Must exclude root", content.contains("domain=\"root\""))
        assertTrue("Must exclude file", content.contains("domain=\"file\""))
        assertTrue("Must exclude database", content.contains("domain=\"database\""))
        assertTrue("Must exclude sharedpref", content.contains("domain=\"sharedpref\""))
        assertTrue("Must exclude external", content.contains("domain=\"external\""))
    }
}
