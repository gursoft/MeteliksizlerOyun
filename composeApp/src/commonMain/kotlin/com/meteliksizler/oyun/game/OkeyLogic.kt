package com.meteliksizler.oyun.game

import com.meteliksizler.oyun.data.OkeyRef
import com.meteliksizler.oyun.data.Tile

/**
 * assets/js/okey-arranger.js ve game101.js puanlama fonksiyonlarının Kotlin karşılığı.
 * Kurallar sunucuda (okey101Rules.js) doğrulanır; burası yalnız ıstaka dizme,
 * açılış/bitiş önizlemesi ve grup seçimi içindir.
 */
object OkeyLogic {
    val COLORS = listOf("yellow", "blue", "black", "red")
    private val colorOrder = mapOf("yellow" to 0, "blue" to 1, "black" to 2, "red" to 3, "none" to 4)

    data class Arrangement(val groups: List<List<Int>>, val leftovers: List<Int>, val covered: Int, val score: Int = 0)

    fun isActualOkey(tile: Tile?, okey: OkeyRef?): Boolean =
        tile != null && okey != null && !tile.isFalseOkey && tile.color == okey.color && tile.value == okey.value

    /** Çiftlerde joker: gerçek okey veya gösterilen gösterge taşı. */
    fun isPairJoker(tile: Tile?, okey: OkeyRef?): Boolean =
        tile != null && (isActualOkey(tile, okey) || (okey != null && tile.id in okey.pairJokerIds))

    private fun normalized(tile: Tile, okey: OkeyRef?): Pair<String, Int> =
        if (tile.isFalseOkey && okey != null) okey.color to okey.value else tile.color to tile.value

    // ---------------- Puanlama (istemci önizlemesi) ----------------

    private data class NTile(val joker: Boolean, val color: String?, val value: Int)

    private fun nAnalysis(tile: Tile, okey: OkeyRef?): NTile = when {
        isActualOkey(tile, okey) -> NTile(true, null, 0)
        tile.isFalseOkey && okey != null -> NTile(false, okey.color, okey.value)
        else -> NTile(false, tile.color, tile.value)
    }

    fun scoreSet(tiles: List<Tile>, okey: OkeyRef?): Int {
        if (tiles.size < 3 || tiles.size > 4) return 0
        val n = tiles.map { nAnalysis(it, okey) }
        val fixed = n.filter { !it.joker }
        val jokers = n.size - fixed.size
        if (fixed.isEmpty()) return 0
        val value = fixed[0].value
        if (value == 0 || fixed.any { it.value != value }) return 0
        val colors = fixed.map { it.color }
        if (colors.toSet().size != colors.size) return 0
        if (jokers > 4 - colors.size) return 0
        return value * tiles.size
    }

    fun scoreRun(tiles: List<Tile>, okey: OkeyRef?): Int {
        if (tiles.size < 3 || tiles.size > 13) return 0
        val n = tiles.map { nAnalysis(it, okey) }
        val fixed = n.filter { !it.joker }
        val jokers = n.size - fixed.size
        if (fixed.isEmpty()) return 0
        val color = fixed[0].color ?: return 0
        if (fixed.any { it.color != color }) return 0
        val values = fixed.map { it.value }
        if (values.toSet().size != values.size) return 0
        var best = 0
        val length = tiles.size
        for (start in 1..(14 - length)) {
            val sequence = (start until start + length).toList()
            if (!values.all { it in sequence }) continue
            if (sequence.count { it !in values } != jokers) continue
            best = maxOf(best, sequence.sum())
        }
        return best
    }

    fun scoreMeld(tiles: List<Tile>, okey: OkeyRef?): Int = maxOf(scoreSet(tiles, okey), scoreRun(tiles, okey))

    fun validPair(tiles: List<Tile>, okey: OkeyRef?): Boolean {
        if (tiles.size != 2) return false
        if (tiles.any { isPairJoker(it, okey) }) return true
        val n = tiles.map { nAnalysis(it, okey) }
        return n[0].color == n[1].color && n[0].value == n[1].value
    }

