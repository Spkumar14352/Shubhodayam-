@file:OptIn(ExperimentalFoundationApi::class)

package com.example.utilities

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Language
import com.example.i18n.Translations
import com.example.screens.SubScreenHeader
import com.example.ui.theme.muhurthamColors
import com.example.utilities.tools.BmiScreen
import com.example.utilities.tools.ChitScreen
import com.example.utilities.tools.EmiScreen
import com.example.utilities.tools.EpfScreen
import com.example.utilities.tools.GstScreen
import com.example.utilities.tools.LoanPrepaymentScreen
import com.example.utilities.tools.NumberWordsScreen
import com.example.utilities.tools.PercentageScreen
import com.example.utilities.tools.PpfScreen
import com.example.utilities.tools.SsyScreen
import com.example.utilities.tools.UnitConverterScreen
import com.example.utilities.tools.VaddiScreen
import com.example.utilities.ui.t

@Composable
fun UtilitiesScreen(language: Language, onBack: () -> Unit, initialToolId: String? = null) {
    val vm: UtilitiesViewModel = viewModel()
    val state by vm.state.collectAsState()
    var openId by rememberSaveable { mutableStateOf(initialToolId) }
    val isTelugu = language == Language.TELUGU

    fun open(id: String) {
        vm.opened(id)
        openId = id
    }

    // Old ids (e.g. "emi_planner") resolve to the merged tool.
    val openTool = openId?.let(ToolRegistry::resolve)
    if (openTool != null) {
        ToolHost(openTool, language) { openId = null }
        return
    }

    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("utilities_screen")
    ) {
        SubScreenHeader(
            title = Translations.tr("menu_utilities", language),
            subtitle = if (isTelugu) "Utilities & Calculators" else "కాలిక్యులేటర్లు & ఉపయోగాలు",
            leadingIcon = Icons.Default.Calculate,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Rounded search bar
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { vm.setQuery("") }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = language.t("తొలగించు", "Clear"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else null,
                    placeholder = {
                        Text(
                            text = language.t(
                                "ఉపకరణం లేదా కాలిక్యులేటర్ వెతకండి...",
                                "Search a tool or calculator..."
                            ),
                            fontSize = 14.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("utilities_search")
                )
            }

            if (state.query.isBlank()) {
                if (state.recents.isNotEmpty()) {
                    item {
                        RecentToolsCarousel(
                            title = language.t("ఇటీవల ఉపయోగించినవి", "Recently Used"),
                            tools = state.recents,
                            language = language,
                            onOpen = ::open
                        )
                    }
                }
                val favorites = ToolRegistry.tools.filter { it.id in state.favorites }
                if (favorites.isNotEmpty()) {
                    item {
                        RecentToolsCarousel(
                            title = language.t("ఇష్టమైనవి", "Favorites"),
                            tools = favorites,
                            language = language,
                            onOpen = ::open
                        )
                    }
                }

                // Stacked bilingual category filter pills
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isTelugu) "వర్గాలు / Categories" else "Categories / వర్గాలు",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val tabs = listOf<ToolCategory?>(null) + ToolCategory.entries
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tabs, key = { it?.name ?: "ALL" }) { category ->
                                val selected = category == state.category
                                val teLabel = category?.te ?: "అన్నీ"
                                val enLabel = category?.en ?: "All"
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { vm.setCategory(category) }
                                        .testTag("utilities_tab_${category?.name ?: "ALL"}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (isTelugu) teLabel else enLabel,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isTelugu) enLabel else teLabel,
                                            fontSize = 10.sp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.visibleTools.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = if (state.query.isNotBlank()) {
                                language.t("ఏ ఉపకరణమూ దొరకలేదు.", "No tools match your search.")
                            } else {
                                language.t("ఈ విభాగంలో మరిన్ని ఉపకరణాలు త్వరలో.", "More tools in this section are coming soon.")
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp)
                        )
                    }
                }
            }

            items(state.visibleTools, key = { it.id }) { tool ->
                ToolCardItem(
                    tool = tool,
                    language = language,
                    isFavorite = tool.id in state.favorites,
                    onOpen = { open(tool.id) },
                    onToggleFavorite = { vm.toggleFavorite(tool.id) }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun toolBadgeColors(tool: UtilityTool): Pair<Color, Color> {
    val isDark = MaterialTheme.muhurthamColors.isDark
    return when (tool.id) {
        "emi", "loan_prepayment" -> if (isDark) Color(0xFF15364A) to Color(0xFF7CC8F8) else Color(0xFFE4F2FC) to Color(0xFF1565C0)
        "gst", "ppf", "ssy", "epf" -> if (isDark) Color(0xFF3A2D12) to Color(0xFFF6C65B) else Color(0xFFFFF3DA) to Color(0xFFC27803)
        "vaddi", "chit" -> if (isDark) Color(0xFF3E1D24) to Color(0xFFFF9AA2) else Color(0xFFFDECEF) to Color(0xFFC6284F)
        "percentage", "number_words" -> if (isDark) Color(0xFF2B2145) to Color(0xFFC4B5FD) else Color(0xFFF1EBFE) to Color(0xFF5B21B6)
        "bmi" -> if (isDark) Color(0xFF15382B) to Color(0xFF7BE8B3) else Color(0xFFE6F6EE) to Color(0xFF1B7A4B)
        else -> if (isDark) Color(0xFF133A38) to Color(0xFF8CE6D5) else Color(0xFFE5F4F2) to Color(0xFF0F5E59)
    }
}

@Composable
private fun RecentToolsCarousel(
    title: String,
    tools: List<UtilityTool>,
    language: Language,
    onOpen: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tools, key = { it.id }) { tool ->
                val (bg, tint) = toolBadgeColors(tool)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpen(tool.id) }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tool.icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = tool.name(language),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolCardItem(
    tool: UtilityTool,
    language: Language,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    val muhurtham = MaterialTheme.muhurthamColors
    val (iconBg, iconTint) = toolBadgeColors(tool)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onToggleFavorite)
            .testTag("tool_card_${tool.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.name(language),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val secondaryTitle = tool.name(if (isTelugu) Language.ENGLISH else Language.TELUGU)
                if (secondaryTitle != tool.name(language)) {
                    Text(
                        text = secondaryTitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tool.description(language),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("tool_star_${tool.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = language.t("ఇష్టమైనవి", "Favorite"),
                    tint = if (isFavorite) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Opens one tool's screen. */
@Composable
fun ToolHost(tool: UtilityTool, language: Language, onBack: () -> Unit) {
    val title = tool.name(language)
    when (tool.id) {
        "emi" -> EmiScreen(language, title, onBack)
        "gst" -> GstScreen(language, title, onBack)
        "percentage" -> PercentageScreen(language, title, onBack)
        "vaddi" -> VaddiScreen(language, title, onBack)
        "chit" -> ChitScreen(language, title, onBack)
        "loan_prepayment" -> LoanPrepaymentScreen(language, title, onBack)
        "ppf" -> PpfScreen(language, title, onBack)
        "ssy" -> SsyScreen(language, title, onBack)
        "epf" -> EpfScreen(language, title, onBack)
        "number_words" -> NumberWordsScreen(language, title, onBack)
        "bmi" -> BmiScreen(language, title, onBack)
        "unit_converter" -> UnitConverterScreen(language, title, onBack)
        else -> error("No screen for tool ${tool.id}")
    }
}
