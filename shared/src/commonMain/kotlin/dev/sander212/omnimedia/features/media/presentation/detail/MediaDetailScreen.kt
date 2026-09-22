package dev.sander212.omnimedia.features.media.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.CastMember
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import org.jetbrains.compose.resources.stringResource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

data class MediaDetailScreen(val initialItem: MediaPreview) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<MediaDetailScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(Unit) {
            screenModel.onEvent(MediaDetailEvent.OnInit(initialItem))
        }

        val item = state.mediaPreview ?: initialItem
        val bgColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFFAFAFA)

        Scaffold(containerColor = bgColor) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding())
                    .verticalScroll(rememberScrollState())
            ) {
                HeaderSection(
                    item = item,
                    detail = state.detail,
                    bgColor = bgColor,
                    onBackClick = { navigator.pop() }
                )

                Spacer(modifier = Modifier.height(24.dp))

                ActionButtonsSection(
                    screenModel = screenModel,
                    trailerKey = state.detail?.trailerKey
                )

                Spacer(modifier = Modifier.height(24.dp))

                GenresSection(genres = state.detail?.genres ?: emptyList())

                Spacer(modifier = Modifier.height(24.dp))

                SynopsisSection(overview = state.detail?.overview)

                Spacer(modifier = Modifier.height(24.dp))

                CastSection(cast = state.detail?.cast ?: emptyList())

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun HeaderSection(item: MediaPreview, detail: MediaDetail?, bgColor: Color, onBackClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(380.dp)
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(320.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(Brush.verticalGradient(colors = listOf(Color.Transparent, bgColor), startY = 150f))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).size(44.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            IconButton(
                onClick = { /* TODO */ },
                modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).size(44.dp)
            ) {
                Icon(Icons.Outlined.Share, contentDescription = "Share", tint = Color.White)
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 24.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Text(
                    text = item.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (detail != null) {
                    val directorText = detail.director?.let { stringResource(Res.string.directed_by, it) } ?: ""
                    Text(
                        text = "${detail.releaseYear} • $directorText",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = "Rating", tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = item.rating, color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))

                    if (detail != null) {
                        Text(
                            text = stringResource(Res.string.ratings_count, detail.voteCount),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActionButtonsSection(screenModel: MediaDetailScreenModel, trailerKey: String?) {
    val surfaceColor = if (isSystemInDarkTheme()) Color(0xFF2A2A35) else Color(0xFFE5E5EA)
    val onSurfaceColor = if (isSystemInDarkTheme()) Color.White else Color.Black

    val uriHandler = LocalUriHandler.current

    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = { screenModel.onEvent(MediaDetailEvent.OnAddToListClicked) },
                modifier = Modifier.weight(1f).height(60.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(stringResource(Res.string.add_to_list), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.Center)
            }

            Button(
                onClick = {
                    if (trailerKey != null) {
                        uriHandler.openUri("https://www.youtube.com/watch?v=$trailerKey")
                    }
                },
                modifier = Modifier.weight(1f).height(60.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = surfaceColor),
                enabled = trailerKey != null
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = if (trailerKey != null) onSurfaceColor else Color.Gray)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.trailer), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (trailerKey != null) onSurfaceColor else Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { screenModel.onEvent(MediaDetailEvent.OnWriteReviewClicked) },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(25.dp),
            colors = ButtonDefaults.buttonColors(containerColor = surfaceColor)
        ) {
            Icon(Icons.Outlined.Edit, contentDescription = null, tint = onSurfaceColor, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.write_review), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = onSurfaceColor)
        }
    }
}

@Composable
fun GenresSection(genres: List<String>) {
    if (genres.isEmpty()) return

    val chipColor = if (isSystemInDarkTheme()) Color(0xFF2A2A35) else Color(0xFFE5E5EA)

    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(genres) { genre ->
            Box(
                modifier = Modifier
                    .background(chipColor, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = genre,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun SynopsisSection(overview: String?) {
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Text(
            text = stringResource(Res.string.synopsis),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (overview == null) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        } else {
            val displaySynopsis = if (overview.isBlank() || overview.trim().equals("Synopsis is not available.", ignoreCase = true)) {
                stringResource(Res.string.synopsis_empty)
            } else {
                overview
            }

            Text(
                text = displaySynopsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
fun CastSection(cast: List<CastMember>) {
    if (cast.isEmpty()) return

    val placeholderBg = if (isSystemInDarkTheme()) Color(0xFF2A2A35) else Color(0xFFE5E5EA)

    Column {
        Text(
            text = stringResource(Res.string.cast),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(cast) { member ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(80.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(placeholderBg, CircleShape)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (member.imageUrl != null) {
                            AsyncImage(
                                model = member.imageUrl,
                                contentDescription = member.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                error = rememberVectorPainter(Icons.Default.Person)
                            )
                        } else {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = member.name,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = member.role,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}