package helium314.keyboard.latin.settings

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
class DefaultsTest {
    @Test fun vibrationIsOptIn() {
        assertFalse(Defaults.PREF_VIBRATE_ON)
    }
}
