// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens.gesturedata

import helium314.keyboard.latin.BuildConfig
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@RunWith(RobolectricTestRunner::class)
class GestureFileProviderTest {
    @Test fun authorityIsSpecificToApplicationId() {
        assertEquals(BuildConfig.APPLICATION_ID + ".provider", GestureFileProvider.AUTHORITY)
        assertNotEquals("helium314.keyboard.provider", GestureFileProvider.AUTHORITY)
    }
}
