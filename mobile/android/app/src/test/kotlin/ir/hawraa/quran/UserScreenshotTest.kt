package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.auth.Account
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.user.UserContent
import ir.hawraa.quran.ui.screens.user.UserUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The user page in all three locales, signed in and signed out.
 *
 * The captures are the locale gate — `values/` is Persian, so a missing `values-ar` key would
 * render Persian inside an Arabic page and only a picture would show it — and the click tests are
 * the contract: the session card must actually reach the repository's sign-out, and the closed
 * gate must offer a way back to sign in.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class UserScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val account = Account(
        userId = "usr_7f3a9c21",
        email = "syd@example.com",
        displayName = "سید",
    )

    private fun signedIn() = UserUiState(
        auth = AuthState.SignedIn(account),
        totalSessions = 42,
        totalSeconds = 7_380,
        pagesTouched = 315,
        streakDays = 6,
        presetsCount = 4,
    )

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun stage(
        language: AppLanguage,
        theme: ThemeMode,
        state: UserUiState,
        name: String,
        onSignOut: () -> Unit = {},
        onSignIn: () -> Unit = {},
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    CompositionLocalProvider(
                        LocalMotionPreference provides MotionPreference.Reduced,
                    ) {
                        TestShell(selected = "home") {
                            UserContent(
                                state = state,
                                onBack = {},
                                onSignOut = onSignOut,
                                onSignIn = onSignIn,
                            )
                        }
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun user_signed_in_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, signedIn(), "user-signed-in-fa.png")

    @Test
    fun user_signed_in_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, signedIn(), "user-signed-in-en.png")

    @Test
    fun user_signed_in_ar() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, signedIn(), "user-signed-in-ar.png")

    @Test
    fun user_signed_in_dark_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.DARK, signedIn(), "user-signed-in-dark-fa.png")

    @Test
    fun user_signed_out_fa() =
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            UserUiState(auth = AuthState.SignedOut),
            "user-signed-out-fa.png",
        )

    @Test
    fun the_session_card_reaches_sign_out() {
        var clicks = 0
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            signedIn(),
            "user-sign-out-click.png",
            onSignOut = { clicks++ },
        )
        composeRule.onNodeWithTag("user_sign_out").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun a_signed_out_page_offers_sign_in() {
        var clicks = 0
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            UserUiState(auth = AuthState.SignedOut),
            "user-sign-in-click.png",
            onSignIn = { clicks++ },
        )
        composeRule.onNodeWithTag("user_sign_in").performClick()
        assertEquals(1, clicks)
    }
}
