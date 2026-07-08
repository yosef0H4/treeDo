package com.todo.tui

import com.jakewharton.mosaic.layout.KeyEvent
import com.jakewharton.mosaic.layout.onKeyEvent
import com.jakewharton.mosaic.modifier.Modifier
import kotlin.system.exitProcess

private val Enter = KeyEvent("Enter")
private val Escape = KeyEvent("Escape")
private val Space = KeyEvent(" ")
private val Backspace = KeyEvent("Backspace")

private val ArrowUp = KeyEvent("ArrowUp")
private val k = KeyEvent("k")
private val ArrowDown = KeyEvent("ArrowDown")
private val j = KeyEvent("j")

private val a = KeyEvent("a")
private val d = KeyEvent("d")
private val s = KeyEvent("s")
private val q = KeyEvent("q")

internal fun Modifier.onTodoKeyEvent(
    mode: InputMode,
    onModeChange: (InputMode) -> Unit,
    onMove: (delta: Int) -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onSync: () -> Unit,
    onAdd: (title: String) -> Unit,
): Modifier = onKeyEvent { event ->
    when (mode) {
        is InputMode.Browsing -> when (event) {
            ArrowUp, k -> onMove(-1)
            ArrowDown, j -> onMove(1)
            Enter, Space -> onToggle()
            d -> onDelete()
            s -> onSync()
            a -> onModeChange(InputMode.AddingItem())
            q, Escape -> exitProcess(0)
            else -> return@onKeyEvent false
        }
        is InputMode.AddingItem -> when {
            event == Enter -> {
                onAdd(mode.buffer)
                onModeChange(InputMode.Browsing)
            }
            event == Escape -> onModeChange(InputMode.Browsing)
            event == Backspace -> onModeChange(InputMode.AddingItem(mode.buffer.dropLast(1)))
            event.key.length == 1 && !event.ctrl && !event.alt ->
                onModeChange(InputMode.AddingItem(mode.buffer + event.key))
            else -> return@onKeyEvent false
        }
    }
    true
}
