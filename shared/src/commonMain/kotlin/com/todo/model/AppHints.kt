package com.todo.model

object AppHints {
    val all: List<String> = listOf(
        "Skipping a task loses only 50% of the normal timeout penalty.",
        "Only the 4 nearest actionable leaf tasks appear on the main screen.",
        "Folders never gain or lose points directly.",
        "Convert a task to a task folder before adding children; task folders split points across their leaves.",
        "Timeout, rarity, and vanished status inherit from the closest parent that sets them.",
        "Selecting the same rarity again clears it back to inherited none.",
        "Clearing a timeout removes the explicit override and falls back to the parent.",
        "The Day root always keeps a concrete timeout, rarity, and repeat/vanished choice.",
        "Vanished tasks disappear after success, skip, or timeout; folders only pass the setting down.",
        "Only actionable leaf tasks can succeed, skip, fail, or time out.",
        "Rotating folders expose one ordered child at a time and ignore inactive children for scoring.",
        "Move editor rows up or down to define rotation order.",
    )
}
