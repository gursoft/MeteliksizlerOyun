package com.meteliksizler.oyun.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

sealed interface DragSource {
    data class Rack(val tileId: Int, val slot: Int) : DragSource
    data object Deck : DragSource
    data object Discard : DragSource
}

sealed interface DropTarget {
    data class Slot(val index: Int) : DropTarget
    data object DiscardZone : DropTarget
    data object FinishZone : DropTarget
    data class Meld(val id: Int) : DropTarget
}

/**
 * Masa üzerindeki sürükle-bırak durumu. Bütün dikdörtgenler oyun kökü
 * (root Box) koordinatlarındadır.
 */
class DragState {
    var source by mutableStateOf<DragSource?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var hover by mutableStateOf<DropTarget?>(null)
        private set

    var rootOrigin: Offset = Offset.Zero
    val slotRects = HashMap<Int, Rect>()
    val meldRects = HashMap<Int, Rect>()
    var discardRect: Rect? = null
    var finishRect: Rect? = null
    var deckRect: Rect? = null
    var sideRect: Rect? = null

    fun toLocal(rootRect: Rect): Rect = rootRect.translate(-rootOrigin)

    fun start(src: DragSource, at: Offset) {
        source = src
        pointer = at
        hover = hitTest(at)
    }

    fun move(delta: Offset) {
        if (source == null) return
        pointer += delta
        hover = hitTest(pointer)
    }

    /** Bırakma hedefini döndürür ve sürüklemeyi bitirir. */
    fun end(): Pair<DragSource, DropTarget?>? {
        val src = source ?: return null
        val target = hitTest(pointer)
        source = null
        hover = null
        return src to target
    }

    fun cancel() {
        source = null
        hover = null
    }

    private fun hitTest(p: Offset): DropTarget? {
        val src = source ?: return null
        val isRackTile = src is DragSource.Rack
        if (isRackTile) {
            discardRect?.let { if (it.inflate(10f).contains(p)) return DropTarget.DiscardZone }
            finishRect?.let { if (it.inflate(6f).contains(p)) return DropTarget.FinishZone }
            meldRects.entries.firstOrNull { it.value.contains(p) }?.let { return DropTarget.Meld(it.key) }
        }
        slotRects.entries.firstOrNull { it.value.contains(p) }?.let { return DropTarget.Slot(it.key) }
        // Istakanın hemen üstüne/altına bırakılırsa en yakın yuvayı seç.
        val nearest = slotRects.entries.minByOrNull { (it.value.center - p).getDistanceSquared() } ?: return null
        val r = nearest.value
        return if (p.y in (r.top - r.height * 0.6f)..(r.bottom + r.height * 0.6f) && p.x in (r.left - r.width)..(r.right + r.width)) DropTarget.Slot(nearest.key) else null
    }
}
