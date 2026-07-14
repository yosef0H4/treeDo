package com.todo.model

object AppHints {
    val all: List<String> = listOf(
        "Skipping a task loses only 50% of the normal deadline penalty.",
        "Only the 4 nearest actionable leaf tasks appear on the main screen.",
        "Folders never gain or lose points directly.",
        "Convert a task to a task folder before adding children; task folders split points across their leaves.",
        "Deadline, rarity, and vanished status inherit from the closest parent that sets them.",
        "Selecting the same rarity again clears it back to inherited none.",
        "Clearing a deadline falls back to the parent.",
        "The Day root always keeps a concrete deadline, rarity, and repeat/vanished choice.",
        "Vanished tasks disappear after success, skip, or a missed deadline; folders only pass the setting down.",
        "Only actionable leaf tasks can succeed, skip, fail, or time out.",
        "Rotating folders expose one ordered child at a time and ignore inactive children for scoring.",
        "Move editor rows up or down to define rotation order.",
    )
}