    // ---------------- Istaka dizilimi ----------------

    fun groupsFromLayout(layout: List<Int?>, columns: Int): List<List<Int>> {
        val groups = ArrayList<List<Int>>()
        val rows = (layout.size + columns - 1) / columns
        for (row in 0 until rows) {
            val start = row * columns
            val end = minOf(layout.size, start + columns)
            var current = ArrayList<Int>()
            for (i in start until end) {
                val v = layout[i]
                if (v == null) {
                    if (current.isNotEmpty()) groups.add(current)
                    current = ArrayList()
                } else current.add(v)
            }
            if (current.isNotEmpty()) groups.add(current)
        }
        return groups
    }

    fun toLayout(arrangement: Arrangement, slotCount: Int, columns: Int): List<Int?> {
        val slots = arrayOfNulls<Int>(slotCount)
        var cursor = 0
        fun advanceToNextRow() {
            val r = cursor % columns
            if (r != 0) cursor += columns - r
        }
        fun placeGroup(group: List<Int>, needsSeparator: Boolean) {
            if (group.isEmpty() || cursor >= slotCount) return
            if (needsSeparator && cursor > 0 && slots[cursor - 1] != null) cursor++
            val remainingInRow = columns - (cursor % columns)
            if (cursor % columns != 0 && group.size > remainingInRow) advanceToNextRow()
            for (v in group) {
                if (cursor >= slotCount) break
                slots[cursor++] = v
            }
        }
        var placedAny = false
        for (g in arrangement.groups) {
            placeGroup(g, placedAny)
            placedAny = true
        }
        if (arrangement.leftovers.isNotEmpty()) {
            if (cursor in 1 until slotCount && slots[cursor - 1] != null) cursor++
            for (v in arrangement.leftovers) {
                while (cursor < slotCount && slots[cursor] != null) cursor++
                if (cursor >= slotCount) break
                slots[cursor++] = v
            }
        }
        // Taş sığmadıysa önce iki yanı boş yuvaya koy; böylece dizili perler birleşmez.
        val placed = slots.filterNotNull().toSet()
        val all = arrangement.groups.flatten() + arrangement.leftovers
        for (v in all) {
            if (v in placed) continue
            fun isolated(i: Int): Boolean {
                if (slots[i] != null) return false
                val col = i % columns
                val leftFree = col == 0 || slots[i - 1] == null
                val rightFree = col == columns - 1 || i + 1 >= slotCount || slots[i + 1] == null
                return leftFree && rightFree
            }
            var target = (0 until slotCount).firstOrNull { isolated(it) } ?: -1
            if (target < 0) target = slots.indexOfFirst { it == null }
            if (target >= 0) slots[target] = v
        }
        return slots.toList()
    }

    // ---------------- Otomatik dizme ----------------

    private class Candidate(
        val type: String,
        val mask: Int,
        val indexes: List<Int>,
        val size: Int,
        val score: Int,
        val jokerCount: Int,
    )

    private val runSequences: List<List<Int>> by lazy {
        val list = ArrayList<List<Int>>()
        // Sunucu (okey101Rules.validateRun) 13-1 dönüşüne izin vermez; yalnız 1..13 içi seriler.
        for (start in 1..11) for (end in (start + 2)..13) list.add((start..end).toList())
        list
    }

    private fun combinations(items: List<String>, choose: Int): List<List<String>> {
        val result = ArrayList<List<String>>()
        fun walk(start: Int, selected: MutableList<String>) {
            if (selected.size == choose) { result.add(selected.toList()); return }
            for (i in start..(items.size - (choose - selected.size))) {
                selected.add(items[i]); walk(i + 1, selected); selected.removeAt(selected.size - 1)
            }
        }
        walk(0, ArrayList())
        return result
    }

