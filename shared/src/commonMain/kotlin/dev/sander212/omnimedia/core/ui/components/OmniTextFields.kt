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

private class TextSyncTracker(
    var lastExternalValue: String,
    val pendingValues: ArrayDeque<String> = ArrayDeque()
)

@Composable
private fun rememberTextFieldValueBridge(
    value: String,
    onValueChange: (String) -> Unit,
    valueFilter: (String) -> String
): Pair<TextFieldValue, (TextFieldValue) -> Unit> {
    var tfvState by remember {
        mutableStateOf(
            TextFieldValue(
                text = value,
                selection = TextRange(value.length)
            )
        )
    }
    val tracker = remember { TextSyncTracker(lastExternalValue = value) }

    val effectiveTfv = if (value != tracker.lastExternalValue) {
        tracker.lastExternalValue = value
        val matchIdx = tracker.pendingValues.indexOfFirst { it == value }
        if (matchIdx >= 0) {
            repeat(matchIdx + 1) { tracker.pendingValues.removeFirst() }
            tfvState
        } else {
            tracker.pendingValues.clear()
            TextFieldValue(
                text = value,
                selection = TextRange(value.length)
            )
        }
    } else {
        tfvState
    }

    SideEffect {
        if (effectiveTfv !== tfvState) {
            tfvState = effectiveTfv
        }
    }

    val onTfvChange: (TextFieldValue) -> Unit = { incoming ->
        val filteredText = valueFilter(incoming.text)
        val nextTfv = if (filteredText == incoming.text) {
            incoming
        } else {
            val clampedStart = incoming.selection.start.coerceIn(0, filteredText.length)
            val clampedEnd = incoming.selection.end.coerceIn(0, filteredText.length)
            TextFieldValue(
                text = filteredText,
                selection = TextRange(clampedStart, clampedEnd),
                composition = null
            )
        }
        val previousText = tfvState.text
        tfvState = nextTfv
        if (filteredText != previousText) {
            if (tracker.pendingValues.size >= 16) {
                tracker.pendingValues.removeFirst()
            }
            tracker.pendingValues.addLast(filteredText)
            onValueChange(filteredText)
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
