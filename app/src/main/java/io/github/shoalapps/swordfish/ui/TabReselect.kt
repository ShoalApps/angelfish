package io.github.shoalapps.swordfish.ui

import kotlinx.coroutines.flow.MutableSharedFlow

/** Taps on the tab that's already open, by route: its screen goes to the top, or refreshes if it's there. */
object TabReselect {
    val taps = MutableSharedFlow<String>(extraBufferCapacity = 1)
}
