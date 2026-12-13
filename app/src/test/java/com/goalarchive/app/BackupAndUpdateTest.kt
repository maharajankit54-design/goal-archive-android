package com.goalarchive.app

import com.goalarchive.app.domain.BrandIdentity
import com.goalarchive.app.services.AppUpdateManager
import com.goalarchive.app.services.BackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupAndUpdateTest {

    @Test
    fun brandIdentityMatchesFinalSpecification() {
        assertEquals("GOAL ARCHIVE", BrandIdentity.APP_NAME)
        assertEquals("Personal Discipline & Life Management", BrandIdentity.APP_SUBTITLE)
        assertEquals("पं. अंकित शर्मा", BrandIdentity.FOUNDER_NAME)
    }

    @Test
    fun versionComparisonAndChecksumParsingWork() {
        assertTrue(AppUpdateManager.isNewerVersion("1.0.1", "1.0.0"))
        assertFalse(AppUpdateManager.isNewerVersion("1.0.0", "1.0.0"))
        val sample = "abc123def456  GoalArchive-release.apk\n999888777666  GoalArchive-debug.apk"
        assertEquals("abc123def456", AppUpdateManager.parseChecksumForFile(sample, "GoalArchive-release.apk"))
    }

    @Test
    fun zipSlipProtectionRejectsPathTraversal() {
        val base = File("/tmp/qa_restore_test")
        assertTrue(BackupManager.isSafeZipPath(base, "database/goal_archive.db"))
        assertFalse(BackupManager.isSafeZipPath(base, "../../etc/passwd"))
    }
}
