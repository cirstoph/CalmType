// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DictationIndicatorDrawableTest {
    @Test fun drawsMicAndStatusDotWithoutBackgroundCircle() {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val drawable = DictationIndicatorDrawable(Color.BLUE, Color.RED, 4f)
        drawable.setBounds(0, 0, 96, 96)

        drawable.draw(Canvas(bitmap))

        assertEquals(Color.BLUE, bitmap.getPixel(46, 20))
        assertEquals(Color.RED, bitmap.getPixel(84, 12))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(4, 48))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
    }
}
