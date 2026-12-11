package dev.sander212.omnimedia.features.importer.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.internal.BackHandler
import dev.sander212.omnimedia.core.ui.utils.NavigationBackGuard
import dev.sander212.omnimedia.features.importer.presentation.components.ImportDoneContent
import dev.sander212.omnimedia.features.importer.presentation.components.ImportInputContent
import dev.sander212.omnimedia.features.importer.presentation.components.ImportPreviewContent
import dev.sander212.omnimedia.features.importer.presentation.components.ImportProgressContent
import dev.sander212.omnimedia.features.importer.presentation.components.ImportSourceSelectContent
import dev.sander212.omnimedia.features.library.presentation.LibraryListType

data class ImportScreen(
    val initialDefaultListType: LibraryListType? = null
) : Screen {

    @OptIn(InternalVoyagerApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<ImportScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(initialDefaultListType) {
            if (initialDefaultListType != null) {
                screenModel.setPreferredDefaultList(initialDefaultListType)
            }
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)

        val isCommitting = state.stage == ImportStage.IMPORTING
        DisposableEffect(isCommitting) {
            NavigationBackGuard.setBlocked("import_commit", isCommitting)
            onDispose {
                NavigationBackGuard.setBlocked("import_commit", false)
            }
        }

        BackHandler(enabled = state.stage != ImportStage.SOURCE_SELECT) {
            when (state.stage) {
                ImportStage.INPUT -> screenModel.onEvent(ImportEvent.OnBackToSources)
                ImportStage.RESOLVING -> screenModel.onEvent(ImportEvent.OnStopResolving)
                ImportStage.PREVIEW -> screenModel.onEvent(ImportEvent.OnBackToInput)
                ImportStage.IMPORTING -> Unit // Block Back while Firestore commit is in progress.
                ImportStage.DONE -> navigator.pop()
                ImportStage.SOURCE_SELECT -> Unit
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            AnimatedContent(
                targetState = state.stage,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "importStageTransition"
            ) { stage ->
                when (stage) {
                    ImportStage.SOURCE_SELECT -> {
                        ImportSourceSelectContent(
                            onSelectSource = { screenModel.onEvent(ImportEvent.OnSelectSource(it)) },
                            onBackClick = { navigator.pop() }
                        )
                    }

                    ImportStage.INPUT -> {
                        ImportInputContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onBackClick = { screenModel.onEvent(ImportEvent.OnBackToSources) }
                        )
                    }

                    ImportStage.RESOLVING -> {
                        ImportProgressContent(
                            isCommitting = false,
                            state = state,
                            onStopResolving = { screenModel.onEvent(ImportEvent.OnStopResolving) }
                        )
                    }

                    ImportStage.PREVIEW -> {
                        ImportPreviewContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onBackClick = { screenModel.onEvent(ImportEvent.OnBackToInput) }
                        )
                    }

                    ImportStage.IMPORTING -> {
                        ImportProgressContent(
                            isCommitting = true,
                            state = state,
                            onStopResolving = {}
                        )
                    }

                    ImportStage.DONE -> {
                        ImportDoneContent(
                            state = state,
                            onImportAnother = { screenModel.onEvent(ImportEvent.OnBackToSources) },
                            onFinish = { navigator.pop() }
                        )
                    }
                }
            }
        }
    }
}
