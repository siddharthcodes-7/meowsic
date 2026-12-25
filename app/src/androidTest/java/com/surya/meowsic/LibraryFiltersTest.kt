package com.surya.meowsic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.surya.meowsic.presentation.library.LibraryFilters
import org.junit.Rule
import org.junit.Test

class LibraryFiltersTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactRowKeepsBothPrimaryFiltersAndCanClearOfflineSelection() {
        val filter = mutableStateOf<String?>(null)
        val expanded = mutableStateOf(false)
        compose.setContent {
            Box(Modifier.width(320.dp)) {
                LibraryFilters(filter.value, expanded.value) {
                    filter.value = it
                    expanded.value = false
                }
            }
        }
        compose.onNodeWithText("Playlists").assertIsDisplayed().performClick()
        compose.onNodeWithText("Playlists").assertIsSelected()
        compose.onNodeWithText("Artists").assertIsDisplayed()
        compose.onNodeWithText("Albums").assertDoesNotExist()
        compose.onNodeWithText("Downloaded").assertDoesNotExist()
        compose.runOnIdle { expanded.value = true }
        compose.onNodeWithText("Albums").assertIsDisplayed()
        compose.onNodeWithText("Downloaded").assertIsDisplayed().performClick()
        compose.onNodeWithText("Downloaded").assertIsSelected()
        compose.onNodeWithContentDescription("Clear filter").performClick()
        compose.onNodeWithText("Playlists").assertIsNotSelected()
        compose.onNodeWithText("Artists").assertIsNotSelected()
    }
}
