package com.varsel.expensetracker

import com.varsel.expensetracker.data.local.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Properties

class AppVersionConfigTest {

    private fun computeVersionCode(major: Int, minor: Int, patch: Int): Int {
        require(major >= 1)
        require(minor in 0..99)
        require(patch in 0..99)
        return major * 10000 + minor * 100 + patch
    }

    @Test
    fun `buildConfig matches central version properties and exceeds legacy versionCode`() {
        val propsFile = listOf(
            File("version.properties"),
            File("../version.properties")
        ).firstOrNull { it.exists() }
            ?: error("version.properties not found from working directory ${File(".").absolutePath}")

        val props = Properties().apply {
            propsFile.inputStream().use { load(it) }
        }

        val major = props.getProperty("VERSION_MAJOR").trim().toInt()
        val minor = props.getProperty("VERSION_MINOR").trim().toInt()
        val patch = props.getProperty("VERSION_PATCH").trim().toInt()

        val expectedName = "$major.$minor.$patch"
        val expectedCode = computeVersionCode(major, minor, patch)

        assertEquals("com.varsel.expensetracker", BuildConfig.APPLICATION_ID)
        assertEquals(expectedName, BuildConfig.VERSION_NAME)
        assertEquals(expectedCode, BuildConfig.VERSION_CODE)
        assertTrue(
            "versionCode must stay strictly > legacy 6 so in-place updates work without uninstalling",
            BuildConfig.VERSION_CODE > 6
        )
        assertTrue(AppDatabase.DATABASE_VERSION >= 21)
    }

    @Test
    fun `minor 1_1_x and major 1_y_x version bumps produce strictly increasing versionCodes`() {
        val v110 = computeVersionCode(1, 1, 0)
        val v111 = computeVersionCode(1, 1, 1)
        val v112 = computeVersionCode(1, 1, 2)
        val v120 = computeVersionCode(1, 2, 0)
        val v130 = computeVersionCode(1, 3, 0)
        val v200 = computeVersionCode(2, 0, 0)

        assertTrue(6 < v110)
        assertTrue(v110 < v111)
        assertTrue(v111 < v112)
        assertTrue(v112 < v120)
        assertTrue(v120 < v130)
        assertTrue(v130 < v200)
    }
}
