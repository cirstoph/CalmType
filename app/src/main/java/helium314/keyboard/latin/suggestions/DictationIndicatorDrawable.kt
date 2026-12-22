// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.withTranslation
import kotlin.math.min

internal class DictationIndicatorDrawable(
    micDrawable: Drawable,
    iconColor: Int,
    statusColor: Int,
) : Drawable() {
    private val micDrawable = micDrawable.mutate().apply {
        DrawableCompat.setTint(this, iconColor)
    }
    private val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = statusColor
        style = Paint.Style.FILL
    }

    override fun draw(canvas: Canvas) {
        val size = min(bounds.width(), bounds.height()).toFloat()
        if (size <= 0f) return
        val scale = size / 48f
        val left = bounds.exactCenterX() - size / 2f
        val top = bounds.exactCenterY() - size / 2f
        canvas.withTranslation(left, top) {
            canvas.scale(scale, scale)
            micDrawable.setBounds(0, 0, 48, 48)
            micDrawable.draw(canvas)
            canvas.drawCircle(42f, 6f, 5f, statusPaint)
        }
    }

    override fun getIntrinsicWidth(): Int = micDrawable.intrinsicWidth

    override fun getIntrinsicHeight(): Int = micDrawable.intrinsicHeight

    override fun setAlpha(alpha: Int) {
        micDrawable.alpha = alpha
        statusPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        micDrawable.colorFilter = colorFilter
        statusPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
