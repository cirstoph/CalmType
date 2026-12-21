// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.R
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DictationIndicatorDrawableTest {
    @Test fun drawsOriginalMicAndLargerStatusDot() {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val mic = ContextCompat.getDrawable(context, R.drawable.ic_mic_action_bar)!!
        val drawable = DictationIndicatorDrawable(mic, Color.BLUE, Color.RED)
        drawable.setBounds(0, 0, 96, 96)

        drawable.draw(Canvas(bitmap))

        assertEquals(Color.BLUE, bitmap.getPixel(48, 32))
        assertEquals(Color.RED, bitmap.getPixel(84, 12))
        assertEquals(Color.RED, bitmap.getPixel(92, 12))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(68, 36))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(4, 48))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
    }
}
