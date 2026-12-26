package dev.bot
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import kotlin.math.*

class Blob : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8702A.toInt() }
    private val path = Path()
    private val tick = Runnable { invalidateSelf() }

    override fun draw(c: Canvas) {
        val t = SystemClock.uptimeMillis() / 1000.0
        val r = min(bounds.width(), bounds.height()) / 2f
        val pts = (0 until 8).map { i ->
            val size = r * (0.91 + 0.06 * sin(t * 2.3 + i * 1.9) + 0.03 * sin(t * 3.7 + i * 3.1))
            val angle = i * PI / 4
            PointF(bounds.exactCenterX() + (size * cos(angle)).toFloat(), bounds.exactCenterY() + (size * sin(angle)).toFloat())
        }
        fun mid(i: Int) = PointF((pts[i].x + pts[(i + 1) % 8].x) / 2, (pts[i].y + pts[(i + 1) % 8].y) / 2)
        path.reset()
        path.moveTo(mid(7).x, mid(7).y)
        for (i in 0 until 8) path.quadTo(pts[i].x, pts[i].y, mid(i).x, mid(i).y)
        c.drawPath(path, paint)
        unscheduleSelf(tick)
        scheduleSelf(tick, SystemClock.uptimeMillis() + 50)
    }
    override fun setAlpha(a: Int) { paint.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { paint.colorFilter = f }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
