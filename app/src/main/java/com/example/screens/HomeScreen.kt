package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.components.DiyaGlyphIcon
import com.example.components.GlowingDiyaArt
import com.example.components.LiveStatusPill
import com.example.components.LotusGlyphIcon
import com.example.components.OrnamentalGoldFlourish
import com.example.components.ShubhodayaPrimaryCtaButton
import com.example.components.ShubhodayaSectionHeader
import com.example.components.TempleSunriseHeroArt
import com.example.components.TimingHighlightPill
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.Channel
import com.example.data.model.ChannelsData
import com.example.data.model.City
import com.example.data.model.Festival
import com.example.data.model.FestivalCalendarItem
import com.example.data.model.Language
import com.example.data.model.MediaSampleData
import com.example.data.model.MoreDestination
import com.example.data.model.NewsItem
import com.example.data.model.PanchangData
import com.example.data.model.Rasi
import com.example.data.model.RssArticle
import com.example.data.model.TabItem
import com.example.i18n.Translations
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.ShubhodayaRadius
import com.example.ui.theme.ShubhodayaSpacing
import com.example.ui.theme.muhurthamColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    language: Language,
    selectedCity: City,
    panchangData: PanchangData,
    selectedRasi: Rasi,
    onNavigateTab: (TabItem) -> Unit,
    onNavigateMore: (MoreDestination) -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onOpenNewsDetail: (NewsItem) -> Unit,
    onToggleBookmark: (String) -> Unit,
    bookmarkedIds: Set<String>,
    onOpenFestivalDetail: (Festival) -> Unit,
    onSharePanchang: () -> Unit = {},
    eclipses: List<com.example.data.eclipses.Eclipse> = emptyList(),
    liveNewsArticles: List<RssArticle> = emptyList(),
    onOpenRssArticle: (RssArticle) -> Unit = {},
    devotionalFavoriteIds: Set<String> = emptySet(),
    onToggleDevotionalFavorite: (String) -> Unit = {},
    onOpenDevotionalEntry: (String) -> Unit = {},
    poojaCompanionState: com.example.data.repository.PoojaCompanionState = com.example.data.repository.PoojaCompanionState(),
    onOpenPoojaEntry: (String, Boolean) -> Unit = { _, _ -> },
    onOpenVrathams: () -> Unit = {},
    homeDashboardConfig: com.example.data.phase4c.HomeDashboardConfig = com.example.data.phase4c.HomeDashboardConfig.default(),
    personalEvents: List<com.example.data.phase4c.PersonalEvent> = emptyList(),
    onMoveHomeSectionUp: (com.example.data.phase4c.HomeSectionId) -> Unit = {},
    onMoveHomeSectionDown: (com.example.data.phase4c.HomeSectionId) -> Unit = {},
    onToggleHomeSectionVisibility: (com.example.data.phase4c.HomeSectionId) -> Unit = {},
    onResetHomeDashboard: () -> Unit = {},
    templeUserState: com.example.data.temple.TempleUserState = com.example.data.temple.TempleUserState(),
    onOpenTemples: () -> Unit = {},
    onOpenTempleDetail: (String) -> Unit = {},
    onOpenPilgrimagePlanner: () -> Unit = {},
    templeOrigin: com.example.location.TempleDiscoveryOrigin? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val showCustomizeDialog = remember { androidx.compose.runtime.mutableStateOf(false) }
    val dailyDevotional = remember(today) {
        com.example.data.devotional.DevotionalCatalog.dailyEntryFor(today)
    }
    val upcomingFestival = remember(today, selectedCity) {
        FestivalCalendar.nextMajor(context, today, selectedCity.latitude, selectedCity.longitude)
            ?.toHomeFestival(today)
    }
    val topFallbackNews = remember { MediaSampleData.newsList.take(3) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen_scroll"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Sunrise Temple & Lotus Greeting Hero
        item {
            HomeHeroHeader(
                language = language,
                selectedCity = selectedCity,
                panchangData = panchangData
            )
        }

        // 2. Conditional Smart Greeting Suggestions (Near Festival or Morning)
        item {
            SmartGreetingSuggestionsBanner(
                language = language,
                panchangDate = panchangData.date,
                selectedCity = selectedCity,
                onOpenGreetings = { onNavigateMore(MoreDestination.GREETINGS) }
            )
        }

        // 3. Conditional Upcoming Eclipse Banner
        val now = java.time.LocalDateTime.now(com.example.data.eclipses.EclipseCalculator.IST)
        upcomingEclipseWithin(eclipses, now, com.example.data.eclipses.EclipseConstants.HOME_BANNER_DAYS)?.let { eclipse ->
            item {
                EclipseHomeBanner(
                    language = language,
                    eclipse = eclipse,
                    today = now.toLocalDate(),
                    onOpen = { onNavigateMore(MoreDestination.GRAHANAM) }
                )
            }
        }

        // 4. Today's Panchangam Card (Primary Hero Card)
        item {
            TodayPanchangCard(
                language = language,
                panchang = panchangData,
                onViewFullPanchang = { onNavigateTab(TabItem.PANCHANG) },
                onSharePanchang = onSharePanchang
            )
        }

        // 5. Customizable Optional Home Sections (Hero & Today's Panchangam always remain pinned)
        val visibleSections = homeDashboardConfig.visibleSections()
        items(visibleSections, key = { "home_sec_${it.name}" }) { sectionId ->
            when (sectionId) {
                com.example.data.phase4c.HomeSectionId.DAILY_DEVOTIONAL -> {
                    com.example.components.DailyDevotionalCard(
                        entry = dailyDevotional,
                        language = language,
                        isFavorite = devotionalFavoriteIds.contains(dailyDevotional.id),
                        onToggleFavorite = { onToggleDevotionalFavorite(dailyDevotional.id) },
                        onReadFull = { onOpenDevotionalEntry(dailyDevotional.id) },
                        onExploreLibrary = { onNavigateMore(MoreDestination.DEVOTIONAL) }
                    )
                }
                com.example.data.phase4c.HomeSectionId.POOJA_COMPANION -> {
                    val upcomingObsLabel = upcomingFestival?.let { fest ->
                        if (language == Language.TELUGU) "రాబోయేది: ${fest.nameTe}" else "Upcoming: ${fest.nameEn}"
                    }
                    com.example.components.HomePoojaCompanionCard(
                        today = today,
                        language = language,
                        companionState = poojaCompanionState,
                        onOpenPooja = onOpenPoojaEntry,
                        onOpenPoojaHub = { onNavigateMore(MoreDestination.POOJA) },
                        onOpenVrathams = onOpenVrathams,
                        upcomingObservanceLabel = upcomingObsLabel
                    )
                }
                com.example.data.phase4c.HomeSectionId.UPCOMING_FESTIVAL -> {
                    upcomingFestival?.let { festival ->
                        UpcomingFestivalCard(
                            language = language,
                            festival = festival,
                            onClickFestival = { onOpenFestivalDetail(festival) }
                        )
                    }
                }
                com.example.data.phase4c.HomeSectionId.PERSONAL_EVENTS -> {
                    com.example.components.HomePersonalEventsCard(
                        language = language,
                        events = personalEvents,
                        onOpenFamily = { onNavigateMore(MoreDestination.MY_FAMILY) },
                        modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                    )
                }
                com.example.data.phase4c.HomeSectionId.TEMPLE_DISCOVERY -> {
                    com.example.components.HomeTempleDiscoveryCard(
                        language = language,
                        selectedCity = selectedCity,
                        templeUserState = templeUserState,
                        templeOrigin = templeOrigin,
                        onOpenDirectory = onOpenTemples,
                        onOpenTemple = onOpenTempleDetail,
                        onOpenPlanner = onOpenPilgrimagePlanner
                    )
                }
                com.example.data.phase4c.HomeSectionId.LIVE_TV -> {
                    LiveNowChannelsSection(
                        language = language,
                        channels = ChannelsData.enabledChannels,
                        onSelectChannel = { channel ->
                            onSelectChannel(channel)
                            onNavigateTab(TabItem.LIVE_TV)
                        },
                        onViewAll = { onNavigateTab(TabItem.LIVE_TV) }
                    )
                }
                com.example.data.phase4c.HomeSectionId.QUICK_TOOLS -> {
                    QuickToolsRow(
                        language = language,
                        onOpenNumerology = { onNavigateMore(MoreDestination.NUMEROLOGY) },
                        onOpenHoroscope = { onNavigateMore(MoreDestination.HOROSCOPE) }
                    )
                }
                com.example.data.phase4c.HomeSectionId.NEWS -> {
                    TopNewsSection(
                        language = language,
                        liveArticles = liveNewsArticles.take(3),
                        fallbackNewsItems = topFallbackNews,
                        bookmarkedIds = bookmarkedIds,
                        onOpenNews = onOpenNewsDetail,
                        onOpenRssArticle = onOpenRssArticle,
                        onOpenNewsTab = { onNavigateTab(TabItem.NEWS) },
                        onToggleBookmark = onToggleBookmark
                    )
                }
                com.example.data.phase4c.HomeSectionId.HOROSCOPE -> {
                    YourRasiTodayCard(
                        language = language,
                        rasi = selectedRasi,
                        onViewAllRasis = { onNavigateMore(MoreDestination.HOROSCOPE) }
                    )
                }
                com.example.data.phase4c.HomeSectionId.PLANNING_FUNCTION -> {
                    PlanningFunctionCard(
                        language = language,
                        onShubhalekha = { onNavigateMore(MoreDestination.SHUBHALEKHA) },
                        onMuhurthams = { onNavigateMore(MoreDestination.MUHURTHAMS) }
                    )
                }
                com.example.data.phase4c.HomeSectionId.BABY_NAMES -> {
                    BabyNamesHomeCard(
                        language = language,
                        onOpen = { onNavigateMore(MoreDestination.BABY_NAMES) }
                    )
                }
            }
        }

        // Customize Home Dashboard Action
        item {
            androidx.compose.material3.OutlinedButton(
                onClick = { showCustomizeDialog.value = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
                    .testTag("customize_home_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (language == Language.TELUGU) "హోమ్ స్క్రీన్ అనుకూలీకరణ" else "Customize Home Dashboard"
                )
            }
        }

        // 12. Consent-gated Adaptive Banner (collapses cleanly when disabled/unavailable)
        item {
            com.example.ads.ShubhodayaAdaptiveBannerAd(
                testTag = "home_ad_banner"
            )
        }
    }

    if (showCustomizeDialog.value) {
        com.example.components.CustomizeHomeDialog(
            language = language,
            config = homeDashboardConfig,
            onMoveUp = onMoveHomeSectionUp,
            onMoveDown = onMoveHomeSectionDown,
            onToggleVisibility = onToggleHomeSectionVisibility,
            onResetDefault = onResetHomeDashboard,
            onDismiss = { showCustomizeDialog.value = false }
        )
    }
}