    private fun generateCandidates(hand: List<Tile>, okey: OkeyRef?): List<Candidate> {
        val jokers = ArrayList<Int>()
        val byKey = HashMap<String, MutableList<Int>>()
        hand.forEachIndexed { index, tile ->
            if (isActualOkey(tile, okey)) { jokers.add(index); return@forEachIndexed }
            val (c, v) = normalized(tile, okey)
            byKey.getOrPut("$c:$v") { ArrayList() }.add(index)
        }
        val unique = HashMap<Int, Candidate>()

        fun addCandidate(type: String, ordered: List<Int>, score: Int) {
            if (ordered.size < 3) return
            var mask = 0
            for (i in ordered) mask = mask or (1 shl i)
            if (mask.countOneBits() != ordered.size) return
            val cand = Candidate(type, mask, ordered.toList(), ordered.size, score, ordered.count { it in jokers })
            val cur = unique[mask]
            if (cur == null || cand.score > cur.score ||
                (cand.score == cur.score && cand.jokerCount < cur.jokerCount) ||
                (cand.score == cur.score && cand.jokerCount == cur.jokerCount && cand.type == "run")
            ) unique[mask] = cand
        }

        for (color in COLORS) {
            for (sequence in runSequences) {
                val missing = sequence.count { (byKey["$color:$it"] ?: emptyList<Int>()).isEmpty() }
                if (missing > jokers.size) continue
                fun buildRun(position: Int, usedJokers: Set<Int>, ordered: List<Int>) {
                    if (position == sequence.size) { addCandidate("run", ordered, sequence.sum()); return }
                    for (idx in byKey["$color:${sequence[position]}"] ?: emptyList()) buildRun(position + 1, usedJokers, ordered + idx)
                    for (j in jokers) if (j !in usedJokers) buildRun(position + 1, usedJokers + j, ordered + j)
                }
                buildRun(0, emptySet(), emptyList())
            }
        }

        for (value in 1..13) {
            for (size in intArrayOf(3, 4)) {
                for (intended in combinations(COLORS, size)) {
                    fun buildGroup(position: Int, usedJokers: Set<Int>, ordered: List<Int>, realCount: Int) {
                        if (position == intended.size) {
                            if (realCount > 0) addCandidate("group", ordered, value * ordered.size)
                            return
                        }
                        val color = intended[position]
                        for (idx in byKey["$color:$value"] ?: emptyList()) buildGroup(position + 1, usedJokers, ordered + idx, realCount + 1)
                        for (j in jokers) if (j !in usedJokers) buildGroup(position + 1, usedJokers + j, ordered + j, realCount)
                    }
                    buildGroup(0, emptySet(), emptyList(), 0)
                }
            }
        }
        return unique.values.toList()
    }

    private class Solve(val score: Int, val covered: Int, val quality: Int, val jokersUsed: Int, val groups: List<Candidate>)

    private fun sortLeftovers(hand: List<Tile>, used: Set<Int>, okey: OkeyRef?): List<Int> =
        hand.withIndex()
            .filter { it.index !in used }
            .sortedWith { a, b ->
                val na = normalized(a.value, okey)
                val nb = normalized(b.value, okey)
                (na.second - nb.second).takeIf { it != 0 }
                    ?: ((colorOrder[na.first] ?: 4) - (colorOrder[nb.first] ?: 4)).takeIf { it != 0 }
                    ?: (a.value.id - b.value.id)
            }
            .map { it.value.id }

