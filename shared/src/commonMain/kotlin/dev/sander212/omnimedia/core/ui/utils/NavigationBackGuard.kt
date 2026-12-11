package dev.sander212.omnimedia.core.ui.utils

/**
 * Coordinates screens that intercept back navigation (such as active Firestore import commits
 * or live Party Mode rooms) so the root left-edge swipe recognizer in App.kt does not
 * pop past screen-level BackHandler guards.
 */
object NavigationBackGuard {
    private val activeBlockers = mutableSetOf<String>()

    val isEdgeSwipePopBlocked: Boolean
        get() = activeBlockers.isNotEmpty()

    fun setBlocked(ownerKey: String, blocked: Boolean) {
        if (blocked) {
            activeBlockers.add(ownerKey)
        } else {
            activeBlockers.remove(ownerKey)
        }
    }
}
