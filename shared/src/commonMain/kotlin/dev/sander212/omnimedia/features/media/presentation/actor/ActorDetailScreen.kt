package dev.sander212.omnimedia.features.media.presentation.actor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.MediaPosterRatingBadges
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.core.ui.components.OmniPosterGridSkeleton
import dev.sander212.omnimedia.core.ui.components.rememberOmniShimmerBrush
import dev.sander212.omnimedia.features.media.domain.model.ActorCredit
import dev.sander212.omnimedia.features.media.domain.model.ActorDetail
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

data class ActorDetailScreen(
    val actorId: Int,
    val initialName: String = "",
    val initialImageUrl: String? = null
) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<ActorDetailScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(actorId) {
            screenModel.onEvent(
                ActorDetailEvent.OnInit(
                    actorId = actorId,
                    initialName = initialName,
                    initialImageUrl = initialImageUrl
                )
            )
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)
        val displayName = state.name.ifBlank { stringResource(Res.string.actor_screen_title) }

        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bgColor)
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 14.dp, start = 16.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OmniBackButton(onClick = { navigator.pop() })
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = displayName,
                        color = onBgColor,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            containerColor = bgColor
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when {
                    state.isLoading -> {
                        ActorDetailSkeleton(cardColor = cardColor)
                    }

                    state.error != null && state.detail == null -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(Res.string.error_loading),
                                color = onBgColor,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { screenModel.onEvent(ActorDetailEvent.OnRetry) },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.try_again),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    else -> {
                        val detail = state.detail
                        val filteredCredits = state.filteredCredits

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(110.dp),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 4.dp,
                                bottom = 32.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Actor Header Card
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                ActorHeaderCard(
                                    name = displayName,
                                    profileUrl = state.profileUrl,
                                    detail = detail,
                                    totalWorks = state.allCredits.size,
                                    cardColor = cardColor,
                                    onBgColor = onBgColor,
                                    secondaryTextColor = secondaryTextColor,
                                    primaryBlue = primaryBlue,
                                    isDark = isDark
                                )
                            }

                            // Expandable Biography Card (only if available)
                            val bio = detail?.biography?.takeIf { it.isNotBlank() }
                            if (bio != null) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    ActorBiographyCard(
                                        biography = bio,
                                        cardColor = cardColor,
                                        onBgColor = onBgColor,
                                        secondaryTextColor = secondaryTextColor,
                                        primaryBlue = primaryBlue
                                    )
                                }
                            }

                            // Filmography Title + Filter Chips
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(Res.string.actor_filmography_title),
                                        color = onBgColor,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    val nonEmptyCategories = listOf(
                                        state.moviesCount > 0,
                                        state.seriesCount > 0,
                                        state.animeCount > 0
                                    ).count { it }

                                    if (nonEmptyCategories > 1) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        ActorFilterChipsRow(
                                            selected = state.selectedFilter,
                                            totalCount = state.allCredits.size,
                                            moviesCount = state.moviesCount,
                                            seriesCount = state.seriesCount,
                                            animeCount = state.animeCount,
                                            cardColor = cardColor,
                                            onBgColor = onBgColor,
                                            secondaryTextColor = secondaryTextColor,
                                            primaryBlue = primaryBlue,
                                            onSelect = { filter ->
                                                screenModel.onEvent(ActorDetailEvent.OnFilterSelected(filter))
                                            }
                                        )
                                    }
                                }
                            }

                            if (filteredCredits.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(cardColor)
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.actor_filmography_empty),
                                            color = secondaryTextColor,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = filteredCredits,
                                    key = { "${it.media.mediaType.name}_${it.media.id}" }
                                ) { credit ->
                                    ActorCreditCard(
                                        credit = credit,
                                        onBgColor = onBgColor,
                                        secondaryTextColor = secondaryTextColor,
                                        isDark = isDark,
                                        onClick = {
                                            navigator.push(MediaDetailScreen(credit.media))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActorHeaderCard(
    name: String,
    profileUrl: String?,
    detail: ActorDetail?,
    totalWorks: Int,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    isDark: Boolean
) {
    val placeholderBg = if (isDark) Color(0xFF2A2A35) else Color(0xFFE5E5EA)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardColor)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(128.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(placeholderBg),
            contentAlignment = Alignment.Center
        ) {
            if (!profileUrl.isNullOrBlank()) {
                AsyncImage(
                    model = profileUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = rememberVectorPainter(Icons.Default.Person)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = secondaryTextColor,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = onBgColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val departmentLabel = localizeDepartment(detail?.knownForDepartment)
                if (departmentLabel != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primaryBlue.copy(alpha = 0.16f))
                            .border(1.dp, primaryBlue.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = departmentLabel,
                            color = primaryBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                if (totalWorks > 0) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(secondaryTextColor.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Movie,
                            contentDescription = null,
                            tint = secondaryTextColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(Res.string.actor_works_count, totalWorks),
                            color = secondaryTextColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            val birthText = buildLifespanText(detail?.birthday, detail?.deathday)
            if (birthText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Cake,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = birthText,
                        color = secondaryTextColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val place = detail?.placeOfBirth?.takeIf { it.isNotBlank() }
            if (place != null) {
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = place,
                        color = secondaryTextColor,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ActorBiographyCard(
    biography: String,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color
) {
    var expanded by remember(biography) { mutableStateOf(false) }
    var hasOverflow by remember(biography) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardColor)
            .clickable(enabled = hasOverflow || expanded) { expanded = !expanded }
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(Res.string.actor_biography_title),
            color = onBgColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = biography,
            color = secondaryTextColor,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded) {
                    hasOverflow = result.hasVisualOverflow
                }
            }
        )
        if (hasOverflow || expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (expanded) Res.string.actor_show_less else Res.string.read_more
                ),
                color = primaryBlue,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ActorFilterChipsRow(
    selected: ActorMediaFilter,
    totalCount: Int,
    moviesCount: Int,
    seriesCount: Int,
    animeCount: Int,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onSelect: (ActorMediaFilter) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            ActorFilterChip(
                label = "${stringResource(Res.string.cat_all)} ($totalCount)",
                isSelected = selected == ActorMediaFilter.ALL,
                cardColor = cardColor,
                onBgColor = onBgColor,
                secondaryTextColor = secondaryTextColor,
                primaryBlue = primaryBlue,
                onClick = { onSelect(ActorMediaFilter.ALL) }
            )
        }
        if (moviesCount > 0) {
            item {
                ActorFilterChip(
                    label = "${stringResource(Res.string.cat_movies)} ($moviesCount)",
                    isSelected = selected == ActorMediaFilter.MOVIES,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    primaryBlue = primaryBlue,
                    onClick = { onSelect(ActorMediaFilter.MOVIES) }
                )
            }
        }
        if (seriesCount > 0) {
            item {
                ActorFilterChip(
                    label = "${stringResource(Res.string.cat_series)} ($seriesCount)",
                    isSelected = selected == ActorMediaFilter.SERIES,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    primaryBlue = primaryBlue,
                    onClick = { onSelect(ActorMediaFilter.SERIES) }
                )
            }
        }
        if (animeCount > 0) {
            item {
                ActorFilterChip(
                    label = "${stringResource(Res.string.cat_anime)} ($animeCount)",
                    isSelected = selected == ActorMediaFilter.ANIME,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    primaryBlue = primaryBlue,
                    onClick = { onSelect(ActorMediaFilter.ANIME) }
                )
            }
        }
    }
}

@Composable
private fun ActorFilterChip(
    label: String,
    isSelected: Boolean,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) primaryBlue else cardColor)
            .border(
                width = 1.dp,
                color = if (isSelected) primaryBlue else secondaryTextColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.White else onBgColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ActorCreditCard(
    credit: ActorCredit,
    onBgColor: Color,
    secondaryTextColor: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val placeholderColor = if (isDark) Color(0xFF2A2A2A) else Color(0xFFE0E0E0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(placeholderColor)
        ) {
            AsyncImage(
                model = credit.media.posterUrl,
                contentDescription = credit.media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = rememberVectorPainter(Icons.Default.Warning)
            )
            MediaPosterRatingBadges(item = credit.media, compact = true)
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = credit.media.title,
            color = onBgColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val subtitle = buildString {
            if (credit.releaseYear.isNotBlank()) append(credit.releaseYear)
            if (credit.character.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(credit.character)
            }
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = secondaryTextColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActorDetailSkeleton(cardColor: Color) {
    val brush = rememberOmniShimmerBrush()
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(cardColor)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(128.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(brush)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(brush)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        OmniPosterGridSkeleton(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun localizeDepartment(department: String?): String? {
    val clean = department?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when (clean.lowercase()) {
        "acting" -> stringResource(Res.string.actor_dept_acting)
        "directing" -> stringResource(Res.string.actor_dept_directing)
        "writing" -> stringResource(Res.string.actor_dept_writing)
        "production" -> stringResource(Res.string.actor_dept_production)
        "sound" -> stringResource(Res.string.actor_dept_sound)
        "art" -> stringResource(Res.string.actor_dept_art)
        else -> clean
    }
}

private fun buildLifespanText(birthday: String?, deathday: String?): String? {
    val born = formatDateShort(birthday) ?: return null
    val died = formatDateShort(deathday)
    return if (died != null) "$born – $died" else born
}

private fun formatDateShort(isoDate: String?): String? {
    val clean = isoDate?.trim()?.takeIf { it.length >= 10 } ?: return null
    val parts = clean.take(10).split("-")
    if (parts.size != 3) return clean
    return "${parts[2]}.${parts[1]}.${parts[0]}"
}
