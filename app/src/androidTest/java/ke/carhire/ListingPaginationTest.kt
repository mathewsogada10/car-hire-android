package ke.carhire

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import ke.carhire.ui.components.Pagination
import ke.carhire.ui.components.rememberListingPage
import org.junit.Rule
import org.junit.Test

class ListingPaginationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun navigationUsesTenRowsHidesUnavailableDirectionsResetsAndClamps() {
        var total by mutableIntStateOf(0)
        var filter by mutableStateOf("")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        val page = rememberListingPage(total, filter)
                        Column {
                            Text(
                                page.items((1..total).toList()).joinToString(","),
                                Modifier.testTag("visible-rows"),
                            )
                            Pagination(page)
                        }
                    }
                }
            }
            for (count in listOf(0, 1, 10, 11, 20, 21)) {
                compose.runOnIdle {
                    total = count
                    filter = count.toString()
                }
                compose.onNodeWithText("Previous").assertDoesNotExist()
                compose
                    .onNodeWithTag("visible-rows")
                    .assertTextEquals((1..minOf(count, 10)).joinToString(","))
                if (count <= 10) compose.onNodeWithText("Next").assertDoesNotExist()
                else {
                    compose.onNodeWithText("Next").performClick()
                    compose.onNodeWithText("Previous").assertExists()
                    compose
                        .onNodeWithTag("visible-rows")
                        .assertTextEquals((11..minOf(count, 20)).joinToString(","))
                    if (count <= 20) compose.onNodeWithText("Next").assertDoesNotExist()
                    else {
                        compose.onNodeWithText("Next").performClick()
                        compose.onNodeWithTag("visible-rows").assertTextEquals("21")
                        compose.onNodeWithText("Next").assertDoesNotExist()
                        compose.runOnIdle { total = 20 }
                        compose
                            .onNodeWithTag("visible-rows")
                            .assertTextEquals((11..20).joinToString(","))
                        compose.runOnIdle { filter = "new criteria" }
                        compose
                            .onNodeWithTag("visible-rows")
                            .assertTextEquals((1..10).joinToString(","))
                    }
                }
            }
        }
    }
}
