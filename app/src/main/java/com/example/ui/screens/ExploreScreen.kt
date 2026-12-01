package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CategoryChip
import com.example.data.model.ContentSource
import com.example.data.model.MediaCategoryType
import com.example.data.model.MediaItem
import com.example.ui.components.ApiErrorOrKeyCard
import com.example.ui.components.CinedorPosterImage
import com.example.ui.components.EmptyLibraryCard
import com.example.ui.components.PosterCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShimmerPosterRow
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinedorEmerald
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorMagenta
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.CinedorTintedSurface
import com.example.ui.theme.CinedorViolet
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ExploreUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ChartTabSpec(
    val key: String,
    val label: String
)

private val RankedChartTabs = listOf(
    ChartTabSpec("movies", "Movie"),
    ChartTabSpec("tv", "Series"),
    ChartTabSpec("anime", "Anime"),
    ChartTabSpec("drama", "Drama")
)

private val RankOneBadgeColor = Color(0xFFF6C453)
private val RankTwoBadgeColor = Color(0xFFCFD8E6)
private val RankThreeBadgeColor = Color(0xFFE69156)
private val HotFlameColor = Color(0xFFFF7A30)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    state: ExploreUiState,
    recentSearches: List<String>,
    onQueryChanged: (String) -> Unit,
    onExecuteSearch: (String?) -> Unit,
    onClearRecentSearches: () -> Unit,
    onResetSearchHub: () -> Unit,
    onBackToHome: () -> Unit,
    onSelectPlatform: (String?, String) -> Unit,
    onSelectCategoryChip: (CategoryChip) -> Unit,
    onSelectCategoryGroup: (String) -> Unit = {},
    onSelectResultSourceFilter: (ContentSource) -> Unit = {},
    onUpdateFilter: (category: String?, genre: String?, year: String?) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMedia: (MediaItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isShowingResults = state.hasSubmittedSearch ||
        state.selectedPlatform != null ||
        state.selectedCategoryChip != null ||
        state.customSectionActive ||
        state.selectedGenre != "All" ||
        state.selectedYear != "All"

    // Rotating search hint populated from live hot searches / charts
    val hintPool = remember(state.hotSearches, state.rankedCharts) {
        val hot = state.hotSearches.filter { it.isNotBlank() }.take(8)
        val chartTitles = state.rankedCharts["movies"].orEmpty().map { it.title }.take(6)
        (hot + chartTitles).distinct().ifEmpty {
            listOf("Naruto: Shippuden", "Solo Leveling", "Squid Game", "Avengers")
        }
    }
    var hintIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(hintPool) {
        while (true) {
            delay(3600)
            hintIndex = (hintIndex + 1) % hintPool.size
        }
    }
    val activeHint = hintPool.getOrElse(hintIndex) { "Search movies, series..." }

    // Zero-permission Android system voice search
    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                focusManager.clearFocus()
                onExecuteSearch(spoken)
            }
        }
    }

    var expandRecent by remember { mutableStateOf(false) }
    var selectedChartIndex by remember { mutableIntStateOf(0) }
    val chartRowState = rememberLazyListState()
    val trendingChips = remember(state.hotSearches, state.rankedCharts) {
        state.hotSearches.ifEmpty {
            state.rankedCharts["movies"].orEmpty().map { it.title }.take(6)
        }
    }

    val firstVisibleChartIndex by remember {
        derivedStateOf { chartRowState.firstVisibleItemIndex }
    }
    LaunchedEffect(firstVisibleChartIndex) {
        if (firstVisibleChartIndex in RankedChartTabs.indices) {
            selectedChartIndex = firstVisibleChartIndex
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .testTag("explore_screen")
    ) {
        // 1. Screenshot-Style Top Search Bar Row: [<]  [ Search icon | Input | "Search" ]  [Mic]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    if (isShowingResults || state.query.isNotBlank()) {
                        onResetSearchHub()
                    } else {
                        onBackToHome()
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("search_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Sleek Frosted Glass Capsule Search Pill with integrated Solar-Amber "Search" button
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(ObsidianCard)
                    .border(
                        0.9.dp,
                        Color.White.copy(alpha = 0.14f),
                        androidx.compose.foundation.shape.CircleShape
                    )
                    .padding(start = 14.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = CinedorPink,
                    modifier = Modifier.size(19.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (state.query.isEmpty()) {
                        Text(
                            text = activeHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = state.query,
                        onValueChange = onQueryChanged,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(CinedorPink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                onExecuteSearch(state.query.ifBlank { activeHint })
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input")
                    )
                }

                if (state.query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChanged("") },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Brush.horizontalGradient(CinedorGradientColors))
                        .clickable {
                            focusManager.clearFocus()
                            onExecuteSearch(state.query.ifBlank { activeHint })
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                        .testTag("explore_search_action"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp
                        ),
                        color = ObsidianBackground
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a movie or series name")
                    }
                    runCatching { voiceSearchLauncher.launch(intent) }.onFailure {
                        Toast.makeText(context, "Voice search not available on this device", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(ObsidianCard)
                    .border(
                        0.8.dp,
                        Color.White.copy(alpha = 0.12f),
                        androidx.compose.foundation.shape.CircleShape
                    )
                    .testTag("search_voice_button")
            ) {
                Icon(
                    imageVector = CinedorIcons.Mic,
                    contentDescription = "Voice search",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 2. Scrollable Body
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            // Live autocomplete dropdown: matching Movies & Series + highlighted Title Suggestions
            val showLiveSuggestions = state.query.isNotBlank() && !state.hasSubmittedSearch &&
                (state.suggestedMovies.isNotEmpty() || state.suggestions.isNotEmpty() || state.isSuggestLoading)
            if (showLiveSuggestions) {
                item(key = "search_suggestions") {
                    val trimmedQ = state.query.trim()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .border(1.dp, ObsidianBorder.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                            .testTag("explore_live_suggestions")
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            // 1. Direct Movie & Series Suggestions (poster + metadata, tap to open directly)
                            if (state.suggestedMovies.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Movies & Series",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        ),
                                        color = TextSecondary
                                    )
                                    if (state.isSuggestLoading) {
                                        CircularProgressIndicator(
                                            color = CinedorEmerald,
                                            strokeWidth = 1.6.dp,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                state.suggestedMovies.take(5).forEachIndexed { idx, movie ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                focusManager.clearFocus()
                                                onOpenMedia(movie)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CinedorPosterImage(
                                            primaryUrl = movie.posterUrl,
                                            fallbackUrl = movie.backdropUrl,
                                            title = movie.title,
                                            targetWidthPx = 120,
                                            targetHeightPx = 170,
                                            showTitleOnError = false,
                                            modifier = Modifier
                                                .size(width = 40.dp, height = 56.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = highlightSearchMatch(movie.title, trimmedQ),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 14.sp
                                                ),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            val metaText = buildList {
                                                add(movie.mediaType.label)
                                                if (movie.year.isNotBlank()) add(movie.year)
                                                if (movie.rating.isNotBlank()) add("★ ${movie.rating}")
                                                val lang = com.example.ui.components.formatShortPosterBadge(movie.languageBadge)
                                                if (lang.isNotBlank()) add(lang)
                                            }.joinToString(" • ")
                                            Text(
                                                text = metaText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Open ${movie.title}",
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (idx < state.suggestedMovies.take(5).lastIndex) {
                                        HorizontalDivider(
                                            color = ObsidianBorder.copy(alpha = 0.35f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                    }
                                }
                            }

                            // 2. Movie Name / Keyword Autocomplete Suggestions (tap to run search)
                            val movieTitleSet = remember(state.suggestedMovies) {
                                state.suggestedMovies.take(5).map { it.title.lowercase().trim() }.toSet()
                            }
                            val nameSuggestions = remember(state.suggestions, movieTitleSet) {
                                val distinctNames = state.suggestions.filterNot { it.lowercase().trim() in movieTitleSet }
                                if (distinctNames.isNotEmpty()) distinctNames.take(6) else state.suggestions.take(5)
                            }
                            if (nameSuggestions.isNotEmpty()) {
                                if (state.suggestedMovies.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = ObsidianBorder.copy(alpha = 0.65f),
                                        thickness = 0.7.dp,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                                nameSuggestions.forEach { suggestion ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                focusManager.clearFocus()
                                                onExecuteSearch(suggestion)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = CinedorEmerald.copy(alpha = 0.85f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = highlightSearchMatch(suggestion, trimmedQ),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            } else if (state.isSuggestLoading && state.suggestedMovies.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = CinedorEmerald,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Finding movies for \"$trimmedQ\"...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isShowingResults) {
                // A. "Recent" Searches with Clear button + collapsible FlowRow chips
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_searches_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Recent",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.5.sp
                                    ),
                                    color = TextPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onClearRecentSearches)
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                        .testTag("clear_recent_searches_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = CinedorIcons.DeleteOutline,
                                        contentDescription = "Clear recent searches",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val visibleRecents = if (expandRecent || recentSearches.size <= 6) {
                                recentSearches
                            } else {
                                recentSearches.take(6)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                visibleRecents.forEach { term ->
                                    SearchTagChip(
                                        text = term,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onExecuteSearch(term)
                                        }
                                    )
                                }
                                if (recentSearches.size > 6) {
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ObsidianCard)
                                            .clickable { expandRecent = !expandRecent }
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (expandRecent) {
                                                Icons.Rounded.KeyboardArrowUp
                                            } else {
                                                Icons.Rounded.KeyboardArrowDown
                                            },
                                            contentDescription = if (expandRecent) "Collapse recent" else "Expand recent",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // B. "🔥 Everyone is searching" Section
                if (trendingChips.isNotEmpty()) {
                    item(key = "everyone_searching_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = CinedorIcons.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = HotFlameColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Everyone is searching",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.5.sp
                                    ),
                                    color = TextPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                trendingChips.take(8).forEach { hot ->
                                    SearchTagChip(
                                        text = hot,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onExecuteSearch(hot)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // C. Top Ranked Category Tabs + Side-by-Side Peeking Ranked Chart Cards
                item(key = "ranked_charts_tabs") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.Leaderboard,
                            contentDescription = "Top charts",
                            tint = RankOneBadgeColor,
                            modifier = Modifier.size(20.dp)
                        )
                        RankedChartTabs.forEachIndexed { idx, tab ->
                            val selected = selectedChartIndex == idx
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable {
                                        selectedChartIndex = idx
                                        scope.launch {
                                            chartRowState.animateScrollToItem(idx)
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                                    .testTag("chart_tab_${tab.key}")
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        fontSize = if (selected) 16.sp else 15.sp
                                    ),
                                    color = if (selected) TextPrimary else TextSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 34.dp else 0.dp)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (selected) Brush.horizontalGradient(CinedorGradientColors)
                                            else SolidColor(Color.Transparent)
                                        )
                                )
                            }
                        }
                    }
                }

                item(key = "ranked_charts_carousel") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cardWidth: Dp = (maxWidth - 46.dp).coerceIn(280.dp, 400.dp)
                        val fallbackItems = (state.itemsState as? UiState.Success)?.data.orEmpty()

                        LazyRow(
                            state = chartRowState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(RankedChartTabs, key = { _, t -> t.key }) { _, tab ->
                                val chartList = state.rankedCharts[tab.key].orEmpty()
                                    .ifEmpty { if (tab.key == "movies") fallbackItems.take(10) else emptyList() }
                                RankedChartCard(
                                    items = chartList,
                                    isLoading = chartList.isEmpty() && state.itemsState is UiState.Loading,
                                    onOpenMedia = onOpenMedia,
                                    modifier = Modifier.width(cardWidth)
                                )
                            }
                        }
                    }
                }

                // D. OTT Hubs & Discover Filters (All existing Explore capabilities preserved!)
                item(key = "ott_platforms") {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeaderRow(title = "OTT Hubs")
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.filterOptions.platforms) { (key, label) ->
                            val selected = state.selectedPlatform == key
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) onSelectPlatform(null, "All") else onSelectPlatform(key, label)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinemaGold,
                                    selectedLabelColor = ObsidianBackground,
                                    containerColor = ObsidianCard,
                                    labelColor = TextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = CinemaGold
                                ),
                                modifier = Modifier.testTag("platform_chip_$key")
                            )
                        }
                    }
                }

                if (state.categories.isNotEmpty()) {
                    item(key = "api_categories") {
                        val categoryGroups = remember(state.categories) {
                            val groups = state.categories.map { it.group.ifBlank { "Explore" } }.distinct()
                            listOf("All") + groups
                        }
                        val visibleChips = remember(state.categories, state.selectedCategoryGroup) {
                            if (state.selectedCategoryGroup == "All") {
                                state.categories
                            } else {
                                state.categories.filter {
                                    it.group.ifBlank { "Explore" }.equals(state.selectedCategoryGroup, ignoreCase = true)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        SectionHeaderRow(title = "Categories & Collections")
                        Spacer(modifier = Modifier.height(8.dp))
                        if (categoryGroups.size > 2) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(categoryGroups) { group ->
                                    val isGroupSelected = state.selectedCategoryGroup.equals(group, ignoreCase = true)
                                    FilterChip(
                                        selected = isGroupSelected,
                                        onClick = { onSelectCategoryGroup(group) },
                                        label = {
                                            Text(
                                                text = group,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CinedorTintedSurface,
                                            selectedLabelColor = CinedorPink,
                                            containerColor = ObsidianCard,
                                            labelColor = TextSecondary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isGroupSelected,
                                            borderColor = ObsidianBorder,
                                            selectedBorderColor = CinedorMagenta
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleChips, key = { it.id }) { chip ->
                                val selected = state.selectedCategoryChip?.id == chip.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CinedorTintedSurface else ObsidianSurface,
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            if (selected) CinedorMagenta else ObsidianBorder,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectCategoryChip(chip) }
                                ) {
                                    Text(
                                        text = chip.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) CinedorPink else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "browse_by_genre_year") {
                    Spacer(modifier = Modifier.height(14.dp))
                    SectionHeaderRow(title = "Browse by Genre & Year")
                    Spacer(modifier = Modifier.height(8.dp))
                    val genres = listOf("All") + state.filterOptions.genres
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(genres) { genre ->
                            val selected = state.selectedGenre.equals(genre, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateFilter(null, genre, null) },
                                label = { Text(genre, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinedorTintedSurface,
                                    selectedLabelColor = CinedorPink,
                                    containerColor = ObsidianSurface,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = CinedorMagenta
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val years = listOf("All") + state.filterOptions.years
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(years) { year ->
                            val selected = state.selectedYear == year
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateFilter(null, null, year) },
                                label = { Text(year, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinedorTintedSurface,
                                    selectedLabelColor = CinedorPink,
                                    containerColor = ObsidianSurface,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = CinedorMagenta
                                )
                            )
                        }
                    }
                }
            } else {
                // Active Search / Filter Results View
                item(key = "active_results_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.activeCatalogTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianCard,
                            modifier = Modifier
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(999.dp))
                                .clickable(onClick = onResetSearchHub)
                                .testTag("reset_search_results_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = CinedorMagenta,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Back to Charts",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CinedorMagenta
                                )
                            }
                        }
                    }
                }

                when (val itemsState = state.itemsState) {
                    is UiState.Loading -> {
                        item(key = "explore_shimmer") {
                            ShimmerPosterRow()
                            Spacer(modifier = Modifier.height(14.dp))
                            ShimmerPosterRow()
                        }
                    }

                    is UiState.Error -> {
                        item(key = "explore_error") {
                            ApiErrorOrKeyCard(
                                message = itemsState.message,
                                isApiKeyMissing = itemsState.isApiKeyMissing,
                                onRetry = onRetry
                            )
                        }
                    }

                    is UiState.Success -> {
                        val allList = itemsState.data
                        val mbCount = allList.count { !it.source.equals("movielinkbd", ignoreCase = true) }
                        val mlbdCount = allList.count { it.source.equals("movielinkbd", ignoreCase = true) }
                        val filteredList = when (state.resultSourceFilter) {
                            ContentSource.ALL -> allList
                            ContentSource.MOVIEBOX -> allList.filter { !it.source.equals("movielinkbd", ignoreCase = true) }
                            ContentSource.MOVIELINKBD -> allList.filter { it.source.equals("movielinkbd", ignoreCase = true) }
                        }

                        if (allList.isNotEmpty()) {
                            item(key = "results_source_filter_bar") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val filterSpecs = listOf(
                                        Triple(ContentSource.ALL, "All (${allList.size})", "source_filter_all"),
                                        Triple(ContentSource.MOVIEBOX, "Server 1 ($mbCount)", "source_filter_moviebox"),
                                        Triple(ContentSource.MOVIELINKBD, "Server 2 ($mlbdCount)", "source_filter_movielinkbd")
                                    )
                                    items(filterSpecs) { (src, label, tag) ->
                                        val selected = state.resultSourceFilter == src
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSelectResultSourceFilter(src) },
                                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (src == ContentSource.MOVIELINKBD) {
                                                    CinedorViolet.copy(alpha = 0.28f)
                                                } else {
                                                    CinedorTintedSurface
                                                },
                                                selectedLabelColor = if (src == ContentSource.MOVIELINKBD) {
                                                    Color.White
                                                } else {
                                                    CinedorPink
                                                },
                                                containerColor = ObsidianCard,
                                                labelColor = TextSecondary
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = ObsidianBorder,
                                                selectedBorderColor = if (src == ContentSource.MOVIELINKBD) CinedorViolet else CinedorMagenta
                                            ),
                                            modifier = Modifier.testTag(tag)
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredList.isEmpty()) {
                            item(key = "explore_empty") {
                                EmptyLibraryCard(
                                    icon = Icons.Rounded.Search,
                                    title = if (allList.isNotEmpty() && state.resultSourceFilter != ContentSource.ALL) {
                                        "No ${state.resultSourceFilter.label} results"
                                    } else {
                                        "No titles matched"
                                    },
                                    subtitle = if (allList.isNotEmpty() && state.resultSourceFilter != ContentSource.ALL) {
                                        "Tap \"All (${allList.size})\" above to view results from all servers."
                                    } else {
                                        "Try another keyword or tap Back to Charts to explore trending titles."
                                    }
                                )
                            }
                        } else {
                            items(filteredList.chunked(3)) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        PosterCard(
                                            item = item,
                                            onClick = { onOpenMedia(item) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            if (state.canLoadMore) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Button(
                                            onClick = onLoadMore,
                                            enabled = !state.isLoadingMore,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = ObsidianCard),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                                        ) {
                                            if (state.isLoadingMore) {
                                                CircularProgressIndicator(
                                                    color = CinedorMagenta,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Loading…", color = TextPrimary)
                                            } else {
                                                Text("Load More Titles", color = TextPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTagChip(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = ObsidianCard,
        modifier = Modifier
            .border(
                0.8.dp,
                Color.White.copy(alpha = 0.11f),
                androidx.compose.foundation.shape.CircleShape
            )
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            ),
            color = TextPrimary.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun RankedChartCard(
    items: List<MediaItem>,
    isLoading: Boolean,
    onOpenMedia: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = modifier.border(
            width = 0.9.dp,
            brush = Brush.verticalGradient(
                listOf(
                    CinedorMagenta.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.04f)
                )
            ),
            shape = RoundedCornerShape(20.dp)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianCard.copy(alpha = 0.72f),
                            ObsidianSurface
                        )
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading || items.isEmpty()) {
                repeat(5) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 58.dp, height = 80.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianSurfaceVariant)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianSurfaceVariant)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianSurfaceVariant.copy(alpha = 0.7f))
                            )
                        }
                    }
                }
            } else {
                items.take(10).forEachIndexed { index, item ->
                    RankedChartItemRow(
                        rank = index + 1,
                        item = item,
                        onClick = { onOpenMedia(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RankedChartItemRow(
    rank: Int,
    item: MediaItem,
    onClick: () -> Unit
) {
    val rankBg = when (rank) {
        1 -> RankOneBadgeColor
        2 -> RankTwoBadgeColor
        3 -> RankThreeBadgeColor
        else -> Color(0xCC1E2634)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Poster with top-left colored Rank Badge + bottom subtle language/quality label
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 82.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianSurfaceVariant)
        ) {
            CinedorPosterImage(
                primaryUrl = item.posterUrl,
                fallbackUrl = item.backdropUrl,
                title = item.title,
                targetWidthPx = 180,
                targetHeightPx = 250,
                showTitleOnError = false,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom subtle dark vignette for badge readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                    )
            )

            // Rank Corner Badge (Gold, Silver, Bronze podium, Slate 4+)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                    .background(rankBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    ),
                    color = if (rank <= 3) ObsidianBackground else Color.White
                )
            }

            val bottomTag = item.languageBadge.ifBlank { item.qualityBadge }
            if (bottomTag.isNotBlank()) {
                Text(
                    text = bottomTag,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    ),
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (item.mediaType == MediaCategoryType.MOVIE) {
                        CinedorIcons.Movie
                    } else {
                        CinedorIcons.LiveTv
                    },
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(13.dp)
                )

                val ratingVal = item.rating.trim()
                if (ratingVal.isNotBlank() && ratingVal != "0" && ratingVal != "0.0") {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = ratingVal,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CinemaGold
                    )
                }

                val metaParts = buildList {
                    if (item.year.isNotBlank()) add(item.year)
                    if (item.country.isNotBlank()) add(item.country.substringBefore(","))
                    item.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                if (metaParts.isNotEmpty()) {
                    val prefix = if (ratingVal.isNotBlank() && ratingVal != "0" && ratingVal != "0.0") "| " else ""
                    Text(
                        text = prefix + metaParts.joinToString(" | "),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun highlightSearchMatch(text: String, query: String) = buildAnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    val idx = text.indexOf(cleanQuery, ignoreCase = true)
    if (idx < 0) {
        append(text)
        return@buildAnnotatedString
    }
    append(text.substring(0, idx))
    withStyle(SpanStyle(color = CinedorEmerald, fontWeight = FontWeight.Bold)) {
        append(text.substring(idx, idx + cleanQuery.length))
    }
    append(text.substring(idx + cleanQuery.length))
}
