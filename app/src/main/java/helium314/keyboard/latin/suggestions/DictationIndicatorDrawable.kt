// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.graphics.withTranslation
import kotlin.math.min

internal class DictationIndicatorDrawable(
    iconColor: Int,
    statusColor: Int,
    private val strokeWidth: Float,
) : Drawable() {
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = iconColor
        style = Paint.Style.FILL
    }
    private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = iconColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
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
        iconStrokePaint.strokeWidth = (strokeWidth / scale).coerceAtLeast(1f)
        canvas.withTranslation(left, top) {
            canvas.scale(scale, scale)
            val centerX = 23f
            canvas.drawRoundRect(RectF(centerX - 3.5f, 8f, centerX + 3.5f, 25f), 3.5f, 3.5f, iconFillPaint)
            canvas.drawArc(RectF(centerX - 8f, 14f, centerX + 8f, 30f), 0f, 180f, false, iconStrokePaint)
            canvas.drawLine(centerX, 30f, centerX, 36f, iconStrokePaint)
            canvas.drawLine(centerX - 5f, 36f, centerX + 5f, 36f, iconStrokePaint)
            canvas.drawArc(RectF(10f, 16f, 20f, 32f), -55f, 110f, false, iconStrokePaint)
            canvas.drawArc(RectF(3f, 10f, 20f, 38f), -55f, 110f, false, iconStrokePaint)
            for (x in listOf(34f, 41f)) {
                for (y in listOf(18f, 25f)) {
                    canvas.drawRoundRect(RectF(x, y, x + 4f, y + 4f), 1.2f, 1.2f, iconFillPaint)
                }
            }
            canvas.drawCircle(42f, 6f, 3.2f, statusPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        iconFillPaint.alpha = alpha
        iconStrokePaint.alpha = alpha
        statusPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        iconFillPaint.colorFilter = colorFilter
        iconStrokePaint.colorFilter = colorFilter
        statusPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
