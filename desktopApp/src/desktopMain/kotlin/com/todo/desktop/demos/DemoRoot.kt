package com.todo.desktop.demos

import androidx.compose.runtime.Composable

/** Dispatches to one of the five demo designs by variant number (1..5). */
@Composable
fun DemoRoot(variant: Int, mode: DemoMode) {
    when (variant) {
        1 -> RailDemo(mode)
        2 -> MarqueeDemo(mode)
        3 -> DeckDemo(mode)
        4 -> TicketDemo(mode)
        5 -> ChatDemo(mode)
        else -> RailDemo(mode)
    }
}
