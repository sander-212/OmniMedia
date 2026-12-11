package dev.sander212.omnimedia.core.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

@Composable
fun OmniBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val containerColor = if (isSystemInDarkTheme()) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)

    NavigationBar(
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        val items = listOf(
            Triple(stringResource(Res.string.tab_home), Icons.Filled.Home, Icons.Outlined.Home),
            Triple(stringResource(Res.string.tab_search), Icons.Filled.Search, Icons.Outlined.Search),
            Triple(stringResource(Res.string.tab_discover), Icons.Filled.Explore, Icons.Outlined.Explore),
            Triple(stringResource(Res.string.tab_library), Icons.Filled.FormatListBulleted, Icons.Outlined.FormatListBulleted),
            Triple(stringResource(Res.string.tab_profile), Icons.Filled.Person, Icons.Outlined.Person)
        )

        items.forEachIndexed { index, item ->
            val isSelected = selectedTab == index
            NavigationBarItem(
                icon = {
                    Icon(
                        imageVector = if (isSelected) item.second else item.third,
                        contentDescription = item.first
                    )
                },
                label = {
                    Text(
                        text = item.first,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                selected = isSelected,
                onClick = { onTabSelected(index) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            )
        }
    }
}