@Composable
private fun HomeHeroHeader(
    language: Language,
    selectedCity: City,
    panchangData: PanchangData
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .background(bgColor)
            .testTag("home_hero_banner")
    ) {
        // Right-aligned Sunrise Temple & Lotus Canvas Artwork
        TempleSunriseHeroArt(
            isDark = muhurtham.isDark,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.62f)
                .fillMaxHeight()
        )

        // Seamless horizontal gradient scrim so left greeting copy is always razor sharp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to bgColor,
                        0.44f to bgColor.copy(alpha = 0.94f),
                        0.66f to bgColor.copy(alpha = 0.28f),
                        1.0f to Color.Transparent
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .fillMaxHeight()
                .padding(start = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (isTelugu) "శుభోదయం!" else "Shubhodayam!",
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (muhurtham.isDark) muhurtham.goldAccent else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isTelugu) {
                    "భక్తి, పంచాంగం, దైనందిన జీవనానికి మీ ఆధ్యాత్మిక సహచారి."
                } else {
                    "Your spiritual companion for devotion, Panchangam & daily life."
                },
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${if (isTelugu) panchangData.samvatsaramTe else panchangData.samvatsaramEn} • ${if (isTelugu) selectedCity.nameTe else selectedCity.nameEn}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = muhurtham.goldAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayPanchangCard(
    language: Language,
    panchang: PanchangData,
    onViewFullPanchang: () -> Unit,
    onSharePanchang: () -> Unit = {}
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val formattedDateEn = remember(panchang.date) {
        panchang.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
    }
    val formattedDateTe = remember(panchang.date, panchang.vaaramTe) {
        "${panchang.vaaramTe}, ${formatTeluguDate(panchang.date)}"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .testTag("home_panchang_card"),
        shape = RoundedCornerShape(ShubhodayaRadius.xl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            else muhurtham.goldAccent.copy(alpha = 0.25f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Card Header: Calendar icon + Title + Ornamental Gold Flourish + Quick Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.goldSoftBg,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isTelugu) "నేటి పంచాంగం" else "Today's Panchangam",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isTelugu) "Today's Panchangam" else "నేటి పంచాంగం",
                            fontFamily = RobotoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OrnamentalGoldFlourish(
                        modifier = Modifier
                            .width(54.dp)
                            .height(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onSharePanchang,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("home_share_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = Translations.tr("share_on_whatsapp", language),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Date Sub-row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = if (muhurtham.isDark) MaterialTheme.colorScheme.onSurfaceVariant else muhurtham.goldAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isTelugu) formattedDateTe else formattedDateEn,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isTelugu) formattedDateEn else formattedDateTe,
                        fontFamily = RobotoFontFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            // Row 1: Telugu Masam
            PanchangDetailRow(
                leadingIcon = {
                    LotusGlyphIcon(
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                },
                labelPrimary = if (isTelugu) "తెలుగు మాసం" else "Telugu Masam",
                labelSecondary = if (isTelugu) "Telugu Masam" else "తెలుగు మాసం",
                valuePrimary = if (isTelugu) "${panchang.maasamTe} (${panchang.pakshamTe})" else "${panchang.maasamEn} (${panchang.pakshamEn})",
                valueSecondary = if (isTelugu) "${panchang.maasamEn} (${panchang.pakshamEn})" else "${panchang.maasamTe} (${panchang.pakshamTe})"
            )

            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            // Row 2: Tithi
            PanchangDetailRow(
                leadingIcon = {
                    DiyaGlyphIcon(
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                },
                labelPrimary = if (isTelugu) "తిథి" else "Tithi",
                labelSecondary = if (isTelugu) "Tithi" else "తిథి",
                valuePrimary = if (isTelugu) "${panchang.tithiTe} (${panchang.tithiEndTimeTe})" else "${panchang.tithiEn} (${panchang.tithiEndTimeEn})",
                valueSecondary = if (isTelugu) "${panchang.tithiEn} (${panchang.tithiEndTimeEn})" else "${panchang.tithiTe} (${panchang.tithiEndTimeTe})"
            )

            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            // Row 3: Nakshatra
            PanchangDetailRow(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                },
                labelPrimary = if (isTelugu) "నక్షత్రం" else "Nakshatra",
                labelSecondary = if (isTelugu) "Nakshatra" else "నక్షత్రం",
                valuePrimary = if (isTelugu) "${panchang.nakshatramTe} (${panchang.nakshatraEndTimeTe})" else "${panchang.nakshatramEn} (${panchang.nakshatraEndTimeEn})",
                valueSecondary = if (isTelugu) "${panchang.nakshatramEn} (${panchang.nakshatraEndTimeEn})" else "${panchang.nakshatramTe} (${panchang.nakshatraEndTimeTe})"
            )

            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            // Sunrise & Sunset Split Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SunTimingCell(
                    icon = Icons.Default.WbSunny,
                    labelPrimary = if (isTelugu) "సూర్యోదయం" else "Sunrise",
                    labelSecondary = if (isTelugu) "Sunrise" else "సూర్యోదయం",
                    time = panchang.sunrise,
                    tint = muhurtham.goldAccent,
                    modifier = Modifier.weight(1f)
                )

                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp),
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )

                SunTimingCell(
                    icon = Icons.Default.WbTwilight,
                    labelPrimary = if (isTelugu) "సూర్యాస్తమయం" else "Sunset",
                    labelSecondary = if (isTelugu) "Sunset" else "సూర్యాస్తమయం",
                    time = panchang.sunset,
                    tint = muhurtham.goldAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Green Auspicious Pill: Abhijit Muhurtham
            TimingHighlightPill(
                titlePrimary = if (isTelugu) "అభిజిత్ ముహూర్తం" else "Abhijit Muhurtham",
                titleSecondary = if (isTelugu) "Abhijit Muhurtham" else "అభిజిత్ ముహూర్తం",
                timeText = panchang.abhijitMuhurtham,
                isAuspicious = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Red Inauspicious Pill: Rahu Kalam
            TimingHighlightPill(
                titlePrimary = (if (isTelugu) "రాహు కాలం" else "Rahu Kalam") + if (panchang.isInsideRahuKalam) " •" else "",
                titleSecondary = if (isTelugu) "Rahu Kalam" else "రాహు కాలం",
                timeText = panchang.rahuKalam,
                isAuspicious = false
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Full-Width Primary CTA: View Full Panchangam
            ShubhodayaPrimaryCtaButton(
                primaryLabel = if (isTelugu) "పూర్తి పంచాంగం చూడండి" else "View Full Panchangam",
                secondaryLabel = if (isTelugu) "View Full Panchangam" else "పూర్తి పంచాంగం చూడండి",
                leadingIcon = Icons.Default.CalendarMonth,
                showTrailingChevron = true,
                onClick = onViewFullPanchang,
                modifier = Modifier.testTag("home_view_full_panchang_btn")
            )
        }
    }
}

@Composable
private fun PanchangDetailRow(
    leadingIcon: @Composable () -> Unit,
    labelPrimary: String,
    labelSecondary: String,
    valuePrimary: String,
    valueSecondary: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            leadingIcon()
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(0.36f)) {
            Text(
                text = labelPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = labelSecondary,
                fontFamily = RobotoFontFamily,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        VerticalDivider(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            thickness = 0.8.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )
        Column(modifier = Modifier.weight(0.64f)) {
            Text(
                text = valuePrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueSecondary,
                fontFamily = RobotoFontFamily,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SunTimingCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    labelPrimary: String,
    labelSecondary: String,
    time: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = labelPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = labelSecondary,
                    fontFamily = RobotoFontFamily,
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = time,
            fontFamily = RobotoFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LiveNowChannelsSection(
    language: Language,
    channels: List<Channel>,
    onSelectChannel: (Channel) -> Unit,
    onViewAll: () -> Unit
) {
    val isTelugu = language == Language.TELUGU

    Column(modifier = Modifier.fillMaxWidth()) {
        ShubhodayaSectionHeader(
            titlePrimary = if (isTelugu) "లైవ్ టీవీ ఛానళ్లు" else "Live TV Channels",
            titleSecondary = if (isTelugu) "Live TV Channels" else "లైవ్ టీవీ ఛానళ్లు",
            icon = Icons.Default.LiveTv,
            actionLabel = if (isTelugu) "అన్నీ చూడండి" else "View All",
            onActionClick = onViewAll,
            modifier = Modifier.padding(horizontal = ShubhodayaSpacing.screenHorizontal)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = ShubhodayaSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(channels, key = { it.id }) { channel ->
                LiveChannelCard(
                    language = language,
                    channel = channel,
                    onClick = { onSelectChannel(channel) }
                )
            }
        }
    }
}

@Composable
private fun LiveChannelCard(
    language: Language,
    channel: Channel,
    onClick: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isDevotional = channel.category == "Devotional"

    Card(
        modifier = Modifier
            .width(146.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("channel_card_${channel.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Branded emblem badge
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (isDevotional) {
                                    listOf(Color(0xFFB54D14), Color(0xFFD98719))
                                } else {
                                    listOf(Color(0xFF0F5E59), Color(0xFF1D7E77))
                                }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = channel.getInitials(),
                        fontFamily = RobotoFontFamily,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                LiveStatusPill(
                    isLive = false,
                    labelOverride = Translations.tr("live_watch_channel", language)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (language == Language.TELUGU) channel.nameTelugu else channel.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (language == Language.TELUGU) channel.name else channel.nameTelugu,
                fontFamily = RobotoFontFamily,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UpcomingFestivalCard(
    language: Language,
    festival: Festival,
    onClickFestival: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClickFestival)
            .testTag("home_festival_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (muhurtham.isDark) muhurtham.goldAccent.copy(alpha = 0.35f)
            else muhurtham.goldAccent.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlowingDiyaArt(
                modifier = Modifier.size(width = 86.dp, height = 84.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = muhurtham.goldAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isTelugu) "రాబోయే పండుగ" else "Next Festival",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = muhurtham.goldAccent
                    )
                    Surface(
                        shape = RoundedCornerShape(ShubhodayaRadius.pill),
                        color = muhurtham.goldSoftBg
                    ) {
                        Text(
                            text = "${festival.daysLeft} ${Translations.tr("days_left", language)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = muhurtham.goldAccent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isTelugu) festival.nameTe else festival.nameEn,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (muhurtham.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF8C2D19),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (isTelugu) festival.dateDisplayTe else festival.dateDisplayEn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = if (isTelugu) festival.nameEn else festival.nameTe,
                    fontFamily = RobotoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open Festival Calendar",
                tint = muhurtham.goldAccent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun QuickToolsRow(
    language: Language,
    onOpenNumerology: () -> Unit,
    onOpenHoroscope: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Numerology Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenNumerology)
                .testTag("home_numerology_card"),
            shape = RoundedCornerShape(16.dp),
            color = muhurtham.softMintBg,
            border = BorderStroke(
                1.dp,
                if (muhurtham.isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "9",
                            fontFamily = RobotoFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) "సంఖ్యాశాస్త్రం" else "Numerology",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isTelugu) "Numerology" else "సంఖ్యాశాస్త్రం",
                        fontFamily = RobotoFontFamily,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Horoscope Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenHoroscope)
                .testTag("home_horoscope_shortcut_card"),
            shape = RoundedCornerShape(16.dp),
            color = muhurtham.softBlushBg,
            border = BorderStroke(
                1.dp,
                if (muhurtham.isDark) muhurtham.goldAccent.copy(alpha = 0.25f)
                else muhurtham.goldAccent.copy(alpha = 0.22f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LotusGlyphIcon(
                    tint = muhurtham.goldAccent,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTelugu) "రాశి ఫలాలు" else "Horoscope",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isTelugu) "Horoscope" else "రాశి ఫలాలు",
                        fontFamily = RobotoFontFamily,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = muhurtham.goldAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun TopNewsSection(
    language: Language,
    liveArticles: List<RssArticle>,
    fallbackNewsItems: List<NewsItem>,
    bookmarkedIds: Set<String>,
    onOpenNews: (NewsItem) -> Unit,
    onOpenRssArticle: (RssArticle) -> Unit,
    onOpenNewsTab: () -> Unit,
    onToggleBookmark: (String) -> Unit
) {
    val isTelugu = language == Language.TELUGU

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
    ) {
        ShubhodayaSectionHeader(
            titlePrimary = if (isTelugu) "ముఖ్య వార్తలు" else "Top News",
            titleSecondary = if (isTelugu) "Top News" else "ముఖ్య వార్తలు",
            icon = Icons.Default.Newspaper,
            actionLabel = if (isTelugu) "అన్నీ వార్తలు" else "All News",
            onActionClick = onOpenNewsTab
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (liveArticles.isNotEmpty()) {
                liveArticles.forEach { article ->
                    NewsHeadlineCard(
                        id = article.id,
                        title = article.title,
                        source = article.sourceName.ifBlank { article.category },
                        timeAgo = article.getTimeAgo(isTelugu),
                        isBookmarked = bookmarkedIds.contains(article.id),
                        onClick = { onOpenRssArticle(article) },
                        onToggleBookmark = { onToggleBookmark(article.id) }
                    )
                }
            } else {
                fallbackNewsItems.forEach { item ->
                    NewsHeadlineCard(
                        id = item.id,
                        title = if (isTelugu) item.titleTe else item.titleEn,
                        source = if (isTelugu) item.categoryTe else item.categoryEn,
                        timeAgo = if (isTelugu) item.timeAgoTe else item.timeAgoEn,
                        isBookmarked = bookmarkedIds.contains(item.id),
                        onClick = { onOpenNews(item) },
                        onToggleBookmark = { onToggleBookmark(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsHeadlineCard(
    id: String,
    title: String,
    source: String,
    timeAgo: String,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("home_news_item_$id"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Clean temple-themed thumbnail
            Image(
                painter = painterResource(id = R.drawable.temple_dusk_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 76.dp, height = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$timeAgo • $source",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Bookmark",
                    tint = if (isBookmarked) muhurtham.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun YourRasiTodayCard(
    language: Language,
    rasi: Rasi,
    onViewAllRasis: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .testTag("home_rasi_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (muhurtham.isDark) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = muhurtham.goldSoftBg,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = rasi.symbol, fontSize = 22.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isTelugu) rasi.nameTe else rasi.nameEn,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(${if (isTelugu) rasi.nameEn else rasi.nameTe})",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${if (isTelugu) rasi.rulingPlanetTe else rasi.rulingPlanetEn} • ${if (isTelugu) rasi.elementTe else rasi.elementEn}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewAllRasis)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("home_view_all_rasi_btn")
                ) {
                    Text(
                        text = Translations.tr("view_all", language),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isTelugu) rasi.todayPredictionTe else rasi.todayPredictionEn,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(ShubhodayaRadius.pill),
                    color = muhurtham.goldSoftBg,
                    border = BorderStroke(0.8.dp, muhurtham.goldAccent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "${Translations.tr("lucky_num", language)}: ${rasi.luckyNumber}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(ShubhodayaRadius.pill),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "${Translations.tr("lucky_color", language)}: ${if (isTelugu) rasi.luckyColorTe else rasi.luckyColorEn}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanningFunctionCard(
    language: Language,
    onShubhalekha: () -> Unit,
    onMuhurthams: () -> Unit
) {
    val isTelugu = language == Language.TELUGU
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .testTag("home_planning_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (isTelugu) "శుభకార్యం ప్లాన్ చేస్తున్నారా?" else "Planning a function?",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isTelugu) {
                    "మంచి ముహూర్తం చూసి, అందమైన శుభలేఖ తయారు చేసుకోండి."
                } else {
                    "Find an auspicious muhurtham and design a traditional invitation."
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onShubhalekha,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_shubhalekha")
                ) {
                    Text(
                        text = Translations.tr("menu_shubhalekha", language),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onMuhurthams,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = Translations.tr("menu_muhurthams", language),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BabyNamesHomeCard(language: Language, onOpen: () -> Unit) {
    val muhurtham = MaterialTheme.muhurthamColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("home_baby_names_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = muhurtham.softMintBg,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ChildCare,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Translations.tr("menu_baby_names", language),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = Translations.tr("baby_home_subtitle", language),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun EclipseHomeBanner(
    language: Language,
    eclipse: com.example.data.eclipses.Eclipse,
    today: LocalDate,
    onOpen: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val isTelugu = language == Language.TELUGU
    val name = if (isTelugu) eclipse.nameTe else eclipse.nameEn
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(today, eclipse.start.toLocalDate())
    val countdown = when {
        daysLeft <= 0 && isTelugu -> "ఈ రోజే"
        daysLeft <= 0 -> "Today"
        daysLeft == 1L && isTelugu -> "రేపు"
        daysLeft == 1L -> "Tomorrow"
        isTelugu -> "మరో $daysLeft రోజుల్లో"
        else -> "In $daysLeft days"
    }
    val time = DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.ENGLISH)
    val detail = eclipse.sutakStart?.let {
        if (isTelugu) "సూతకం ${it.format(time)} నుండి (సంప్రదాయం ప్రకారం)" else "Sutak from ${it.format(time)} (as per tradition)"
    } ?: if (isTelugu) "స్పర్శ ${eclipse.start.format(time)}" else "Begins ${eclipse.start.format(time)}"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("home_eclipse_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF102A2B)),
        border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.NightsStay,
                contentDescription = null,
                tint = muhurtham.goldAccent,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$name • $countdown",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    color = Color(0xFFF6D27B)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = muhurtham.goldAccent
            )
        }
    }
}

@Composable
private fun SmartGreetingSuggestionsBanner(
    language: Language,
    panchangDate: LocalDate,
    selectedCity: City,
    onOpenGreetings: () -> Unit
) {
    val muhurtham = MaterialTheme.muhurthamColors
    val currentHour = remember { java.time.LocalTime.now().hour }
    val isMorning = currentHour < 11
    val isTelugu = language == Language.TELUGU

    val context = LocalContext.current
    val nextFest = remember(panchangDate, selectedCity) {
        FestivalCalendar.nextMajor(context, panchangDate, selectedCity.latitude, selectedCity.longitude)
    }
    val daysUntilFestival: Long = remember(nextFest, panchangDate) {
        nextFest?.getDaysLeft(panchangDate) ?: -1L
    }

    val showFestivalBanner = nextFest != null && daysUntilFestival in 0L..3L
    if (!showFestivalBanner && !isMorning) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShubhodayaSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showFestivalBanner) {
            val fest = nextFest
            val festName = if (isTelugu) fest.nameTe else fest.nameEn
            val festText = if (daysUntilFestival == 0L) {
                if (isTelugu) "$festName నేడే! – మీ శుభాకాంక్షల కార్డును తయారు చేసుకోండి"
                else "$festName is today! – make your greeting card now"
            } else {
                if (isTelugu) "$festName మరో $daysUntilFestival రోజుల్లో – మీ శుభాకాంక్షల కార్డును తయారు చేసుకోండి"
                else "$festName in $daysUntilFestival days – make your greeting card now"
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, muhurtham.goldAccent.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(containerColor = muhurtham.goldSoftBg),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenGreetings)
                    .testTag("home_festival_greeting_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = muhurtham.goldAccent,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Celebration,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = festText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isTelugu) "వాట్సాప్ కార్డు తయారు చేయండి →" else "Make WhatsApp Card →",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (isMorning) {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                colors = CardDefaults.cardColors(containerColor = muhurtham.softMintBg),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenGreetings)
                    .testTag("home_morning_greeting_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTelugu) "ఉదయపు శుభాకాంక్షలు పంపండి" else "Send Good Morning wishes",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isTelugu) {
                                "మీ పేరు, ఫోటోతో శుభోదయం కార్డును పంపండి →"
                            } else {
                                "Share customized morning wishes with your name & photo →"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private fun FestivalCalendarItem.toHomeFestival(today: LocalDate): Festival {
    val shownDateEn = date.format(DateTimeFormatter.ofPattern("d MMM yyyy, EEEE", Locale.ENGLISH))
    val shownDateTe = formatTeluguDate(date)
    return Festival(
        id = id,
        nameTe = nameTe,
        nameEn = nameEn,
        dateDisplayTe = shownDateTe,
        dateDisplayEn = shownDateEn,
        daysLeft = getDaysLeft(today).toInt(),
        tithiTe = tithiTe,
        tithiEn = tithiEn,
        significanceTe = descriptionTe,
        significanceEn = descriptionEn,
        ritualsTe = ritualsTe,
        ritualsEn = ritualsEn
    )
}

internal fun formatTeluguDate(date: LocalDate): String {
    val monthsTe = listOf(
        "జనవరి", "ఫిబ్రవరి", "మార్చి", "ఏప్రిల్", "మే", "జూన్",
        "జులై", "ఆగస్టు", "సెప్టెంబర్", "అక్టోబర్", "నవంబర్", "డిసెంబర్"
    )
    val monthName = monthsTe[(date.monthValue - 1).coerceIn(0, 11)]
    return "${date.dayOfMonth} $monthName ${date.year}"
}
