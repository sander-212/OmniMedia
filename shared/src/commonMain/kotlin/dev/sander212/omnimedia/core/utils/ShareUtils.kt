package dev.sander212.omnimedia.core.utils

import androidx.compose.runtime.Composable

@Composable
expect fun rememberShareTextLauncher(): (String) -> Unit
