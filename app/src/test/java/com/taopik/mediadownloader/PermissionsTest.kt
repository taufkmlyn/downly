package com.taopik.mediadownloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PermissionsTest {

    @Test fun notificationOnlyAndroid13Plus() {
        assertNull(DownlyPermissions.notificationPermission(32))
        assertEquals(
            "android.permission.POST_NOTIFICATIONS",
            DownlyPermissions.notificationPermission(33))
        assertEquals(
            "android.permission.POST_NOTIFICATIONS",
            DownlyPermissions.notificationPermission(37))
    }

    @Test fun mediaPermissionsPerAndroidVersion() {
        // Android 14-17: granular + partial-access permission
        for (sdk in listOf(34, 35, 36, 37)) {
            val perms = DownlyPermissions.mediaPermissions(sdk)
            assertTrue(perms.contains("android.permission.READ_MEDIA_VIDEO"))
            assertTrue(perms.contains("android.permission.READ_MEDIA_IMAGES"))
            assertTrue(perms.contains(
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"))
        }
        // Android 13: granular, no partial-access permission yet
        val sdk33 = DownlyPermissions.mediaPermissions(33)
        assertEquals(2, sdk33.size)
        // Android 12 and below: legacy read only
        assertEquals(
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
            DownlyPermissions.mediaPermissions(32))
        assertEquals(
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
            DownlyPermissions.mediaPermissions(26))
    }

    @Test fun legacyWriteOnlyAndroid9AndBelow() {
        assertEquals(
            "android.permission.WRITE_EXTERNAL_STORAGE",
            DownlyPermissions.legacyWritePermission(28))
        assertNull(DownlyPermissions.legacyWritePermission(29))
        assertNull(DownlyPermissions.legacyWritePermission(37))
    }

    @Test fun tempBasePrefersInternalFilesDir() {
        val files = Files.createTempDirectory("files").toFile()
        val cache = Files.createTempDirectory("cache").toFile()
        val chosen = DownlyPermissions.chooseTempBase(files, cache)
        assertEquals(File(files, "tmp").absolutePath, chosen.absolutePath)
        assertTrue(chosen.exists() && chosen.canWrite())
        files.deleteRecursively(); cache.deleteRecursively()
    }

    @Test fun tempBaseFallsBackToCacheWhenFilesUnwritable() {
        val files = Files.createTempDirectory("files").toFile()
        val cache = Files.createTempDirectory("cache").toFile()
        // Block files/tmp creation with a regular file of the same name.
        File(files, "tmp").writeText("block")
        val chosen = DownlyPermissions.chooseTempBase(files, cache)
        assertEquals(File(cache, "tmp").absolutePath, chosen.absolutePath)
        files.deleteRecursively(); cache.deleteRecursively()
    }
}
