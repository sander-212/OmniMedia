package dev.sander212.omnimedia

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import dev.sander212.omnimedia.core.ui.components.TextFieldSyncState
import dev.sander212.omnimedia.core.ui.components.applyValueFilter
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomCodeFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OmniTextFieldsSyncTest {

    @Test
    fun firstCharacterWithDelayedStateFlowKeepsCursorAfterLetter() {
        val sync = TextFieldSyncState(initialValue = "")
        var localTfv = TextFieldValue(text = "", selection = TextRange(0))

        // User types "a" -> local state updates before StateFlow emits "a"
        localTfv = TextFieldValue(text = "a", selection = TextRange(1))
        sync.recordLocalEdit("a")

        // Intermediate recomposition while StateFlow still holds ""
        val intermediate = sync.resolveForComposition(externalValue = "", localTfv = localTfv)
        assertEquals("a", intermediate.text)
        assertEquals(TextRange(1), intermediate.selection)
        assertFalse(sync.commitComposition(""))

        // Next frame: StateFlow delivers "a"
        val confirmed = sync.resolveForComposition(externalValue = "a", localTfv = localTfv)
        assertEquals("a", confirmed.text)
        assertEquals(TextRange(1), confirmed.selection)
        assertFalse(sync.commitComposition("a"))
        assertEquals("a", sync.lastExternalValue)
    }

    @Test
    fun rapidTypingWithConflatedStateFlowPreservesCursorAndImeComposition() {
        val sync = TextFieldSyncState(initialValue = "")
        var localTfv = TextFieldValue(text = "", selection = TextRange(0))

        // User types "п", "р", "и" across frames before StateFlow catches up
        localTfv = TextFieldValue(text = "п", selection = TextRange(1), composition = TextRange(0, 1))
        sync.recordLocalEdit("п")
        localTfv = TextFieldValue(text = "пр", selection = TextRange(2), composition = TextRange(0, 2))
        sync.recordLocalEdit("пр")
        localTfv = TextFieldValue(text = "при", selection = TextRange(3), composition = TextRange(0, 3))
        sync.recordLocalEdit("при")

        // Stale frame with ""
        val frame1 = sync.resolveForComposition("", localTfv)
        assertEquals(localTfv, frame1)
        assertFalse(sync.commitComposition(""))

        // Conflated intermediate emission "пр"
        val frame2 = sync.resolveForComposition("пр", localTfv)
        assertEquals(localTfv, frame2)
        assertFalse(sync.commitComposition("пр"))

        // Final emission "при"
        val frame3 = sync.resolveForComposition("при", localTfv)
        assertEquals(localTfv, frame3)
        assertFalse(sync.commitComposition("при"))
    }

    @Test
    fun middleInsertionPreservesExactCursorPosition() {
        val sync = TextFieldSyncState(initialValue = "hllo")
        val localTfv = TextFieldValue(text = "hello", selection = TextRange(2))
        sync.recordLocalEdit("hello")

        assertEquals(TextRange(2), sync.resolveForComposition("hllo", localTfv).selection)
        assertFalse(sync.commitComposition("hllo"))

        assertEquals(TextRange(2), sync.resolveForComposition("hello", localTfv).selection)
        assertFalse(sync.commitComposition("hello"))
    }

    @Test
    fun externalClearAndAsyncInitialLoadResetTextAndMoveCursorToEnd() {
        val sync = TextFieldSyncState(initialValue = "")
        var localTfv = TextFieldValue(text = "", selection = TextRange(0))

        // Async Firestore load fills existing bio
        val loaded = sync.resolveForComposition("Existing bio", localTfv)
        assertEquals("Existing bio", loaded.text)
        assertEquals(TextRange(12), loaded.selection)
        assertTrue(sync.commitComposition("Existing bio"))
        localTfv = loaded

        // External Clear button resets to ""
        val cleared = sync.resolveForComposition("", localTfv)
        assertEquals("", cleared.text)
        assertEquals(TextRange(0), cleared.selection)
        assertTrue(sync.commitComposition(""))
    }

    @Test
    fun abandonedCompositionDoesNotMutateTrackerState() {
        val sync = TextFieldSyncState(initialValue = "")
        val localTfv = TextFieldValue(text = "a", selection = TextRange(1))
        sync.recordLocalEdit("a")

        // Call resolveForComposition twice without commitComposition (simulating discarded composition)
        val attempt1 = sync.resolveForComposition("a", localTfv)
        val attempt2 = sync.resolveForComposition("a", localTfv)
        assertEquals(localTfv, attempt1)
        assertEquals(localTfv, attempt2)
        assertEquals("", sync.lastExternalValue)

        // Commit finally runs in SideEffect
        assertFalse(sync.commitComposition("a"))
        assertEquals("a", sync.lastExternalValue)
    }

    @Test
    fun applyValueFilterMapsCursorCleanlyForPartyCodeAndDigits() {
        val partyFormatted = applyValueFilter(
            incoming = TextFieldValue(text = "abc1", selection = TextRange(4)),
            valueFilter = { PartyRoomCodeFormatter.formatDisplay(it) }
        )
        assertEquals("ABC-1", partyFormatted.text)
        assertEquals(TextRange(5), partyFormatted.selection)

        val yearMiddleInvalid = applyValueFilter(
            incoming = TextFieldValue(text = "20a25", selection = TextRange(3)),
            valueFilter = { s -> s.filter { it.isDigit() }.take(4) }
        )
        assertEquals("2025", yearMiddleInvalid.text)
        assertEquals(TextRange(2), yearMiddleInvalid.selection)

        val yearMaxLength = applyValueFilter(
            incoming = TextFieldValue(text = "20256", selection = TextRange(5)),
            valueFilter = { s -> s.filter { it.isDigit() }.take(4) }
        )
        assertEquals("2025", yearMaxLength.text)
        assertEquals(TextRange(4), yearMaxLength.selection)
    }
}
