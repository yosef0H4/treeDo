package com.todo.model

object AppHints {
    val all: List<String> = listOf(
        "Skipping a task loses only 50% of the normal timeout penalty.",
        "Only the 4 nearest actionable leaf tasks appear on the main screen.",
        "Folders never gain or lose points directly.",
        "A task with children acts like an internal task-folder for scoring.",
        "Timeout and rarity inherit from the closest parent that sets them.",
        "Selecting the same rarity again clears it back to inherited none.",
        "Clearing a timeout removes the explicit override and falls back to the parent.",
        "The Day root always keeps a concrete timeout and rarity.",
        "Only actionable leaf tasks can succeed, skip, fail, or time out.",
        "Rotating folders expose one ordered child at a time and ignore inactive children for scoring.",
        "Move editor rows up or down to define rotation order.",
    )
}
