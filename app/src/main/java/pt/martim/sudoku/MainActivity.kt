package pt.martim.sudoku

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val game = Sudoku()
    private lateinit var board: BoardView
    private lateinit var info: TextView
    private lateinit var btnPencil: Button
    private lateinit var btnUndo: Button
    private val digitButtons = ArrayList<Button>()
    private var pencil = false
    private var running = false
    private var finished = false
    private var generating = false
    private val clock = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (running && !finished && !generating) {
                game.seconds++
                updateInfo()
            }
            clock.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bg = Color.rgb(0xF3, 0xEE, 0xE2)
        window.statusBarColor = bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        val prefs = getSharedPreferences("sudoku", MODE_PRIVATE)
        val restored = game.restore(prefs.getString("game", null))
        finished = restored && game.solved()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(28, 24, 20, 0)
        }
        val title = TextView(this).apply {
            text = "Sudoku"
            setTextColor(Color.rgb(0x1E, 0x23, 0x30))
            textSize = 30f
            paint.isFakeBoldText = true
        }
        val btnNew = Button(this).apply {
            text = "Novo jogo"
            setOnClickListener { askNewGame() }
        }
        top.addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        top.addView(btnNew, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))

        info = TextView(this).apply {
            setTextColor(Color.rgb(0x55, 0x5E, 0x70))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 4)
        }

        board = BoardView(this, game)
        board.onSelect = { updateButtons() }

        val digits1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(12, 8, 12, 0) }
        val digits2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(12, 0, 12, 0) }
        for (d in 1..9) {
            val b = Button(this).apply {
                text = d.toString()
                textSize = 26f
                setOnClickListener { press(d) }
            }
            digitButtons.add(b)
            (if (d <= 5) digits1 else digits2).addView(b, LinearLayout.LayoutParams(0, 150, 1f))
        }
        val btnErase = Button(this).apply {
            text = "Apagar"
            setOnClickListener { if (game.erase(board.selected)) changed() }
        }
        digits2.addView(btnErase, LinearLayout.LayoutParams(0, 150, 1f))

        val tools = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(12, 0, 12, 0) }
        btnPencil = Button(this).apply {
            setOnClickListener { pencil = !pencil; updateButtons() }
        }
        btnUndo = Button(this).apply {
            text = "Desfazer"
            setOnClickListener { if (game.undo()) changed() }
        }
        val btnHint = Button(this).apply {
            text = "Ajuda"
            setOnClickListener { if (game.hint(board.selected)) changed() }
        }
        tools.addView(btnPencil, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.3f))
        tools.addView(btnUndo, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        tools.addView(btnHint, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        root.addView(top, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(info, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(board, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(tools, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(digits1, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(digits2, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = 40 })
        setContentView(root)

        if (restored) changed() else newGame(1)
        clock.postDelayed(tick, 1000)
    }

    private fun askNewGame() {
        AlertDialog.Builder(this)
            .setTitle("Novo jogo")
            .setItems(Sudoku.NAMES) { _, which -> newGame(which) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun newGame(diff: Int) {
        generating = true
        board.locked = true
        info.text = "A preparar um Sudoku ${Sudoku.NAMES[diff].lowercase()}…"
        Thread {
            val s = Sudoku()
            s.generate(diff)
            runOnUiThread {
                game.copyFrom(s)
                generating = false
                finished = false
                board.locked = false
                board.selected = -1
                changed()
            }
        }.start()
    }

    private fun press(d: Int) {
        if (generating || finished) return
        if (game.put(board.selected, d, pencil)) changed()
    }

    private fun changed() {
        if (!finished && !generating && game.solved()) {
            finished = true
            val m = game.seconds / 60
            val s = game.seconds % 60
            val extra = if (game.hints > 0) " (com ${game.hints} ajuda${if (game.hints > 1) "s" else ""})" else ""
            AlertDialog.Builder(this)
                .setTitle("Parabéns!")
                .setMessage("Resolveste o Sudoku ${Sudoku.NAMES[game.difficulty].lowercase()} em $m min ${s} s$extra.")
                .setPositiveButton("Novo jogo") { _, _ -> askNewGame() }
                .setNegativeButton("Fechar", null)
                .show()
        }
        board.invalidate()
        updateButtons()
        updateInfo()
    }

    private fun updateInfo() {
        if (generating) return
        val m = game.seconds / 60
        val s = game.seconds % 60
        info.text = "${Sudoku.NAMES[game.difficulty]}  ·  $m:${s.toString().padStart(2, '0')}" +
            if (finished) "  ·  Resolvido!" else ""
    }

    private fun updateButtons() {
        btnPencil.text = if (pencil) "✏ Lápis: SIM" else "✏ Lápis: não"
        btnPencil.setTextColor(if (pencil) Color.rgb(0x1F, 0x5F, 0xC8) else Color.rgb(0x33, 0x33, 0x33))
        btnUndo.isEnabled = game.canUndo()
        for (d in 1..9) {
            val left = 9 - game.placed(d)
            digitButtons[d - 1].alpha = if (left <= 0) 0.35f else 1f
        }
    }

    override fun onResume() {
        super.onResume()
        running = true
    }

    override fun onPause() {
        super.onPause()
        running = false
        if (!generating) getSharedPreferences("sudoku", MODE_PRIVATE).edit().putString("game", game.save()).apply()
    }

    override fun onDestroy() {
        super.onDestroy()
        clock.removeCallbacks(tick)
    }
}
