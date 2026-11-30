package com.meteliksizler.oyun.game

import com.meteliksizler.oyun.data.OkeyRef
import com.meteliksizler.oyun.data.Tile

/**
 * game101.js içindeki ıstaka analizi, açılış grubu seçimi ve bitiş dizilimi
 * kurallarının saf Kotlin karşılığı. Son karar her zaman Node.js sunucusundadır.
 */
object Play101 {
    const val COLUMNS = 14
    const val SLOTS = 28

    data class RackAnalysis(
        val mode: String,
        val groups: List<List<Int>>,
        val leftovers: List<List<Int>>,
        val invalid: List<List<Int>>,
        val score: Int,
        val pairCount: Int,
    )

    data class FinishPlan(val valid: Boolean, val mode: String = "melds", val groups: List<List<Int>> = emptyList(), val reason: String = "")

    data class OpenPlan(val ok: Boolean, val event: String = "", val mode: String = "melds", val groups: List<List<Int>> = emptyList(), val error: String = "")

    data class Minimums(val points: Int, val pairs: Int)

    fun tilesByIds(hand: List<Tile>, ids: List<Int>): List<Tile> {
        val byId = hand.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    fun segments(layout: List<Int?>): List<List<Int>> = OkeyLogic.groupsFromLayout(layout, COLUMNS).filter { it.isNotEmpty() }

    fun analyzeRack(layout: List<Int?>, hand: List<Tile>, okey: OkeyRef?, mode: String): RackAnalysis {
        val groups = ArrayList<List<Int>>()
        val leftovers = ArrayList<List<Int>>()
        val invalid = ArrayList<List<Int>>()
        var score = 0
        var pairCount = 0
        for (ids in segments(layout)) {
            val tiles = tilesByIds(hand, ids)
            if (mode == "pairs") {
                if (ids.size == 1) { leftovers.add(ids); continue }
                if (ids.size != 2 || !OkeyLogic.validPair(tiles, okey)) { invalid.add(ids); continue }
                groups.add(ids); pairCount++
                continue
            }
            if (ids.size < 3) { leftovers.add(ids); continue }
            val s = OkeyLogic.scoreMeld(tiles, okey)
            if (s <= 0) { invalid.add(ids); continue }
            groups.add(ids); score += s
        }
        return RackAnalysis(mode, groups, leftovers, invalid, score, pairCount)
    }

    /** Yerleşimdeki seçili taşın bulunduğu bitişik grup. */
    fun layoutGroupForTile(layout: List<Int?>, tileId: Int): List<Int> {
        val index = layout.indexOf(tileId)
        if (index < 0) return emptyList()
        val rowStart = (index / COLUMNS) * COLUMNS
        val rowEnd = rowStart + COLUMNS - 1
        var left = index
        var right = index
        while (left > rowStart && layout[left - 1] != null) left--
        while (right < rowEnd && right + 1 < layout.size && layout[right + 1] != null) right++
        return layout.subList(left, right + 1).filterNotNull()
    }

    /** Taş tek başına mı ya da geçersiz bir grupta mı? (Aç/Bitir yalnız boştaki taşla.) */
    fun isLooseTile(layout: List<Int?>, hand: List<Tile>, okey: OkeyRef?, tileId: Int): Boolean {
        val ids = layoutGroupForTile(layout, tileId)
        if (ids.size <= 1) return true
        val tiles = tilesByIds(hand, ids)
        if (tiles.size != ids.size) return true
        if (ids.size == 2) return !OkeyLogic.validPair(tiles, okey)
        return OkeyLogic.scoreMeld(tiles, okey) <= 0
    }

    /** placeIncomingTile: taşı hedef yuvaya koyar, doluysa eskisini en yakın boşa kaydırır. */
    fun placeTile(layout: List<Int?>, tileId: Int, targetIndex: Int): List<Int?> {
        val next = layout.map { if (it == tileId) null else it }.toMutableList()
        if (targetIndex !in next.indices) return next
        if (next[targetIndex] == null) {
            next[targetIndex] = tileId
        } else {
            var empty = -1
            for (d in 1 until next.size) {
                val r = targetIndex + d
                val l = targetIndex - d
                if (r < next.size && next[r] == null) { empty = r; break }
                if (l >= 0 && next[l] == null) { empty = l; break }
            }
            if (empty < 0) empty = next.indexOf(null)
            if (empty >= 0) next[empty] = next[targetIndex]
            next[targetIndex] = tileId
        }
        return next
    }

    /** Eldeki taşlarla yerleşimi eşitler: gidenleri siler, yenileri boş yuvaya koyar. */
    fun compactLayout(layout: List<Int?>, hand: List<Tile>): List<Int?> {
        val valid = hand.map { it.id }.toSet()
        val next = layout.map { if (it != null && it in valid) it else null }.toMutableList()
        while (next.size < SLOTS) next.add(null)
        for (tile in hand) {
            if (tile.id !in next) {
                val empty = next.indexOf(null)
                if (empty >= 0) next[empty] = tile.id
            }
        }
        return next
    }

    fun selectableOpenGroups(
        mode: String,
        candidates: List<List<Int>>,
        hand: List<Tile>,
        okey: OkeyRef?,
        opened: Boolean,
        minimums: Minimums,
        preserveExact: Boolean,
    ): List<List<Int>> {
        val maxUsed = maxOf(0, hand.size - 1)
        val valid = candidates.filter { ids ->
            val t = tilesByIds(hand, ids)
            if (mode == "pairs") OkeyLogic.validPair(t, okey) else OkeyLogic.scoreMeld(t, okey) > 0
        }
        if (mode == "pairs") return valid.take(maxUsed / 2)
        val used = valid.sumOf { it.size }
        if (used <= maxUsed) return valid
        if (preserveExact) return emptyList()

        val alternatives = ArrayList<List<List<Int>>>()
        valid.forEachIndexed { gi, group ->
            if (group.size > 3) {
                group.indices.forEach { ti ->
                    val shortened = group.filterIndexed { i, _ -> i != ti }
                    if (OkeyLogic.scoreMeld(tilesByIds(hand, shortened), okey) > 0) {
                        alternatives.add(valid.mapIndexed { i, g -> if (i == gi) shortened else g })
                    }
                }
            }
            alternatives.add(valid.filterIndexed { i, _ -> i != gi })
        }
        data class Option(val groups: List<List<Int>>, val used: Int, val score: Int)
        return alternatives
            .map { gs -> Option(gs, gs.sumOf { it.size }, gs.sumOf { OkeyLogic.scoreMeld(tilesByIds(hand, it), okey) }) }
            .filter { it.groups.isNotEmpty() && it.used <= maxUsed }
            .filter { if (opened) it.score > 0 else it.score >= minimums.points }
            .sortedWith(compareByDescending<Option> { it.score }.thenByDescending { it.used }.thenBy { it.groups.size })
            .firstOrNull()?.groups ?: emptyList()
    }

    /** submitOpen101 karşılığı: hangi olay ve hangi gruplar gönderilecek? */
    fun planOpen(
        layout: List<Int?>,
        hand: List<Tile>,
        okey: OkeyRef?,
        opened: Boolean,
        openMode: String?,
        pairOnly: Boolean,
        preferredMode: String?,
        rackEdited: Boolean,
        minimums: Minimums,
    ): OpenPlan {
        var mode = when {
            opened -> if (openMode == "pairs") "pairs" else "melds"
            pairOnly -> "pairs"
            else -> preferredMode
        }
        if (mode == null) {
            val per = analyzeRack(layout, hand, okey, "melds")
            val pair = analyzeRack(layout, hand, okey, "pairs")
            mode = if (pair.pairCount >= minimums.pairs && per.score < minimums.points) "pairs" else "melds"
        }
        val analysis = analyzeRack(layout, hand, okey, mode)
        val candidates = analysis.groups
        if (candidates.isEmpty()) {
            return OpenPlan(
                false, error = if (mode == "pairs")
                    "Istakada açılabilecek geçerli çift bulunamadı. Aynı iki taşı yan yana getirin veya Çift düğmesiyle dizin."
                else
                    "Istakada açılabilecek geçerli per bulunamadı. Perleri boşluklarla ayırın veya Per düğmesiyle dizin."
            )
        }
        val groups = selectableOpenGroups(mode, candidates, hand, okey, opened, minimums, rackEdited)
        if (groups.isEmpty()) {
            return OpenPlan(
                false, error = when {
                    mode == "pairs" -> "Açılabilecek geçerli çift bulunamadı veya son taş için ıstakada yer kalmıyor."
                    rackEdited -> "Mevcut per dizilimi bütün taşları kullanıyor. Atacağınız son taşı ıstakada ayrı bırakın."
                    else -> "Açılabilecek geçerli per bulunamadı. Açılıştan sonra atılacak en az bir taş elde kalmalıdır."
                }
            )
        }
        if (!opened) {
            if (mode == "pairs" && groups.size < minimums.pairs) {
                return OpenPlan(false, error = "En az ${minimums.pairs} çift açmalısınız. Mevcut: ${groups.size}.")
            }
            if (mode == "melds") {
                val score = groups.sumOf { OkeyLogic.scoreMeld(tilesByIds(hand, it), okey) }
                if (score < minimums.points) return OpenPlan(false, error = "En az ${minimums.points} puan açmalısınız. Mevcut: $score.")
            }
        }
        return OpenPlan(true, if (opened) "add_groups_101" else "open_101", mode, groups)
    }

    private fun validateFinishGroups(
        groups: List<List<Int>>,
        remaining: List<Tile>,
        okey: OkeyRef?,
        opened: Boolean,
        minimums: Minimums,
        forcedMode: String?,
    ): FinishPlan {
        val flat = groups.flatten()
        val remainingIds = remaining.map { it.id }
        if (flat.size != remainingIds.size || flat.toSet().size != remainingIds.size || flat.any { it !in remainingIds }) {
            return FinishPlan(false, reason = "Bitirmek için seçilen son taş dışındaki bütün taşlar per veya çiftlerde kullanılmalıdır.")
        }
        val pairValid = groups.isNotEmpty() && groups.all { OkeyLogic.validPair(tilesByIds(remaining, it), okey) }
        val meldValid = groups.isNotEmpty() && groups.all { OkeyLogic.scoreMeld(tilesByIds(remaining, it), okey) > 0 }
        val modes = forcedMode?.let { listOf(it) } ?: listOf("melds", "pairs")
        for (m in modes) {
            if (m == "pairs" && !pairValid) continue
            if (m == "melds" && !meldValid) continue
            if (!opened) {
                if (m == "pairs" && groups.size < minimums.pairs) continue
                if (m == "melds" && groups.sumOf { OkeyLogic.scoreMeld(tilesByIds(remaining, it), okey) } < minimums.points) continue
            }
            return FinishPlan(true, m, groups)
        }
        return FinishPlan(false, reason = "Son taş dışındaki taşlar geçerli ve yeterli per veya çiftlerden oluşmuyor.")
    }

    fun planFinish(
        tileId: Int,
        layout: List<Int?>,
        hand: List<Tile>,
        okey: OkeyRef?,
        opened: Boolean,
        openMode: String?,
        pairOnly: Boolean,
        minimums: Minimums,
    ): FinishPlan {
        val remaining = hand.filter { it.id != tileId }
        if (remaining.isEmpty() && opened) return FinishPlan(true, if (openMode == "pairs") "pairs" else "melds", emptyList())
        val forced = when {
            pairOnly -> "pairs"
            opened -> if (openMode == "pairs") "pairs" else "melds"
            else -> null
        }
        val manualLayout = layout.map { if (it == tileId) null else it }
        val manual = validateFinishGroups(segments(manualLayout), remaining, okey, opened, minimums, forced)
        if (manual.valid) return manual

        val modes = forced?.let { listOf(it) } ?: listOf("melds", "pairs")
        for (m in modes) {
            val plans = if (m == "pairs") listOf(OkeyLogic.arrangePairs(remaining, okey))
            else listOf(OkeyLogic.arrangePerHighestScore(remaining, okey), OkeyLogic.arrangePer(remaining, okey))
            for (a in plans) {
                if (a.covered != remaining.size || a.leftovers.isNotEmpty()) continue
                val checked = validateFinishGroups(a.groups, remaining, okey, opened, minimums, m)
                if (checked.valid) return checked
            }
        }
        return FinishPlan(
            false, reason = if (opened)
                "Bitirmek için son taş dışındaki bütün taşlarınızı açtığınız türe uygun gruplara ayırın."
            else
                "Bitirmek için son taş dışındaki bütün eliniz en az ${minimums.points} puanlık perlere veya ${minimums.pairs} çifte ayrılmalıdır."
        )
    }
}
