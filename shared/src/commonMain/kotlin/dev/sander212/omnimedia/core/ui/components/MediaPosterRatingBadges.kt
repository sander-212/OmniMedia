package dev.sander212.omnimedia.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

@Composable
fun BoxScope.MediaPosterRatingBadges(
    item: MediaPreview,
    compact: Boolean = false
) {
    val reviewRepository = koinInject<ReviewRepository>()
    val mediaKey = item.reviewKey
    val ratingFlow = remember(reviewRepository, mediaKey) {
        reviewRepository.mediaRatingsFlow
            .map { it[mediaKey] }
            .distinctUntilChanged()
    }
    val ratingValue by ratingFlow.collectAsState(initial = reviewRepository.mediaRatingsFlow.value[mediaKey])
    val omniRating = ratingValue ?: "—"

    val goldColor = Color(0xFFD99B00)
    val omniBlueColor = Color(0xFF5A75B3)

    val outerPadding = if (compact) 6.dp else 8.dp
    val fontSize = if (compact) 11.sp else 12.sp
    val cornerRadius = if (compact) 6.dp else 8.dp
    val starSize = if (compact) 10.dp else 11.dp

    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(outerPadding)
            .background(goldColor, RoundedCornerShape(cornerRadius))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(starSize)
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = item.rating,
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }

    Row(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(outerPadding)
            .background(omniBlueColor, RoundedCornerShape(cornerRadius))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(starSize)
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = omniRating,
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
