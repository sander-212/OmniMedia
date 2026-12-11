package dev.sander212.omnimedia.core.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation

internal class TextFieldSyncState(initialValue: String) {
    var lastExternalValue: String = initialValue
        private set
    private val pendingValues: ArrayDeque<String> = ArrayDeque()

    /**
     * Pure derivation during composition (zero mutations).
     *
     * Prevents the classic Compose + async StateFlow cursor-jump bug (especially noticeable on
     * iOS UIKitTextInput): when the user types, [localTfv] updates immediately before StateFlow
     * emits the new [externalValue]. Ignoring the stale [externalValue] (and recognizing matching
     * pending echoes when they arrive) keeps text, cursor selection, and IME composition intact.
     */
    fun resolveForComposition(
        externalValue: String,
        localTfv: TextFieldValue
    ): TextFieldValue {
        if (externalValue == lastExternalValue) {
            return localTfv
        }
        val matchIdx = pendingValues.indexOfFirst { it == externalValue }
        return if (matchIdx >= 0) {
            localTfv
        } else {
            TextFieldValue(
                text = externalValue,
                selection = TextRange(externalValue.length)
            )
        }
    }

    /**
     * Commits external value sync inside [SideEffect] after composition succeeds.
     * Returns true when [externalValue] was a genuine external change (e.g., Clear button or
     * async initial load) that replaced the local state.
     */
    fun commitComposition(externalValue: String): Boolean {
        if (externalValue == lastExternalValue) return false
        lastExternalValue = externalValue
        val matchIdx = pendingValues.indexOfFirst { it == externalValue }
        return if (matchIdx >= 0) {
            repeat(matchIdx + 1) { pendingValues.removeFirst() }
            false
        } else {
            pendingValues.clear()
            true
        }
    }

    fun recordLocalEdit(newText: String) {
        if (pendingValues.size >= MAX_PENDING_EDITS) {
            pendingValues.removeFirst()
        }
        pendingValues.addLast(newText)
    }

    companion object {
        private const val MAX_PENDING_EDITS = 32
    }
}

internal fun applyValueFilter(
    incoming: TextFieldValue,
    valueFilter: (String) -> String
): TextFieldValue {
    val filteredText = valueFilter(incoming.text)
    if (filteredText == incoming.text) return incoming

    val rawStart = incoming.selection.start.coerceIn(0, incoming.text.length)
    val rawEnd = incoming.selection.end.coerceIn(0, incoming.text.length)
    val mappedStart = valueFilter(incoming.text.substring(0, rawStart)).length
        .coerceIn(0, filteredText.length)
    val mappedEnd = if (rawEnd == rawStart) {
        mappedStart
    } else {
        valueFilter(incoming.text.substring(0, rawEnd)).length
            .coerceIn(0, filteredText.length)
    }
    return TextFieldValue(
        text = filteredText,
        selection = TextRange(mappedStart, mappedEnd),
        composition = null
    )
}

@Composable
private fun rememberTextFieldValueBridge(
    value: String,
    onValueChange: (String) -> Unit,
    valueFilter: (String) -> String
): Pair<TextFieldValue, (TextFieldValue) -> Unit> {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValueFilter by rememberUpdatedState(valueFilter)
    val syncState = remember { TextFieldSyncState(initialValue = value) }
    var textFieldValueState by remember {
        mutableStateOf(
            TextFieldValue(
                text = value,
                selection = TextRange(value.length)
            )
        )
    }

    val effectiveTfv = syncState.resolveForComposition(
        externalValue = value,
        localTfv = textFieldValueState
    )

    SideEffect {
        val externalOverride = syncState.commitComposition(value)
        if (externalOverride && textFieldValueState != effectiveTfv) {
            textFieldValueState = effectiveTfv
        }
    }

    val onTfvChange: (TextFieldValue) -> Unit = remember {
        { incoming ->
            val nextTfv = applyValueFilter(incoming, currentValueFilter)
            val previousText = textFieldValueState.text
            textFieldValueState = nextTfv
            if (nextTfv.text != previousText) {
                syncState.recordLocalEdit(nextTfv.text)
                currentOnValueChange(nextTfv.text)
            }
        }
    }

    return effectiveTfv to onTfvChange
}

@Composable
private fun rememberResolvedKeyboardActions(keyboardActions: KeyboardActions): KeyboardActions {
    if (keyboardActions != KeyboardActions.Default) return keyboardActions
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val dismiss: KeyboardActionScope.() -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
    }
    return KeyboardActions(
        onDone = dismiss,
        onSearch = dismiss,
        onGo = dismiss,
        onSend = dismiss
    )
}

@Composable
fun OmniOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    valueFilter: (String) -> String = { it }
) {
    val (tfv, handleTfvChange) = rememberTextFieldValueBridge(
        value = value,
        onValueChange = onValueChange,
        valueFilter = valueFilter
    )
    val resolvedKeyboardActions = rememberResolvedKeyboardActions(keyboardActions)

    OutlinedTextField(
        value = tfv,
        onValueChange = handleTfvChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = resolvedKeyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        interactionSource = interactionSource,
        shape = shape,
        colors = colors
    )
}

@Composable
fun OmniBasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    decorationBox: @Composable (innerTextField: @Composable () -> Unit) -> Unit = { innerTextField ->
        innerTextField()
    },
    valueFilter: (String) -> String = { it }
) {
    val (tfv, handleTfvChange) = rememberTextFieldValueBridge(
        value = value,
        onValueChange = onValueChange,
        valueFilter = valueFilter
    )
    val resolvedKeyboardActions = rememberResolvedKeyboardActions(keyboardActions)

    BasicTextField(
        value = tfv,
        onValueChange = handleTfvChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = resolvedKeyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        onTextLayout = onTextLayout,
        interactionSource = interactionSource,
        cursorBrush = cursorBrush,
        decorationBox = decorationBox
    )
}
