package ir.hawraa.quran

import ir.hawraa.quran.data.remote.redactBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The wire trace exists to explain a body the server could not parse, without writing credentials
 * to logcat. These tests pin the masking and the bound; the logger that calls it is debug-only.
 */
class RequestTraceTest {

    @Test
    fun token_password_and_email_are_masked_and_other_fields_survive() {
        val body = """{"email":"probe@example.com","password":"hunter2","model":"user","act":"login","details":{"set":{"surah":1,"ayah":2}}}"""

        val redacted = redactBody(body)

        assertFalse(redacted.contains("probe@example.com"))
        assertFalse(redacted.contains("hunter2"))
        assertTrue(redacted.contains(""""email":"***""""))
        assertTrue(redacted.contains(""""password":"***""""))
        assertTrue(redacted.contains(""""model":"user""""))
        assertTrue(redacted.contains(""""surah":1"""))
    }

    @Test
    fun a_token_nested_in_set_is_masked_too() {
        assertEquals(
            """{"details":{"set":{"token":"***","presetName":"ه"},"get":{"name":1}}}""",
            redactBody("""{"details":{"set":{"token":"eyJhbGciOiJIUzUxMiJ9.abc","presetName":"ه"},"get":{"name":1}}}"""),
        )
    }

    @Test
    fun an_escaped_quote_in_a_secret_does_not_end_the_mask_early() {
        val redacted = redactBody("""{"password":"a\"b\"c","model":"user"}""")
        assertFalse(redacted.contains("b"))
        assertEquals("""{"password":"***","model":"user"}""", redacted)
    }

    @Test
    fun truncation_happens_after_redaction_so_no_secret_leaks() {
        val secret = "s3cr3t-value-that-must-not-appear"
        val body = """{"password":"$secret","model":"preset","act":"syncPresets","details":{"set":{"note":"${"x".repeat(2000)}"}}}"""

        val redacted = redactBody(body, maxChars = 120)

        assertFalse(redacted.contains(secret))
        assertTrue(redacted.length > 120)
        assertTrue(redacted.startsWith("""{"password":"***","model":"preset""""))
        assertTrue(redacted.contains("truncated"))
    }

    @Test
    fun a_short_body_without_secrets_is_returned_verbatim() {
        val body = """{"model":"reciter","act":"gets","details":{"set":{},"get":{"key":1}}}"""
        assertEquals(body, redactBody(body))
    }
}
