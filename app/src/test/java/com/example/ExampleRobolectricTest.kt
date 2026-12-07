package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CableLinkDatabase
import com.example.data.HistoryEntity
import com.example.data.HistoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: CableLinkDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CableLinkDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches CABLELINK RD`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("CABLELINK RD", appName)
    }

    @Test
    fun `history repository inserts and clears transfer records`() = runTest {
        val repo = HistoryRepository(database.historyDao())
        repo.recordTransfer(
            title = "Video_cumpleanos.mp4",
            type = "ARCHIVO",
            direction = "ENVIADO",
            sizeBytes = 850_000_000L,
            completed = true
        )
        val list = repo.historyFlow.first()
        assertEquals(1, list.size)
        assertEquals("Video_cumpleanos.mp4", list.first().title)
        assertEquals("COMPLETADO", list.first().status)

        repo.clearHistory()
        val emptyList = repo.historyFlow.first()
        assertEquals(0, emptyList.size)
    }
}
