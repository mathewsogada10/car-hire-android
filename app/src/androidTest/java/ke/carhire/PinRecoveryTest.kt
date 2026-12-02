package ke.carhire

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import java.util.UUID
import ke.carhire.security.Vault
import ke.carhire.ui.lock.PinRecoveryScreen
import org.junit.*
import org.junit.Assert.*

class PinRecoveryTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var context: Context
    private lateinit var vault: Vault
    private val preferenceName = "recovery-test-${UUID.randomUUID()}"

    @Before
    fun setup() {
        context =
            object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                    super.getSharedPreferences("$preferenceName-$name", mode)
            }
        vault = Vault(context)
        vault.setPin("527491")
    }

    @After
    fun cleanup() {
        context.deleteSharedPreferences("$preferenceName-security")
    }

    @Test
    fun savedCodeResetsPinOnceRotatesCodeAndPreservesStoredSecrets() {
        vault.put("backendPassword", "saved-sync-credential")
        val first = vault.generateRecoveryCode("527491")
        assertTrue(first.matches(Regex("[A-F0-9]{8}(-[A-F0-9]{8}){3}")))
        assertThrows(IllegalArgumentException::class.java) { vault.generateRecoveryCode("wrong") }
        val latest = vault.generateRecoveryCode("527491")
        assertThrows(IllegalArgumentException::class.java) { vault.recoverPin(first, "123456") }
        val replacement = vault.recoverPin(latest.lowercase().replace("-", ""), "123456")
        assertFalse(vault.unlock("527491"))
        assertTrue(Vault(context).unlock("123456"))
        assertEquals("saved-sync-credential", vault.get("backendPassword"))
        assertThrows(IllegalArgumentException::class.java) { vault.recoverPin(latest, "654321") }
        vault.recoverPin(replacement, "654321")
        assertTrue(vault.unlock("654321"))
    }

    @Test
    fun badCodesAreThrottledAndInvalidNewPinDoesNotConsumeCode() {
        val code = vault.generateRecoveryCode("527491")
        assertThrows(IllegalArgumentException::class.java) { vault.recoverPin(code, "123") }
        repeat(5) {
            assertThrows(IllegalArgumentException::class.java) {
                vault.recoverPin("wrong", "123456")
            }
        }
        val blocked =
            assertThrows(IllegalArgumentException::class.java) {
                Vault(context).recoverPin(code, "123456")
            }
        assertTrue(blocked.message!!.contains("five minutes"))
        context
            .getSharedPreferences("security", Context.MODE_PRIVATE)
            .edit()
            .putLong("blockedUntil", 0)
            .commit()
        vault.recoverPin(code, "123456")
        assertTrue(vault.unlock("123456"))
    }

    @Test
    fun forgottenPinScreenValidatesAndRequiresSavingTheReplacementCode() {
        val code = vault.generateRecoveryCode("527491")
        var recovered = false
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme { PinRecoveryScreen(activity, vault, {}, { recovered = true }) }
                }
            }
            compose.onNodeWithText("Recovery code").performTextInput(code)
            compose.onNodeWithText("New PIN").performTextInput("123456")
            compose.onNodeWithText("Confirm new PIN").performTextInput("654321")
            compose.onNodeWithText("Reset PIN with recovery code").performScrollTo().performClick()
            compose.onNodeWithText("PINs do not match").assertExists()
            compose.onNodeWithText("Confirm new PIN").performTextReplacement("123456")
            compose.onNodeWithText("Reset PIN with recovery code").performScrollTo().performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText("Save your recovery code")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText("Done").assertIsNotEnabled()
            assertFalse(recovered)
            compose.onNodeWithContentDescription("I saved this code somewhere safe").performClick()
            compose.onNodeWithText("Done").performClick()
            compose.runOnIdle { assertTrue(recovered) }
            assertTrue(vault.unlock("123456"))
        }
    }
}
