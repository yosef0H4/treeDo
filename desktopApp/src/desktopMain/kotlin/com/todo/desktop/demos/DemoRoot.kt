package com.todo.desktop.demos

import androidx.compose.runtime.Composable
import com.todo.desktop.demos.rank.ArcDemo
import com.todo.desktop.demos.rank.ConstellationDemo
import com.todo.desktop.demos.rank.LedgerDemo
import com.todo.desktop.demos.rank.PlaqueDemo
import com.todo.desktop.demos.rank.StripDemo

/**
 * Dispatches to one of the five whole-screen redesign demos (1..5) or one of
 * the five top-of-screen rank-module demos (6..10) by variant number.
 */
@Composable
fun DemoRoot(variant: Int, mode: DemoMode) {
    when (variant) {
        1 -> RailDemo(mode)
        2 -> MarqueeDemo(mode)
        3 -> DeckDemo(mode)
        4 -> TicketDemo(mode)
        5 -> ChatDemo(mode)
        6 -> ArcDemo()
        7 -> LedgerDemo()
        8 -> StripDemo()
        9 -> ConstellationDemo()
        10 -> PlaqueDemo()
        else -> RailDemo(mode)
    }
}
