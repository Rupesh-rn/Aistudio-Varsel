package com.varsel.expensetracker.di

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.varsel.expensetracker.data.local.AppDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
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
    fun `sqlcipher 4_22_0 1-arg factory defaults minimumSupportedVersion to 0`() {
        val defaultFactory = SupportOpenHelperFactory("test-passphrase".toByteArray())
        val minSupportedVersion = readMinimumSupportedVersion(defaultFactory)
        assertEquals(
            "Expected sqlcipher-android 4.22.0 1-arg constructor to default mMinimumSupportedVersion to 0",
            0,
            minSupportedVersion
        )
    }
}
