package com.todo.desktop.demos.background

import androidx.compose.runtime.Composable
import com.todo.desktop.demos.rank.ArcModuleContent
import com.todo.desktop.demos.rank.RankDemoScaffold

/** Design 11-15 entry points: each pairs a background layer with the chosen ARC module, in context. */

@Composable
fun StarfieldDemo() {
    RankDemoScaffold(background = { StarfieldBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun ContourDemo() {
    RankDemoScaffold(background = { ContourBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun GridDemo() {
    RankDemoScaffold(background = { GridBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun AuroraDemo() {
    RankDemoScaffold(background = { AuroraBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun TopographyDemo() {
    RankDemoScaffold(background = { TopographyBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun GalaxyDemo() {
    RankDemoScaffold(background = { GalaxyBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun OceanDemo() {
    RankDemoScaffold(background = { OceanBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun NebulaDemo() {
    RankDemoScaffold(background = { NebulaBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun CircuitDemo() {
    RankDemoScaffold(background = { CircuitBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun DriftDemo() {
    RankDemoScaffold(background = { DriftBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}
