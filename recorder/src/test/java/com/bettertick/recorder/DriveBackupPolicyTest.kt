package com.bettertick.recorder

import org.junit.Assert.*
import org.junit.Test

class DriveBackupPolicyTest {
    @Test fun cloudPriorityIsOptInAndDoesNotUploadOldLocalFilesWhenRegularBackupIsOff() {
        assertEquals(0, backupPriority("first@example.com", "first@example.com", false))
        assertEquals(1, backupPriority(null, "first@example.com", true))
        assertNull(backupPriority(null, "first@example.com", false))
    }

    @Test fun changingAccountsNeverRedirectsQueuedDriveFirstRecordings() {
        assertNull(backupPriority("first@example.com", "second@example.com", true))
        assertNull(backupPriority("first@example.com", "second@example.com", false))
    }

    @Test fun localCopyIsEligibleForRemovalOnlyWhenSizeAndChecksumMatch() {
        val digest = "098f6bcd4621d373cade4e832627b4f6"
        assertTrue(verifiedDriveCopy(4, digest, 4, digest.uppercase()))
        assertFalse(verifiedDriveCopy(4, digest, 3, digest))
        assertFalse(verifiedDriveCopy(4, digest, 4, "other"))
        assertFalse(verifiedDriveCopy(4, digest, 4, null))
        assertFalse(verifiedDriveCopy(4, digest, null, digest))
        assertFalse(verifiedDriveCopy(0, digest, 0, digest))
    }

    @Test fun disabledDriveApiAndAccountPolicyHaveDifferentMessages() {
        assertTrue(driveApiFailureMessage(403, "SERVICE_DISABLED").contains("사용 설정"))
        assertTrue(driveApiFailureMessage(403, "domainPolicy").contains("조직 정책"))
        assertFalse(driveApiFailureMessage(403, null).contains("사용 설정"))
    }
}
