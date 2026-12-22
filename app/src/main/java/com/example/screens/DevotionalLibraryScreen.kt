package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.devotional.Deity
import com.example.data.devotional.DevotionalCatalog
import com.example.data.devotional.DevotionalCategory
import com.example.data.devotional.DevotionalEntry
import com.example.data.model.Language
import com.example.data.repository.DevotionalUserState
import com.example.services.AudioTrackItem
import com.example.services.RadioPlayerState
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors

private enum class DevotionalFilterTab {
    ALL,
    FAVORITES,
    RECENT
}

/**
 * Offline-first Devotional Content Library with category chips, deity chips,
 * bilingual Telugu/English search, favorites, and recently viewed items.
 * Intentionally ad-free to preserve a calm devotional experience.
 */
@Composable
fun DevotionalLibraryScreen(
    language: Language,
    userState: DevotionalUserState,
    selectedEntryId: String?,
    playerState: RadioPlayerState,
    onSelectEntry: (String) -> Unit,
    onCloseEntry: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onReadingModeChange: (Boolean) -> Unit,
    onPlayAudio: (AudioTrackItem, List<AudioTrackItem>) -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeEntry = selectedEntryId?.let { DevotionalCatalog.getById(it) }
    if (activeEntry != null) {
        DevotionalReaderScreen(
            entry = activeEntry,
            language = language,
            isFavorite = userState.favoriteIds.contains(activeEntry.id),
            textSizeSp = userState.textSizeSp,
            readingMode = userState.readingMode,
            playerState = playerState,
            onToggleFavorite = { onToggleFavorite(activeEntry.id) },
            onTextSizeChange = onTextSizeChange,
            onReadingModeChange = onReadingModeChange,
            onSelectRelated = { relatedId -> onSelectEntry(relatedId) },
            onPlayAudio = onPlayAudio,
            onTogglePlay = onTogglePlay,
            onSeekTo = onSeekTo,
            onNextTrack = onNextTrack,
            onPreviousTrack = onPreviousTrack,
            onSetSleepTimer = onSetSleepTimer,
            onBack = onCloseEntry,
            modifier = modifier
        )
        return
    }

    BackHandler { onBack() }

    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(DevotionalFilterTab.ALL) }
    var selectedCategory by remember { mutableStateOf<DevotionalCategory?>(null) }
    var selectedDeity by remember { mutableStateOf<Deity?>(null) }

    val filteredEntries = remember(searchQuery, selectedTab, selectedCategory, selectedDeity, userState.favoriteIds, userState.recentIds) {
        DevotionalCatalog.search(
            query = searchQuery,
            category = selectedCategory,
            deity = selectedDeity,
            favoritesOnly = selectedTab == DevotionalFilterTab.FAVORITES,
            favoriteIds = userState.favoriteIds,
            recentIds = if (selectedTab == DevotionalFilterTab.RECENT) userState.recentIds else null
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("devotional_library_screen")
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("devotional_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isTelugu) "వెనుకకు" else "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTelugu) "భక్తి గ్రంథాలయం" else "Devotional Library",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isTelugu) {
                        "ఆఫ్‌లైన్ పవిత్ర శ్లోకాలు • వెర్షన్ ${DevotionalCatalog.CATALOG_VERSION}"
                    } else {
                        "Offline traditional texts • v${DevotionalCatalog.CATALOG_VERSION}"
                    },
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = muhurtham.goldSoftBg,
                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f)),
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Text(
                    text = "${DevotionalCatalog.entries.size}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = muhurtham.goldAccent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Bilingual Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp)
                .testTag("devotional_search_input"),
            placeholder = {
                Text(
                    text = if (isTelugu) "శ్లోకం, దైవం లేదా పదం వెతకండి..." else "Search sloka, deity, or keyword...",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = if (isTelugu) "వెతకండి" else "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isTelugu) "క్లియర్" else "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
        )

        // All / Favorites / Recent Mode Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedTab == DevotionalFilterTab.ALL,
                    onClick = { selectedTab = DevotionalFilterTab.ALL },
                    label = { Text(if (isTelugu) "అన్నీ" else "All", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("devotional_tab_all")
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == DevotionalFilterTab.FAVORITES,
                    onClick = { selectedTab = DevotionalFilterTab.FAVORITES },
                    label = {
                        val favCount = userState.favoriteIds.size
                        Text(
                            if (isTelugu) "ఇష్టమైనవి ($favCount)" else "Favorites ($favCount)",
                            fontSize = 12.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("devotional_tab_favorites")
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == DevotionalFilterTab.RECENT,
                    onClick = { selectedTab = DevotionalFilterTab.RECENT },
                    label = { Text(if (isTelugu) "ఇటీవలివి" else "Recent", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("devotional_tab_recent")
                )
            }
        }

        // Category Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(if (isTelugu) "అన్ని వర్గాలు" else "All Categories", fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.testTag("devotional_cat_all")
                )
            }
            items(DevotionalCategory.entries, key = { it.id }) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = {
                        selectedCategory = if (selectedCategory == category) null else category
                    },
                    label = { Text(category.label(language), fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.testTag("devotional_cat_${category.id}")
                )
            }
        }

        // Deity Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedDeity == null,
                    onClick = { selectedDeity = null },
                    label = { Text(if (isTelugu) "అన్ని దైవాలు" else "All Deities", fontSize = 11.5.sp) },
                    modifier = Modifier.testTag("devotional_deity_all")
                )
            }
            items(Deity.entries, key = { it.id }) { deity ->
                FilterChip(
                    selected = selectedDeity == deity,
                    onClick = {
                        selectedDeity = if (selectedDeity == deity) null else deity
                    },
                    label = { Text(deity.label(language), fontSize = 11.5.sp) },
                    modifier = Modifier.testTag("devotional_deity_${deity.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (selectedTab == DevotionalFilterTab.FAVORITES) Icons.Default.FavoriteBorder else Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when {
                            selectedTab == DevotionalFilterTab.FAVORITES ->
                                if (isTelugu) "ఇష్టమైన శ్లోకాలు ఇంకా లేవు.\nహృదయం గుర్తును నొక్కి సేవ్ చేయండి." else "No favorites saved yet.\nTap the heart icon on any text to bookmark it."
                            selectedTab == DevotionalFilterTab.RECENT ->
                                if (isTelugu) "ఇటీవల చదివిన శ్లోకాలు ఇంకా లేవు." else "No recently viewed texts yet."
                            else ->
                                if (isTelugu) "మీ శోధనకు సరిపోయే ఫలితాలు దొరకలేదు." else "No devotional entries match your search."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ShubhodayaSpacing.screenHorizontal,
                    end = ShubhodayaSpacing.screenHorizontal,
                    top = 4.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredEntries, key = { it.id }) { entry ->
                    DevotionalCatalogCard(
                        entry = entry,
                        language = language,
                        isFavorite = userState.favoriteIds.contains(entry.id),
                        onClick = { onSelectEntry(entry.id) },
                        onToggleFavorite = { onToggleFavorite(entry.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DevotionalCatalogCard(
    entry: DevotionalEntry,
    language: Language,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("devotional_item_${entry.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = muhurtham.goldSoftBg,
                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = entry.deity.shortBadge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = muhurtham.goldAccent
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = entry.category.label(language),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = entry.deity.label(language),
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = entry.title(language),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = entry.meaning(language),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = entry.sourceAttribution,
                    fontFamily = RobotoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("devotional_fav_${entry.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isFavorite) {
                        if (isTelugu) "ఇష్టమైనవాటి నుండి తొలగించండి" else "Remove favorite"
                    } else {
                        if (isTelugu) "ఇష్టమైనవాటిలో సేవ్ చేయండి" else "Save favorite"
                    },
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
