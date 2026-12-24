package com.varsel.expensetracker.di

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.varsel.expensetracker.data.local.AppDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DatabaseModuleTest {

    private fun readMinimumSupportedVersion(factory: SupportOpenHelperFactory): Int {
        val context: Context = ApplicationProvider.getApplicationContext()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(AppDatabase.DATABASE_NAME)
            .callback(object : SupportSQLiteOpenHelper.Callback(AppDatabase.DATABASE_VERSION) {
                override fun onCreate(db: SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val supportHelper = factory.create(config)
        val openHelperField = supportHelper.javaClass.getDeclaredField("openHelper").apply {
            isAccessible = true
        }
        val openHelper = openHelperField.get(supportHelper)!!
        val minVersionField = openHelper.javaClass.superclass!!.getDeclaredField("mMinimumSupportedVersion").apply {
            isAccessible = true
        }
        return minVersionField.getInt(openHelper)
    }

    @Test
    fun `DatabaseModule openHelperFactory sets minimumSupportedVersion to 0 to preserve migrations`() {
        val factory = DatabaseModule.createOpenHelperFactory("test-passphrase".toByteArray())
        val minSupportedVersion = readMinimumSupportedVersion(factory)
        assertEquals(
            "SQLCipher mMinimumSupportedVersion must be 0 so older schemas migrate instead of being deleted",
            0,
            minSupportedVersion
        )
    }

    @Test
    fun `reproduces sqlcipher 4_5_4 1-arg factory trap where minimumSupportedVersion equals target version`() {
        val buggyDefaultFactory = SupportOpenHelperFactory("test-passphrase".toByteArray())
        val minSupportedVersion = readMinimumSupportedVersion(buggyDefaultFactory)
        assertTrue(
            "Expected sqlcipher-android 4.5.4 1-arg constructor to set mMinimumSupportedVersion == DATABASE_VERSION",
            minSupportedVersion == AppDatabase.DATABASE_VERSION
        )
    }
}
