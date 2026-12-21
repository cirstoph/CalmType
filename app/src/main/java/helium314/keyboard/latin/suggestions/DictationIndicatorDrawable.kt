// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import kotlin.math.min

internal class DictationIndicatorDrawable(
    fillColor: Int,
    strokeColor: Int,
    private val strokeWidth: Float,
) : Drawable() {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
    }

    override fun draw(canvas: Canvas) {
        val radius = min(bounds.width(), bounds.height()) / 2f - strokeWidth / 2f
        if (radius <= 0f) return
        val centerX = bounds.exactCenterX()
        val centerY = bounds.exactCenterY()
        canvas.drawCircle(centerX, centerY, radius, fillPaint)
        if (strokeWidth > 0f) canvas.drawCircle(centerX, centerY, radius, strokePaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        strokePaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        strokePaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
