package pt.martim.sudoku

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

class BoardView(context: Context, private val game: Sudoku) : View(context) {
    var selected = -1
    var onSelect: (() -> Unit)? = null
    var locked = false

    private val paper = Color.rgb(0xFB, 0xF7, 0xEE)
    private val ink = Color.rgb(0x1E, 0x23, 0x30)
    private val pen = Color.rgb(0x1F, 0x5F, 0xC8)
    private val bad = Color.rgb(0xD6, 0x33, 0x3F)

    private val fill = Paint()
    private val thin = Paint().apply { color = Color.rgb(0xB9, 0xB2, 0xA3); strokeWidth = 2f }
    private val thick = Paint().apply { color = ink; strokeWidth = 5f }
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.rgb(0x55, 0x5E, 0x70) }

    private var cell = 0f
    private var ox = 0f
    private var oy = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val size = min(w, h) - 24f
        cell = size / 9f
        ox = (w - size) / 2f
        oy = (h - size) / 2f
    }

    override fun onDraw(c: Canvas) {
        val size = cell * 9
        fill.color = paper
        c.drawRect(ox, oy, ox + size, oy + size, fill)

        val sel = selected
        val selVal = if (sel >= 0) game.value[sel] else 0
        for (i in 0 until 81) {
            val r = i / 9
            val col = i % 9
            val x = ox + col * cell
            val y = oy + r * cell
            var bg = 0
            if (sel >= 0) {
                val sr = sel / 9
                val sc = sel % 9
                if (r == sr || col == sc || (r / 3 == sr / 3 && col / 3 == sc / 3)) bg = Color.rgb(0xEC, 0xE6, 0xD8)
                if (selVal != 0 && game.value[i] == selVal) bg = Color.rgb(0xCF, 0xE0, 0xF7)
                if (i == sel) bg = Color.rgb(0xA9, 0xC8, 0xF2)
            }
            if (bg != 0) { fill.color = bg; c.drawRect(x, y, x + cell, y + cell, fill) }

            val v = game.value[i]
            if (v != 0) {
                num.textSize = cell * 0.62f
                num.typeface = if (game.given[i]) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                num.color = when {
                    game.conflict(i) -> bad
                    game.given[i] -> ink
                    else -> pen
                }
                c.drawText(v.toString(), x + cell / 2, y + cell / 2 - (num.ascent() + num.descent()) / 2, num)
            } else if (game.notes[i] != 0) {
                small.textSize = cell * 0.27f
                val t = cell / 3
                for (d in 1..9) {
                    if ((game.notes[i] and (1 shl d)) == 0) continue
                    val nx = x + ((d - 1) % 3) * t + t / 2
                    val ny = y + ((d - 1) / 3) * t + t / 2 - (small.ascent() + small.descent()) / 2
                    small.color = if (selVal == d) pen else Color.rgb(0x55, 0x5E, 0x70)
                    c.drawText(d.toString(), nx, ny, small)
                }
            }
        }
        for (k in 0..9) {
            val p = if (k % 3 == 0) thick else thin
            c.drawLine(ox + k * cell, oy, ox + k * cell, oy + size, p)
            c.drawLine(ox, oy + k * cell, ox + size, oy + k * cell, p)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (locked) return true
        if (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE) {
            val col = ((e.x - ox) / cell).toInt()
            val r = ((e.y - oy) / cell).toInt()
            if (e.x >= ox && e.y >= oy && col in 0..8 && r in 0..8) {
                val i = r * 9 + col
                if (i != selected) {
                    selected = i
                    onSelect?.invoke()
                    invalidate()
                }
            }
        }
        return true
    }
}
