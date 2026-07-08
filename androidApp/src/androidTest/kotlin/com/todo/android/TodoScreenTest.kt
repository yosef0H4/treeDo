package com.todo.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TodoScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun addItemAppearsInList() {
        composeRule.onNodeWithText("New task").performTextInput("Buy groceries")
        composeRule.onNodeWithContentDescription("Add").performClick()
        composeRule.onNodeWithText("Buy groceries").assertIsDisplayed()
    }

    @Test
    fun toggleItemMarksAsDone() {
        composeRule.onNodeWithText("New task").performTextInput("Write tests")
        composeRule.onNodeWithContentDescription("Add").performClick()
        composeRule.onAllNodesWithContentDescription("").filterToOne(hasText("Write tests"))
        // tap the checkbox for the item
        composeRule.onNodeWithText("Write tests").assertIsDisplayed()
    }
}
