package pt.martim.sudoku

import kotlin.random.Random

/** Regras e estado de um Sudoku 9 x 9. Casas numeradas de 0 a 80 (linha * 9 + coluna). */
class Sudoku {
    val given = BooleanArray(81)
    val value = IntArray(81)
    val notes = IntArray(81)        // bit d (1..9) ligado = hipótese d escrita a lápis
    val solution = IntArray(81)
    var difficulty = 1
    var seconds = 0L
    var hints = 0

    private val history = ArrayList<IntArray>()

    companion object {
        val NAMES = arrayOf("Fácil", "Médio", "Difícil")
        private const val ALL = 0x3FE   // bits 1..9

        fun peers(i: Int): IntArray {
            val r = i / 9
            val c = i % 9
            val out = LinkedHashSet<Int>()
            for (k in 0 until 9) { out.add(r * 9 + k); out.add(k * 9 + c) }
            val br = r / 3 * 3
            val bc = c / 3 * 3
            for (dr in 0 until 3) for (dc in 0 until 3) out.add((br + dr) * 9 + bc + dc)
            out.remove(i)
            return out.toIntArray()
        }

        val PEERS: Array<IntArray> = Array(81) { peers(it) }

        private fun candidates(g: IntArray, i: Int): Int {
            var used = 0
            for (p in PEERS[i]) used = used or (1 shl g[p])
            return ALL and used.inv()
        }

        /** Conta soluções até 'limit'. Altera g durante a procura e repõe no fim. */
        private fun count(g: IntArray, limit: Int): Int {
            var best = -1
            var bestCand = 0
            var bestN = 10
            for (i in 0 until 81) {
                if (g[i] != 0) continue
                val cand = candidates(g, i)
                val n = Integer.bitCount(cand)
                if (n == 0) return 0
                if (n < bestN) { best = i; bestCand = cand; bestN = n; if (n == 1) break }
            }
            if (best < 0) return 1
            var total = 0
            for (d in 1..9) {
                if ((bestCand and (1 shl d)) == 0) continue
                g[best] = d
                total += count(g, limit - total)
                g[best] = 0
                if (total >= limit) break
            }
            return total
        }

        private fun fill(g: IntArray, rnd: Random): Boolean {
            var best = -1
            var bestCand = 0
            var bestN = 10
            for (i in 0 until 81) {
                if (g[i] != 0) continue
                val cand = candidates(g, i)
                val n = Integer.bitCount(cand)
                if (n == 0) return false
                if (n < bestN) { best = i; bestCand = cand; bestN = n }
            }
            if (best < 0) return true
            val digits = (1..9).filter { (bestCand and (1 shl it)) != 0 }.shuffled(rnd)
            for (d in digits) {
                g[best] = d
                if (fill(g, rnd)) return true
            }
            g[best] = 0
            return false
        }
    }

    fun generate(diff: Int, rnd: Random = Random) {
        val g = IntArray(81)
        fill(g, rnd)
        g.copyInto(solution)
        val target = when (diff) { 0 -> 38; 1 -> 31; else -> 25 }
        var givens = 81
        for (i in (0 until 81).shuffled(rnd)) {
            if (givens <= target) break
            val keep = g[i]
            g[i] = 0
            if (count(g.copyOf(), 2) != 1) g[i] = keep else givens--
        }
        for (i in 0 until 81) {
            given[i] = g[i] != 0
            value[i] = g[i]
            notes[i] = 0
        }
        difficulty = diff
        seconds = 0
        hints = 0
        history.clear()
    }

    fun copyFrom(o: Sudoku) {
        o.given.copyInto(given); o.value.copyInto(value); o.notes.copyInto(notes); o.solution.copyInto(solution)
        difficulty = o.difficulty; seconds = o.seconds; hints = o.hints
        history.clear()
    }

    private fun remember() {
        history.add(value.copyOf() + notes.copyOf())
        if (history.size > 300) history.removeAt(0)
    }

    fun canUndo() = history.isNotEmpty()

    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val s = history.removeAt(history.size - 1)
        for (i in 0 until 81) { value[i] = s[i]; notes[i] = s[81 + i] }
        return true
    }

    /** Escreve d na casa i: a lápis (hipótese pequena) ou a caneta (número final). */
    fun put(i: Int, d: Int, pencil: Boolean): Boolean {
        if (i < 0 || given[i]) return false
        if (pencil) {
            if (value[i] != 0) return false
            remember()
            notes[i] = notes[i] xor (1 shl d)
            return true
        }
        remember()
        if (value[i] == d) {
            value[i] = 0
        } else {
            value[i] = d
            notes[i] = 0
            clearNotes(i, d)
        }
        return true
    }

    /** Ao escrever um número, apaga essa hipótese na linha, na coluna e no quadrado. */
    private fun clearNotes(i: Int, d: Int) {
        val mask = (1 shl d).inv()
        for (p in PEERS[i]) notes[p] = notes[p] and mask
    }

    fun erase(i: Int): Boolean {
        if (i < 0 || given[i] || (value[i] == 0 && notes[i] == 0)) return false
        remember()
        value[i] = 0
        notes[i] = 0
        return true
    }

    fun hint(i: Int): Boolean {
        if (i < 0 || given[i] || value[i] == solution[i]) return false
        remember()
        value[i] = solution[i]
        notes[i] = 0
        clearNotes(i, solution[i])
        hints++
        return true
    }

    fun conflict(i: Int): Boolean {
        val v = value[i]
        if (v == 0) return false
        return PEERS[i].any { value[it] == v }
    }

    fun placed(d: Int) = value.count { it == d }

    fun solved() = (0 until 81).all { value[it] == solution[it] }

    fun save(): String {
        val sb = StringBuilder()
        sb.append(difficulty).append(';').append(seconds).append(';').append(hints).append(';')
        for (i in 0 until 81) sb.append(solution[i])
        sb.append(';')
        for (i in 0 until 81) sb.append(if (given[i]) '1' else '0')
        sb.append(';')
        for (i in 0 until 81) sb.append(value[i])
        sb.append(';')
        sb.append(notes.joinToString(","))
        return sb.toString()
    }

    fun restore(s: String?): Boolean {
        if (s == null) return false
        return try {
            val p = s.split(';')
            if (p.size != 7) return false
            val n = p[6].split(',').map { it.toInt() }
            if (p[3].length != 81 || p[4].length != 81 || p[5].length != 81 || n.size != 81) return false
            difficulty = p[0].toInt(); seconds = p[1].toLong(); hints = p[2].toInt()
            for (i in 0 until 81) {
                solution[i] = p[3][i] - '0'
                given[i] = p[4][i] == '1'
                value[i] = p[5][i] - '0'
                notes[i] = n[i]
            }
            history.clear()
            true
        } catch (e: Exception) {
            false
        }
    }
}
