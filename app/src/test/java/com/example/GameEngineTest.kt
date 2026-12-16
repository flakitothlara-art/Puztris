package com.example

import com.example.game.BoardCell
import com.example.game.GameEngine
import com.example.game.GameUiState
import com.example.game.PieceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun `speed scales from 1000ms at level 1 to 80ms at level 20`() {
        assertEquals(1000L, GameEngine.dropIntervalMs(1))
        assertEquals(80L, GameEngine.dropIntervalMs(20))
        assertTrue(GameEngine.dropIntervalMs(10) in 200L..450L)
    }

    @Test
    fun `base line points and single color bonus double score`() {
        val board = GameEngine.emptyBoard().map { it.toMutableList() }
        // Fila 19 llena con un solo color (I - cian)
        val cyanCell = BoardCell.fromPiece(PieceType.I)
        for (c in 0 until GameEngine.COLS) {
            board[19][c] = cyanCell
        }
        val full = GameEngine.findFullRows(board)
        assertEquals(setOf(19), full)

        val result = GameEngine.resolveClearedLines(board, emptySet(), full, level = 3)
        assertEquals(1, result.linesCleared)
        assertEquals(1, result.singleColorLines)
        // 100 base * nivel 3 * 2 (bono de color) = 600
        assertEquals(600, result.baseLinePoints)
    }

    @Test
    fun `clearing 6 lines awards 2000 times level and triggers bomb bonus`() {
        val board = GameEngine.emptyBoard().map { it.toMutableList() }
        val c1 = BoardCell.fromPiece(PieceType.T)
        val c2 = BoardCell.fromPiece(PieceType.L)
        for (r in 14..19) {
            for (c in 0 until GameEngine.COLS) {
                board[r][c] = if (c % 2 == 0) c1 else c2
            }
        }
        val full = GameEngine.findFullRows(board)
        assertEquals(6, full.size)

        val result = GameEngine.resolveClearedLines(board, emptySet(), full, level = 2)
        assertEquals(6, result.linesCleared)
        assertEquals(0, result.singleColorLines)
        assertEquals(4000, result.baseLinePoints)
        assertTrue(result.triggerSixLineBonus)
    }

    @Test
    fun `bomb explodes 5x5 area awards 10 times level per block and applies gravity`() {
        val board = GameEngine.emptyBoard().map { it.toMutableList() }
        val block = BoardCell.fromPiece(PieceType.J)
        val bomb = BoardCell.fromPiece(PieceType.BOMB)
        val survivor = BoardCell.fromPiece(PieceType.O)

        // Llenar fila 18 con una bomba en la columna 5
        for (c in 0 until GameEngine.COLS) {
            board[18][c] = if (c == 5) bomb else block
        }
        // Colocar bloques adicionales dentro del área 5x5 (filas 16..19, cols 3..7)
        board[17][5] = block
        board[19][5] = block
        // Bloque encima del cráter en fila 10 col 5 que debe caer por gravedad hasta abajo
        board[10][5] = survivor

        val full = GameEngine.findFullRows(board)
        val result = GameEngine.resolveClearedLines(board, emptySet(), full, level = 4)

        assertEquals(1, result.bombCenters.size)
        // 5 bloques de la fila 18 en cols 3..7 + (17,5) + (19,5) = 7 bloques destruidos por la bomba
        assertEquals(7, result.destroyedByBombCount)
        assertEquals(7 * 10 * 4, result.bombPoints)
        // El bloque sobreviviente en col 5 debe haber caído hasta la fila 19
        assertEquals(survivor, result.board[19][5])
    }

    @Test
    fun `giant bar rotates near wall using wall kicks`() {
        val board = GameEngine.emptyBoard()
        val bar = GameEngine.spawnPiece(PieceType.GIANT_BAR).copy(originCol = 2, originRow = 5)
        // Rotar a vertical
        val vertical = GameEngine.tryRotate(board, bar)
        assertNotNull(vertical)
        // Mover contra pared izquierda (col 0) y rotar de vuelta a horizontal
        val againstLeftWall = vertical!!.copy(originCol = 0)
        val horizontalKicked = GameEngine.tryRotate(board, againstLeftWall)
        assertNotNull(horizontalKicked)
        assertTrue(horizontalKicked!!.absoluteCells().all { it.col in 0 until GameEngine.COLS })
    }

    @Test
    fun `preview visibility rules match levels 1 to 20`() {
        assertEquals(2, GameUiState(level = 1).visiblePreviewCount)
        assertEquals(2, GameUiState(level = 7).visiblePreviewCount)
        assertEquals(1, GameUiState(level = 8).visiblePreviewCount)
        assertEquals(1, GameUiState(level = 15).visiblePreviewCount)
        assertEquals(0, GameUiState(level = 16).visiblePreviewCount)
        assertEquals(0, GameUiState(level = 20).visiblePreviewCount)
    }

    @Test
    fun `garbage rows start at level 3 and become hard visibility at level 12`() {
        assertEquals(null, GameEngine.garbageEveryNPieces(2))
        assertNotNull(GameEngine.garbageEveryNPieces(3))

        val board = GameEngine.emptyBoard()
        val (b5, hard5, overflow5) = GameEngine.pushGarbageRow(board, emptySet(), level = 5)
        assertFalse(overflow5)
        assertTrue(hard5.isEmpty())
        assertEquals(9, b5[19].count { it != null })

        val (b12, hard12, overflow12) = GameEngine.pushGarbageRow(board, emptySet(), level = 12)
        assertFalse(overflow12)
        assertEquals(setOf(19), hard12)
        assertEquals(9, b12[19].count { it != null })
    }
}
