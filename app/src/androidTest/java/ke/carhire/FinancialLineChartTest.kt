package ke.carhire

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import java.time.YearMonth
import ke.carhire.domain.model.FinancialMonth
import ke.carhire.ui.components.FinancialChartSeries
import ke.carhire.ui.components.FinancialLineChart
import org.junit.Rule
import org.junit.Test

class FinancialLineChartTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun tappingPointsShowsExactAmountsIncludingLossesAndOverlappingZeros() {
        var months by
            mutableStateOf(
                listOf(
                    FinancialMonth(YearMonth.of(2026, 1), 250099, 300000),
                    FinancialMonth(YearMonth.of(2026, 2), 0, 0),
                    FinancialMonth(YearMonth.of(2026, 3), -125099, 999),
                )
            )
        var selected by mutableStateOf(FinancialChartSeries.entries.toSet())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            FinancialLineChart(months, selected) { selected = it }
                        }
                    }
                }
            }
            val chart = compose.onNodeWithTag("financial-line-chart")
            chart.performTouchInput { click(Offset(width * 0.15f, height * 0.5f)) }
            compose.onNodeWithText("2026-01 | Monthly totals (KES)").assertExists()
            compose
                .onNodeWithText("Payments received, net refunds (solid): KES 2,500.99")
                .assertExists()
            compose.onNodeWithText("Paid expenses (dashed): KES 3,000.00").assertExists()
            compose.onNodeWithText("Net profit, cash basis (dotted): KES -499.01").assertExists()
            chart.performTouchInput { click(Offset(width * 0.95f, height * 0.5f)) }
            compose.onNodeWithText("2026-03 | Monthly totals (KES)").assertExists()
            compose
                .onNodeWithText("Payments received, net refunds (solid): KES -1,250.99")
                .assertExists()
            compose.onNodeWithText("Net profit, cash basis (dotted): KES -1,260.98").assertExists()
            compose.onNodeWithText("Previous month").performScrollTo().performClick()
            compose.onNodeWithText("2026-02 | Monthly totals (KES)").assertExists()
            compose
                .onNodeWithText("Payments received, net refunds (solid): KES 0.00")
                .assertExists()
            compose.onNodeWithText("Paid expenses (dashed): KES 0.00").assertExists()
            compose.onNodeWithText("Net profit, cash basis (dotted): KES 0.00").assertExists()
            compose.runOnIdle { selected = setOf(FinancialChartSeries.Expenses) }
            compose
                .onNodeWithText("Payments received, net refunds (solid): KES 0.00")
                .assertDoesNotExist()
            compose.onNodeWithText("Paid expenses (dashed): KES 0.00").assertExists()
            compose.runOnIdle { months = listOf(FinancialMonth(YearMonth.of(2030, 7), 12345, 234)) }
            compose.onNodeWithTag("chart-point-details").assertDoesNotExist()
            chart.performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.onNodeWithText("2030-07 | Monthly totals (KES)").assertExists()
            compose.onNodeWithText("Paid expenses (dashed): KES 2.34").assertExists()
            compose.onNodeWithText("Previous month").assertIsNotEnabled()
            compose.onNodeWithText("Next month").assertIsNotEnabled()
            compose.onNodeWithText("Close point details").performScrollTo().performClick()
            compose.onNodeWithTag("chart-point-details").assertDoesNotExist()
            chart.performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.runOnIdle { selected = emptySet() }
            compose.onNodeWithTag("financial-line-chart").assertDoesNotExist()
            compose.onNodeWithTag("chart-point-details").assertDoesNotExist()
        }
    }
}
