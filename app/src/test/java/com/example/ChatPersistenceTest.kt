package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.DevoraDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatPersistenceTest {

    private lateinit var db: DevoraDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, DevoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `updating session summary preserves user and AI messages`() = runTest {
        val dao = db.chatDao()
        val sessionId = "session-1"

        dao.insertSession(
            ChatSessionEntity(
                id = sessionId,
                title = "Hello Devora",
                mode = "GENERAL",
                preview = "Hello Devora",
                messageCount = 0,
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )

        dao.upsertMessage(
            ChatMessageEntity(
                id = "msg-user-1",
                sessionId = sessionId,
                role = "user",
                text = "Hello Devora!",
                timestamp = 1001L
            )
        )
        dao.updateSessionSummary(sessionId, "Hello Devora!", 1, 1001L)

        dao.upsertMessage(
            ChatMessageEntity(
                id = "msg-ai-1",
                sessionId = sessionId,
                role = "model",
                text = "Hi! How can I help you today?",
                modelUsed = "Gemini 4 Hydrogen",
                timestamp = 1002L
            )
        )
        dao.updateSessionSummary(sessionId, "Hi! How can I help you today?", 2, 1002L)

        val messages = dao.getMessagesOnce(sessionId)
        assertEquals(2, messages.size)
        assertEquals("user", messages[0].role)
        assertEquals("Hello Devora!", messages[0].text)
        assertEquals("model", messages[1].role)
        assertEquals("Hi! How can I help you today?", messages[1].text)
    }

    @Test
    fun `explicit deleteSession removes messages via cascade`() = runTest {
        val dao = db.chatDao()
        val sessionId = "session-2"

        dao.insertSession(ChatSessionEntity(id = sessionId, title = "Delete test"))
        dao.upsertMessage(
            ChatMessageEntity(
                id = "m1",
                sessionId = sessionId,
                role = "user",
                text = "Temp message",
                timestamp = 100L
            )
        )
        assertEquals(1, dao.getMessagesOnce(sessionId).size)

        dao.deleteSession(sessionId)
        assertEquals(0, dao.getMessagesOnce(sessionId).size)
    }
}