    private fun arrangeInternal(hand: List<Tile>, okey: OkeyRef?, highestScore: Boolean): Arrangement {
        if (hand.isEmpty()) return Arrangement(emptyList(), emptyList(), 0)
        require(hand.size <= 30) { "Taş sayısı desteklenen sınırı aşıyor." }
        val candidates = generateCandidates(hand, okey)
        val byBit = List(hand.size) { ArrayList<Candidate>() }
        for (c in candidates) for (i in hand.indices) if (c.mask and (1 shl i) != 0) byBit[i].add(c)
        if (highestScore) byBit.forEach { list -> list.sortWith(compareByDescending<Candidate> { it.score }.thenByDescending { it.size }.thenBy { it.jokerCount }) }
        else byBit.forEach { list -> list.sortWith(compareByDescending<Candidate> { it.size }.thenBy { it.jokerCount }) }

        val memo = HashMap<Int, Solve>()
        val empty = Solve(0, 0, 0, 0, emptyList())

        fun better(a: Solve, b: Solve): Boolean = if (highestScore) {
            a.score > b.score ||
                (a.score == b.score && a.covered > b.covered) ||
                (a.score == b.score && a.covered == b.covered && a.quality > b.quality) ||
                (a.score == b.score && a.covered == b.covered && a.quality == b.quality && a.jokersUsed < b.jokersUsed)
        } else {
            when {
                a.covered != b.covered -> a.covered > b.covered
                a.quality != b.quality -> a.quality > b.quality
                a.groups.size != b.groups.size -> a.groups.size < b.groups.size
                else -> a.jokersUsed < b.jokersUsed
            }
        }

        fun solve(remaining: Int): Solve {
            if (remaining == 0) return empty
            memo[remaining]?.let { return it }
            var first = 0
            while (first < hand.size && (remaining and (1 shl first)) == 0) first++
            var best = solve(remaining and (1 shl first).inv())
            for (c in byBit[first]) {
                if ((c.mask and remaining) != c.mask) continue
                val next = solve(remaining xor c.mask)
                val attempt = Solve(
                    score = next.score + c.score,
                    covered = next.covered + c.size,
                    quality = next.quality + c.size * c.size + if (!highestScore && c.type == "run") 1 else 0,
                    jokersUsed = next.jokersUsed + c.jokerCount,
                    groups = listOf(c) + next.groups,
                )
                if (better(attempt, best)) best = attempt
            }
            memo[remaining] = best
            return best
        }

        val full = (1 shl hand.size) - 1
        val result = solve(full)
        val used = result.groups.flatMap { it.indexes }.toSet()
        return Arrangement(
            groups = result.groups.map { g -> g.indexes.map { hand[it].id } },
            leftovers = sortLeftovers(hand, used, okey),
            covered = result.covered,
            score = result.score,
        )
    }

    fun arrangePer(hand: List<Tile>, okey: OkeyRef?): Arrangement = arrangeInternal(hand, okey, highestScore = false)

    fun arrangePerHighestScore(hand: List<Tile>, okey: OkeyRef?): Arrangement = arrangeInternal(hand, okey, highestScore = true)

    fun arrangePairs(hand: List<Tile>, okey: OkeyRef?): Arrangement {
        if (hand.isEmpty()) return Arrangement(emptyList(), emptyList(), 0)
        val jokers = ArrayList<Tile>()
        val buckets = LinkedHashMap<String, Pair<Pair<String, Int>, MutableList<Tile>>>()
        for (tile in hand) {
            if (isPairJoker(tile, okey)) { jokers.add(tile); continue }
            val n = normalized(tile, okey)
            buckets.getOrPut("${n.first}:${n.second}") { n to ArrayList() }.second.add(tile)
        }
        val ordered = buckets.values.sortedWith { a, b ->
            (a.first.second - b.first.second).takeIf { it != 0 }
                ?: ((colorOrder[a.first.first] ?: 4) - (colorOrder[b.first.first] ?: 4))
        }
        val groups = ArrayList<List<Int>>()
        val singles = ArrayList<Tile>()
        for ((_, tiles) in ordered) {
            val sorted = tiles.sortedBy { it.id }.toMutableList()
            while (sorted.size >= 2) groups.add(listOf(sorted.removeAt(0).id, sorted.removeAt(0).id))
            if (sorted.size == 1) singles.add(sorted.removeAt(0))
        }
        while (singles.isNotEmpty() && jokers.isNotEmpty()) groups.add(listOf(singles.removeAt(0).id, jokers.removeAt(0).id))
        while (jokers.size >= 2) groups.add(listOf(jokers.removeAt(0).id, jokers.removeAt(0).id))
        val leftovers = singles.map { it.id } + jokers.map { it.id }
        return Arrangement(groups, leftovers, groups.size * 2)
    }
}
