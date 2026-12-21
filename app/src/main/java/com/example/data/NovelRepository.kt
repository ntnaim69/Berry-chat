package com.example.data

import android.content.Context
import com.example.R
import com.example.model.NovelChapter
import com.example.model.NovelItem
import com.example.model.NovelReaderTheme
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class NovelRepository(
    private val db: FirebaseFirestore,
    context: Context,
) {
    private val prefs = context.getSharedPreferences("my_chat_novel_reader", Context.MODE_PRIVATE)

    companion object {
        private const val COL_NOVELS = "novels"
        private const val KEY_FONT_SP = "reader_font_sp"
        private const val KEY_THEME = "reader_theme"
        private const val KEY_BOOKMARK_PREFIX = "bm_"
        private const val KEY_LAST_NOVEL = "last_novel_id"

        fun create(context: Context): NovelRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return NovelRepository(FirebaseFirestore.getInstance(databaseId), context.applicationContext)
        }
    }

    fun observeCommunityNovels(): Flow<List<NovelItem>> = callbackFlow {
        val reg = db.collection(COL_NOVELS)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toNovelItem() }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun publishNovel(
        authorUid: String,
        authorName: String,
        title: String,
        genre: String,
        language: String,
        summary: String,
        coverPreset: String,
        chapterTitle: String,
        chapterBody: String,
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        val cleanSummary = summary.trim().take(300)
        val cleanChapterTitle = chapterTitle.trim().take(80).ifBlank { "Chapter 1" }
        val cleanBody = chapterBody.trim().take(12_000)
        if (cleanTitle.length < 2) return Result.failure(Exception("Title must be at least 2 characters."))
        if (cleanBody.length < 20) return Result.failure(Exception("Write at least 20 characters for your chapter."))
        val path = COL_NOVELS
        return try {
            val doc = db.collection(COL_NOVELS).document()
            val now = FieldValue.serverTimestamp()
            doc.set(
                mapOf(
                    "title" to cleanTitle,
                    "author" to authorName.trim().take(60).ifBlank { "My Chat Author" },
                    "authorUid" to authorUid,
                    "genre" to genre.trim().take(32).ifBlank { "Drama" },
                    "language" to if (language == "Bangla") "Bangla" else "English",
                    "summary" to cleanSummary,
                    "coverPreset" to coverPreset,
                    "chapterTitle" to cleanChapterTitle,
                    "chapterBody" to cleanBody,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            ).await()
            Result.success(doc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.CREATE, path), e))
        }
    }

    suspend fun deleteNovel(novelId: String): Result<Unit> {
        val path = "$COL_NOVELS/$novelId"
        return try {
            db.collection(COL_NOVELS).document(novelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.DELETE, path), e))
        }
    }

    fun getReaderFontSp(): Float = prefs.getFloat(KEY_FONT_SP, 17f).coerceIn(14f, 24f)
    fun setReaderFontSp(sp: Float) {
        prefs.edit().putFloat(KEY_FONT_SP, sp.coerceIn(14f, 24f)).apply()
    }

    fun getReaderTheme(): NovelReaderTheme {
        val raw = prefs.getString(KEY_THEME, NovelReaderTheme.NIGHT.name)
        return NovelReaderTheme.entries.firstOrNull { it.name == raw } ?: NovelReaderTheme.NIGHT
    }

    fun setReaderTheme(theme: NovelReaderTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
    }

    fun getBookmarkChapter(novelId: String): Int? =
        if (prefs.contains(KEY_BOOKMARK_PREFIX + novelId)) prefs.getInt(KEY_BOOKMARK_PREFIX + novelId, 0) else null

    fun setBookmarkChapter(novelId: String, chapterIndex: Int) {
        prefs.edit()
            .putInt(KEY_BOOKMARK_PREFIX + novelId, chapterIndex.coerceAtLeast(0))
            .putString(KEY_LAST_NOVEL, novelId)
            .apply()
    }

    fun getLastNovelId(): String? = prefs.getString(KEY_LAST_NOVEL, null)

    fun loadAllBookmarks(): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(KEY_BOOKMARK_PREFIX) && v is Int) {
                map[k.removePrefix(KEY_BOOKMARK_PREFIX)] = v
            }
        }
        return map
    }

    private fun DocumentSnapshot.toNovelItem(): NovelItem? {
        val title = getString("title")?.takeIf { it.isNotBlank() } ?: return null
        val chapterTitle = getString("chapterTitle").orEmpty().ifBlank { "Chapter 1" }
        val chapterBody = getString("chapterBody").orEmpty()
        return NovelItem(
            id = id,
            title = title,
            author = getString("author").orEmpty().ifBlank { "My Chat Author" },
            authorUid = getString("authorUid").orEmpty(),
            genre = getString("genre").orEmpty().ifBlank { "Drama" },
            language = getString("language").orEmpty().ifBlank { "Bangla" },
            summary = getString("summary").orEmpty(),
            coverPreset = getString("coverPreset").orEmpty().ifBlank { "STARLIGHT" },
            chapters = listOf(NovelChapter(index = 0, title = chapterTitle, body = chapterBody)),
            isBuiltIn = false,
            createdAt = getTimestamp("createdAt"),
        )
    }
}
