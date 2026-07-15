package com.todo.desktop.demos

import androidx.compose.runtime.Composable
import com.todo.desktop.demos.background.AuroraDemo
import com.todo.desktop.demos.background.CircuitDemo
import com.todo.desktop.demos.background.ContourDemo
import com.todo.desktop.demos.background.DriftDemo
import com.todo.desktop.demos.background.GalaxyDemo
import com.todo.desktop.demos.background.GridDemo
import com.todo.desktop.demos.background.NebulaDemo
import com.todo.desktop.demos.background.OceanAnimatedDemo
import com.todo.desktop.demos.background.OceanDemo
import com.todo.desktop.demos.background.StarfieldDemo
import com.todo.desktop.demos.background.TopographyDemo
import com.todo.desktop.demos.rank.ArcDemo
import com.todo.desktop.demos.rank.ConstellationDemo
import com.todo.desktop.demos.rank.LedgerDemo
import com.todo.desktop.demos.rank.PlaqueDemo
import com.todo.desktop.demos.rank.RankAmbienceDemo
import com.todo.desktop.demos.rank.RankUpDemo
import com.todo.desktop.demos.rank.StripDemo

/**
 * Dispatches to one of the five whole-screen redesign demos (1..5), one of the
 * five top-of-screen rank-module demos (6..10), one of the five single-idea
 * ambient background demos (11..15), or one of the five composite/layered
 * background demos (16..20) by variant number.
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
        11 -> StarfieldDemo()
        12 -> ContourDemo()
        13 -> GridDemo()
        14 -> AuroraDemo()
        15 -> TopographyDemo()
        16 -> GalaxyDemo()
        17 -> OceanDemo()
        18 -> NebulaDemo()
        19 -> CircuitDemo()
        20 -> DriftDemo()
        21 -> OceanAnimatedDemo()
        22 -> RankUpDemo()
        23 -> RankAmbienceDemo()
        else -> RailDemo(mode)
    }
}
