package com.meteliksizler.oyun.ui.games

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.game.BoardViewModel
import com.meteliksizler.oyun.ui.game.GameScreen

/** Masa türüne göre doğru oyun ekranını açar. */
@Composable
fun TableRouter(tableId: Int, gameType: String, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    if (gameType == "okey101" || gameType == "classic" || gameType.isBlank()) {
        GameScreen(tableId, onExit, onLogout)
        return
    }
    val app = LocalContext.current.applicationContext as MetelikApp
    val vm: BoardViewModel = viewModel(key = "board-$tableId") { BoardViewModel(app, tableId) }
    when (gameType) {
        "pisti" -> PistiScreen(vm, onExit, onLogout)
        "batak" -> BatakScreen(vm, onExit, onLogout)
        "mangala" -> MangalaScreen(vm, onExit, onLogout)
        "chess" -> ChessScreen(vm, onExit, onLogout)
        "tavla" -> TavlaScreen(vm, onExit, onLogout)
        "pool8" -> Pool8Screen(vm, onExit, onLogout)
        else -> GameScreen(tableId, onExit, onLogout)
    }
}
