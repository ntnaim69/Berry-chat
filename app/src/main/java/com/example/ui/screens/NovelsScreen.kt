package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NovelRepository
import com.example.model.BUILT_IN_NOVELS
import com.example.model.NOVEL_COVER_PRESETS
import com.example.model.NovelItem
import com.example.model.NovelReaderTheme
import com.example.model.novelCoverColors
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.BerryNeonBlue
import com.example.ui.theme.BerryNeonCyan
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.InkMutedBlue
import com.example.ui.theme.ObsidianNavy
import kotlinx.coroutines.launch

private val NOVEL_FILTERS = listOf("All", "Bangla", "English", "Bookmarks", "Community")
private val NOVEL_GENRES = listOf("Romance", "Mystery", "Anime", "Fantasy", "Drama", "Thriller")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelsScreen(
    myUid: String,
    myName: String,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { NovelRepository.create(context) }
    val communityNovels by repo.observeCommunityNovels().collectAsStateWithLifecycle(initialValue = emptyList())

    var bookmarks by remember { mutableStateOf(repo.loadAllBookmarks()) }
    var lastNovelId by remember { mutableStateOf(repo.getLastNovelId()) }
    var readerTheme by remember { mutableStateOf(repo.getReaderTheme()) }
    var fontSizeSp by remember { mutableFloatStateOf(repo.getReaderFontSp()) }

    var selectedFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var openNovel by remember { mutableStateOf<NovelItem?>(null) }
    var openChapterIndex by remember { mutableIntStateOf(0) }
    var showComposer by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }

    val allNovels = remember(communityNovels) { communityNovels + BUILT_IN_NOVELS }
    val filteredNovels = remember(allNovels, selectedFilter, searchQuery, bookmarks) {
        val q = searchQuery.trim().lowercase()
        allNovels.filter { novel ->
            val matchFilter = when (selectedFilter) {
                "Bangla" -> novel.language.equals("Bangla", ignoreCase = true)
                "English" -> novel.language.equals("English", ignoreCase = true)
                "Bookmarks" -> bookmarks.containsKey(novel.id)
                "Community" -> !novel.isBuiltIn
                else -> true
            }
            val matchSearch = q.isEmpty() ||
                novel.title.lowercase().contains(q) ||
                novel.author.lowercase().contains(q) ||
                novel.genre.lowercase().contains(q)
            matchFilter && matchSearch
        }
    }

    val continueNovel = remember(allNovels, lastNovelId) {
        lastNovelId?.let { id -> allNovels.firstOrNull { it.id == id } }
    }

    fun startReading(novel: NovelItem, startChapter: Int? = null) {
        val chapterIdx = (startChapter ?: bookmarks[novel.id] ?: 0)
            .coerceIn(0, (novel.chapters.size - 1).coerceAtLeast(0))
        openChapterIndex = chapterIdx
        openNovel = novel
        repo.setBookmarkChapter(novel.id, chapterIdx)
        bookmarks = bookmarks + (novel.id to chapterIdx)
        lastNovelId = novel.id
    }

    BackHandler {
        if (openNovel != null) {
            openNovel = null
        } else {
            onBack()
        }
    }

    AnimatedContent(
        targetState = openNovel,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "novelNav",
        modifier = modifier.fillMaxSize(),
    ) { activeNovel ->
        if (activeNovel != null) {
            NovelReaderView(
                novel = activeNovel,
                chapterIndex = openChapterIndex,
                myUid = myUid,
                readerTheme = readerTheme,
                fontSizeSp = fontSizeSp,
                onBack = { openNovel = null },
                onChangeChapter = { next ->
                    val clamped = next.coerceIn(0, (activeNovel.chapters.size - 1).coerceAtLeast(0))
                    openChapterIndex = clamped
                    repo.setBookmarkChapter(activeNovel.id, clamped)
                    bookmarks = bookmarks + (activeNovel.id to clamped)
                    lastNovelId = activeNovel.id
                },
                onChangeTheme = { t ->
                    readerTheme = t
                    repo.setReaderTheme(t)
                },
                onChangeFontSp = { sp ->
                    val clamped = sp.coerceIn(14f, 24f)
                    fontSizeSp = clamped
                    repo.setReaderFontSp(clamped)
                },
                onDeleteNovel = {
                    scope.launch {
                        repo.deleteNovel(activeNovel.id)
                            .onSuccess {
                                onToast("Novel deleted")
                                openNovel = null
                            }
                            .onFailure { onToast(it.message ?: "Could not delete novel.") }
                    }
                },
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0A1633), ObsidianNavy, Color(0xFF060B18)),
                        ),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("novels_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Novel Poro",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                            Text(
                                text = "Read Bangla & English stories or publish yours",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMutedBlue,
                            )
                        }
                        IconButton(
                            onClick = { showSearch = !showSearch },
                            modifier = Modifier.testTag("novels_search_toggle"),
                        ) {
                            Icon(
                                imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search novels",
                                tint = BerryNeonCyan,
                            )
                        }
                    }

                    if (showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search title, author, or genre…", color = InkMutedBlue) },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BerryNeonCyan,
                                unfocusedBorderColor = DarkBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = BerryNeonCyan,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("novels_search_input"),
                        )
                    }

                    // Filter Chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(NOVEL_FILTERS, key = { it }) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CardNavy,
                                    labelColor = InkMutedBlue,
                                    selectedContainerColor = BerryBlue,
                                    selectedLabelColor = Color.White,
                                ),
                                modifier = Modifier.testTag("novel_filter_$filter"),
                            )
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        // Continue Reading Hero Card
                        if (continueNovel != null && selectedFilter == "All" && searchQuery.isBlank()) {
                            item(key = "continue_hero") {
                                val bmChapter = (bookmarks[continueNovel.id] ?: 0) + 1
                                val colors = novelCoverColors(continueNovel.coverPreset)
                                Surface(
                                    onClick = { startReading(continueNovel) },
                                    shape = RoundedCornerShape(22.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
                                        .testTag("continue_reading_card"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Brush.linearGradient(colors))
                                            .padding(18.dp),
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoStories,
                                                    contentDescription = null,
                                                    tint = BerryNeonCyan,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "CONTINUE READING",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        letterSpacing = 0.8.sp,
                                                    ),
                                                    color = BerryNeonCyan,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = continueNovel.title,
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = Color.White,
                                            )
                                            Text(
                                                text = "Chapter $bmChapter of ${continueNovel.chapters.size} • ${continueNovel.author}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.85f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredNovels.isEmpty()) {
                            item(key = "novels_empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 56.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MenuBook,
                                        contentDescription = null,
                                        tint = InkMutedBlue,
                                        modifier = Modifier.size(48.dp),
                                    )
                                    Text(
                                        text = if (selectedFilter == "Bookmarks") "No bookmarked novels yet."
                                        else if (selectedFilter == "Community") "No community stories yet. Tap + Write to publish!"
                                        else "No matching novels found.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkMutedBlue,
                                    )
                                }
                            }
                        } else {
                            items(filteredNovels, key = { it.id }) { novel ->
                                NovelLibraryCard(
                                    novel = novel,
                                    bookmarkedChapter = bookmarks[novel.id],
                                    onClick = { startReading(novel) },
                                )
                            }
                        }
                    }
                }

                FloatingActionButton(
                    onClick = { showComposer = true },
                    containerColor = BerryBlue,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(18.dp)
                        .testTag("write_novel_fab"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Write novel")
                        Text("Write", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showComposer) {
        NovelComposerSheet(
            isBusy = isPublishing,
            onDismiss = { showComposer = false },
            onPublish = { title, genre, language, summary, preset, chTitle, chBody ->
                scope.launch {
                    isPublishing = true
                    repo.publishNovel(
                        authorUid = myUid,
                        authorName = myName,
                        title = title,
                        genre = genre,
                        language = language,
                        summary = summary,
                        coverPreset = preset,
                        chapterTitle = chTitle,
                        chapterBody = chBody,
                    ).onSuccess {
                        showComposer = false
                        onToast("Published to Novel Poro!")
                    }.onFailure {
                        onToast(it.message ?: "Could not publish story.")
                    }
                    isPublishing = false
                }
            },
        )
    }
}

@Composable
private fun NovelLibraryCard(
    novel: NovelItem,
    bookmarkedChapter: Int?,
    onClick: () -> Unit,
) {
    val coverColors = novelCoverColors(novel.coverPreset)
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        tintColor = CardNavy,
        tintAlpha = 0.78f,
        borderAlpha = 0.24f,
        elevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("novel_card_${novel.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Book Cover Thumbnail
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(coverColors))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = BerryBlue.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = novel.language,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = BerryNeonCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = novel.genre,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (bookmarkedChapter != null) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = "Bookmarked",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text = novel.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (novel.summary.isNotBlank()) {
                    Text(
                        text = novel.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMutedBlue,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${novel.author} • ${novel.chapters.size} ${if (novel.chapters.size == 1) "chapter" else "chapters"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovelReaderView(
    novel: NovelItem,
    chapterIndex: Int,
    myUid: String,
    readerTheme: NovelReaderTheme,
    fontSizeSp: Float,
    onBack: () -> Unit,
    onChangeChapter: (Int) -> Unit,
    onChangeTheme: (NovelReaderTheme) -> Unit,
    onChangeFontSp: (Float) -> Unit,
    onDeleteNovel: () -> Unit,
) {
    val chapter = novel.chapters.getOrNull(chapterIndex) ?: novel.chapters.firstOrNull()
    val scrollState = rememberScrollState()
    var showChapterSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(chapterIndex) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(readerTheme.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Reader Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(readerTheme.surface)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to library",
                    tint = readerTheme.ink,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = novel.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = readerTheme.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Ch. ${chapterIndex + 1} / ${novel.chapters.size} • ${novel.author}",
                    style = MaterialTheme.typography.labelSmall,
                    color = readerTheme.mutedInk,
                )
            }
            if (novel.chapters.size > 1) {
                IconButton(onClick = { showChapterSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.FormatListBulleted,
                        contentDescription = "Chapters",
                        tint = readerTheme.ink,
                    )
                }
            }
            if (!novel.isBuiltIn && novel.authorUid == myUid) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete novel",
                        tint = Color(0xFFEF4444),
                    )
                }
            }
        }

        // Theme + Font Size Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(readerTheme.surface.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NovelReaderTheme.entries.forEach { t ->
                    Surface(
                        onClick = { onChangeTheme(t) },
                        shape = RoundedCornerShape(50),
                        color = t.bg,
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (readerTheme == t) 2.dp else 1.dp,
                            color = if (readerTheme == t) BerryNeonBlue else readerTheme.mutedInk.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier.heightIn(min = 34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text(
                                text = t.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = t.ink,
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChangeFontSp(fontSizeSp - 1f) }) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "Smaller text", tint = readerTheme.ink)
                }
                Text(
                    text = "${fontSizeSp.toInt()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = readerTheme.ink,
                )
                IconButton(onClick = { onChangeFontSp(fontSizeSp + 1f) }) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "Larger text", tint = readerTheme.ink)
                }
            }
        }

        // Chapter Prose
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            if (chapter != null) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = readerTheme.ink,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = chapter.body,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.65f).sp,
                    ),
                    color = readerTheme.ink.copy(alpha = 0.94f),
                )
            }
            Spacer(modifier = Modifier.height(36.dp))
        }

        // Bottom Prev / Next Bar
        if (novel.chapters.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(readerTheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { onChangeChapter(chapterIndex - 1) },
                    enabled = chapterIndex > 0,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Previous")
                }
                Text(
                    text = "${chapterIndex + 1} / ${novel.chapters.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = readerTheme.mutedInk,
                )
                Button(
                    onClick = { onChangeChapter(chapterIndex + 1) },
                    enabled = chapterIndex < novel.chapters.lastIndex,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = BerryBlue),
                ) {
                    Text("Next")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showChapterSheet) {
        ModalBottomSheet(onDismissRequest = { showChapterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text("Chapters", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                novel.chapters.forEachIndexed { idx, ch ->
                    Surface(
                        onClick = {
                            showChapterSheet = false
                            onChangeChapter(idx)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (idx == chapterIndex) BerryBlue.copy(alpha = 0.16f) else Color.Transparent,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ch.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (idx == chapterIndex) FontWeight.Bold else FontWeight.Normal,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (idx == chapterIndex) {
                                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = BerryBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this story?") },
            text = { Text("This removes \"${novel.title}\" from Novel Poro for everyone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteNovel()
                    },
                ) {
                    Text("Delete", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovelComposerSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (
        title: String,
        genre: String,
        language: String,
        summary: String,
        coverPreset: String,
        chapterTitle: String,
        chapterBody: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Romance") }
    var language by remember { mutableStateOf("Bangla") }
    var summary by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf("STARLIGHT") }
    var chapterTitle by remember { mutableStateOf("অধ্যায় ১") }
    var chapterBody by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Publish a Story / Novel",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("novel_title_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Bangla", "English").forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = {
                            language = lang
                            if (chapterTitle == "অধ্যায় ১" && lang == "English") chapterTitle = "Chapter 1"
                            if (chapterTitle == "Chapter 1" && lang == "Bangla") chapterTitle = "অধ্যায় ১"
                        },
                        label = { Text(lang) },
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(NOVEL_GENRES, key = { it }) { g ->
                    FilterChip(
                        selected = genre == g,
                        onClick = { genre = g },
                        label = { Text(g) },
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(NOVEL_COVER_PRESETS, key = { it.first }) { (id, colors) ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(colors))
                            .border(
                                width = if (preset == id) 3.dp else 1.dp,
                                color = if (preset == id) BerryNeonCyan else Color.White.copy(alpha = 0.3f),
                                shape = CircleShape,
                            )
                            .clickable { preset = id },
                    )
                }
            }
            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it.take(300) },
                label = { Text("Short summary") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = chapterTitle,
                onValueChange = { chapterTitle = it.take(80) },
                label = { Text("Chapter title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = chapterBody,
                onValueChange = { chapterBody = it.take(12_000) },
                label = { Text("Write your story here…") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth().testTag("novel_body_input"),
            )
            Button(
                onClick = { onPublish(title, genre, language, summary, preset, chapterTitle, chapterBody) },
                enabled = !isBusy && title.trim().length >= 2 && chapterBody.trim().length >= 20,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("novel_publish_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Publish Story", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
