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
import ke.carhire.ui.screens.RecordListScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ListingPaginationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun multiFieldFiltersStartCollapsedAndMakeRoomWithoutChangingResults() {
        var kind by mutableStateOf("hires")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        key(kind) {
                            var query by remember { mutableStateOf("") }
                            var status by remember { mutableStateOf("") }
                            var from by remember { mutableStateOf("") }
                            var to by remember { mutableStateOf("") }
                            Column {
                                RecordListScreen(
                                    kind,
                                    (1..15).map {
                                        LocalRecord(
                                            "row-$it",
                                            kind,
                                            payload =
                                                """{"name":"Chosen $it","date":"2026-01-02","plannedStart":"2026-01-02T07:00:00Z","plannedEnd":"2026-01-03T07:00:00Z","status":"Booked","chargeMinor":10000}""",
                                        )
                                    },
                                    query,
                                    { query = it },
                                    status,
                                    { status = it },
                                    from,
                                    { from = it },
                                    to,
                                    { to = it },
                                    "",
                                    {},
                                    {},
                                    {},
                                )
                            }
                        }
                    }
                }
            }
            compose.onNodeWithText("Search records").assertDoesNotExist()
            val collapsedHeight =
                compose.onNodeWithTag("record-list").fetchSemanticsNode().boundsInRoot.height
            compose.onNodeWithTag("filter-toggle").performClick()
            val expandedHeight =
                compose.onNodeWithTag("record-list").fetchSemanticsNode().boundsInRoot.height
            assertTrue(collapsedHeight > expandedHeight)
            compose.onNodeWithText("Search records").performTextReplacement("Chosen 1")
            compose.onNodeWithTag("filter-toggle").performClick()
            compose.onNodeWithText("Search records").assertDoesNotExist()
            compose.onNodeWithTag("filter-summary").assertTextEquals("Search: Chosen 1")
            compose
                .onNodeWithTag("filtered-total")
                .assertTextContains("7 matching records", substring = true)
            compose.onNodeWithTag("filter-toggle").performClick()
            compose.onNodeWithText("Search records").assertTextContains("Chosen 1")
            compose.onNodeWithText("Clear").performClick()
            compose.onNodeWithTag("filter-summary").assertTextEquals("All records")
            compose.onNodeWithTag("filter-toggle").performClick()
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("11-15 of 15 | Page 2 of 2").assertIsDisplayed()
            for (page in listOf("payments", "expenses", "maintenance", "readings", "damages")) {
                compose.runOnIdle { kind = page }
                compose.onNodeWithTag("filter-toggle").assertExists()
                compose.onNodeWithText("Search records").assertDoesNotExist()
            }
            for (page in listOf("customers", "vehicles")) {
                compose.runOnIdle { kind = page }
                compose.onNodeWithTag("filter-toggle").assertDoesNotExist()
                compose.onNodeWithText("Search records").assertIsDisplayed()
            }
        }
    }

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
