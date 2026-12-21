package ir.hawraa.quran

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * A reinstall must always reach the gate. The account lives outside the backed-up settings file,
 * and both backup-rule generations have to say so — an API-31-only exemption would still restore
 * the token on older phones.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupRulesTest {

    private fun excludedRootPaths(xmlRes: Int): Set<String> {
        val parser = ApplicationProvider.getApplicationContext<Application>().resources.getXml(xmlRes)
        val paths = mutableSetOf<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "exclude") {
                val domain = parser.getAttributeValue(null, "domain")
                val path = parser.getAttributeValue(null, "path")
                if (domain == "root" && path != null) paths += path
            }
            event = parser.next()
        }
        return paths
    }

    @Test
    fun identity_store_is_excluded_from_auto_backup() {
        val identity = "files/datastore/hawraa_identity.preferences_pb"
        assertTrue("API 30 and below must not restore the token", identity in excludedRootPaths(R.xml.backup_rules))
        assertTrue("API 31+ must not restore the token", identity in excludedRootPaths(R.xml.data_extraction_rules))
    }
}
