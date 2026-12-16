package com.example.game

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Resultado tras fijar una pieza en el tablero y resolver líneas, bombas y gravedad.
 */
data class LineResolutionResult(
    val board: List<List<BoardCell?>>,
    val hardGarbageRows: Set<Int>,
    val clearedRowIndices: Set<Int>,
    val linesCleared: Int,
    val singleColorLines: Int,
    val baseLinePoints: Int,
    val bombCenters: List<GridPoint>,
    val destroyedByBombCount: Int,
    val bombPoints: Int,
    val triggerSixLineBonus: Boolean
)

/**
 * Motor puro de reglas, colisiones, rotación con ajuste de pared,
 * generación de piezas, niveles, basura y explosión de bomba 5×5.
 */
object GameEngine {
    const val COLS = 10
    const val ROWS = 20
    const val MAX_LEVEL = 20
    const val LINES_PER_LEVEL = 5
    const val VICTORY_LINES = MAX_LEVEL * LINES_PER_LEVEL // 100 líneas para completar el nivel 20
    const val GIANT_BAR_PROBABILITY = 0.04f // ~4 % de aparición

    // Frases de celebración al completar 6 líneas a la vez
    val SIX_LINES_PHRASES = listOf(
        "¡GRANDIOSO!",
        "¡INCREÍBLE!",
        "¡ESPECTACULAR!",
        "¡MAGNÍFICO!",
        "¡ERES UN GENIO!",
        "¡IMPRESIONANTE!"
    )

    private val CLASSIC_PIECES = listOf(
        PieceType.I, PieceType.O, PieceType.T,
        PieceType.S, PieceType.Z, PieceType.J, PieceType.L
    )

    /**
     * Crea un tablero vacío de 20 filas × 10 columnas.
     */
    fun emptyBoard(): List<List<BoardCell?>> = List(ROWS) { List(COLS) { null } }

    /**
     * Velocidad de caída por casilla en milisegundos.
     * Empieza en 1000 ms en el nivel 1 y desciende progresivamente hasta 80 ms en el nivel 20.
     */
    fun dropIntervalMs(level: Int): Long {
        val clamped = level.coerceIn(1, MAX_LEVEL)
        val ratio = 80.0 / 1000.0
        val progress = (clamped - 1).toDouble() / (MAX_LEVEL - 1).toDouble()
        return (1000.0 * ratio.pow(progress)).roundToLong().coerceIn(80L, 1000L)
    }

    /**
     * Frecuencia (en número de piezas colocadas) con la que aparece una fila de basura desde abajo.
     * Devuelve null en niveles 1 y 2.
     */
    fun garbageEveryNPieces(level: Int): Int? = when {
        level < 3 -> null
        level <= 5 -> 11
        level <= 7 -> 9
        level <= 11 -> 7
        level <= 14 -> 5
        level <= 17 -> 4
        else -> 3
    }

    /**
     * Calcula el nivel actual (del 1 al 20) a partir del total de líneas completadas.
     */
    fun levelForLines(totalLines: Int): Int =
        ((totalLines / LINES_PER_LEVEL) + 1).coerceIn(1, MAX_LEVEL)

    /**
     * Genera la siguiente pieza aleatoria respetando:
     * - ~4 % de probabilidad para la Barra Gigante dorada de 6 bloques.
     * - A partir del nivel 8, las piezas S y Z aparecen con algo más de frecuencia.
     */
    fun nextRandomPiece(level: Int, random: Random = Random.Default): PieceType {
        if (random.nextFloat() < GIANT_BAR_PROBABILITY) {
            return PieceType.GIANT_BAR
        }
        if (level < 8) {
            return CLASSIC_PIECES[random.nextInt(CLASSIC_PIECES.size)]
        }
        // Desde el nivel 8: peso mayor para S y Z (1.75x cada una frente a 1.0x del resto)
        val weightedPool = listOf(
            PieceType.I to 10,
            PieceType.O to 10,
            PieceType.T to 10,
            PieceType.J to 10,
            PieceType.L to 10,
            PieceType.S to 17,
            PieceType.Z to 17
        )
        val totalWeight = weightedPool.sumOf { it.second }
        var pick = random.nextInt(totalWeight)
        for ((piece, weight) in weightedPool) {
            if (pick < weight) return piece
            pick -= weight
        }
        return PieceType.S
    }

    /**
     * Devuelve los bloques locales iniciales de cada pieza en su orientación base.
     */
    fun baseShape(type: PieceType): List<GridPoint> = when (type) {
        PieceType.I -> listOf(GridPoint(-1, 0), GridPoint(0, 0), GridPoint(1, 0), GridPoint(2, 0))
        PieceType.O -> listOf(GridPoint(0, 0), GridPoint(1, 0), GridPoint(0, 1), GridPoint(1, 1))
        PieceType.T -> listOf(GridPoint(-1, 0), GridPoint(0, 0), GridPoint(1, 0), GridPoint(0, 1))
        PieceType.S -> listOf(GridPoint(0, 0), GridPoint(1, 0), GridPoint(-1, 1), GridPoint(0, 1))
        PieceType.Z -> listOf(GridPoint(-1, 0), GridPoint(0, 0), GridPoint(0, 1), GridPoint(1, 1))
        PieceType.J -> listOf(GridPoint(-1, 0), GridPoint(-1, 1), GridPoint(0, 1), GridPoint(1, 1))
        PieceType.L -> listOf(GridPoint(1, 0), GridPoint(-1, 1), GridPoint(0, 1), GridPoint(1, 1))
        // Barra Gigante de 6 bloques centrada
        PieceType.GIANT_BAR -> listOf(
            GridPoint(-2, 0), GridPoint(-1, 0), GridPoint(0, 0),
            GridPoint(1, 0), GridPoint(2, 0), GridPoint(3, 0)
        )
        // Bomba de un solo bloque
        PieceType.BOMB -> listOf(GridPoint(0, 0))
    }

    /**
     * Crea una pieza lista para aparecer en la parte superior central del tablero.
     */
    fun spawnPiece(type: PieceType): ActivePiece {
        val shape = baseShape(type)
        val startCol = when (type) {
            PieceType.GIANT_BAR -> 4 // Ocupa columnas 2..7
            PieceType.O -> 4
            PieceType.BOMB -> 4
            else -> 4
        }
        val minRow = shape.minOf { it.row }
        val startRow = -minRow
        return ActivePiece(
            type = type,
            originCol = startCol,
            originRow = startRow,
            cells = shape,
            rotationIndex = 0
        )
    }

    /**
     * Comprueba si una posición de pieza es válida (dentro de los bordes y sin chocar con bloques).
     */
    fun isValidPosition(
        board: List<List<BoardCell?>>,
        piece: ActivePiece
    ): Boolean {
        for (cell in piece.absoluteCells()) {
            if (cell.col < 0 || cell.col >= COLS) return false
            if (cell.row >= ROWS) return false
            if (cell.row >= 0 && board[cell.row][cell.col] != null) return false
        }
        return true
    }

    /**
     * Intenta desplazar la pieza activa por (dCol, dRow). Devuelve null si hay colisión.
     */
    fun tryMove(
        board: List<List<BoardCell?>>,
        piece: ActivePiece,
        dCol: Int,
        dRow: Int
    ): ActivePiece? {
        val candidate = piece.copy(
            originCol = piece.originCol + dCol,
            originRow = piece.originRow + dRow
        )
        return if (isValidPosition(board, candidate)) candidate else null
    }

    /**
     * Rota la pieza 90° en sentido horario con ajuste simple contra paredes y suelo (wall kicks).
     */
    fun tryRotate(
        board: List<List<BoardCell?>>,
        piece: ActivePiece
    ): ActivePiece? {
        // El cuadrado O y la Bomba 1x1 no cambian al rotar
        if (piece.type == PieceType.O || piece.type == PieceType.BOMB) {
            return piece
        }

        val rotatedCells = if (piece.type == PieceType.GIANT_BAR) {
            // Alterna limpiamente entre horizontal (6x1) y vertical (1x6) alrededor del centro
            if (piece.rotationIndex % 2 == 0) {
                listOf(
                    GridPoint(0, -2), GridPoint(0, -1), GridPoint(0, 0),
                    GridPoint(0, 1), GridPoint(0, 2), GridPoint(0, 3)
                )
            } else {
                listOf(
                    GridPoint(-2, 0), GridPoint(-1, 0), GridPoint(0, 0),
                    GridPoint(1, 0), GridPoint(2, 0), GridPoint(3, 0)
                )
            }
        } else {
            // Rotación horaria estándar (col, row) -> (-row, col)
            piece.cells.map { GridPoint(-it.row, it.col) }
        }

        val colKicks = if (piece.type == PieceType.GIANT_BAR) {
            listOf(0, -1, 1, -2, 2, -3, 3)
        } else {
            listOf(0, -1, 1, -2, 2)
        }
        val rowKicks = if (piece.type == PieceType.GIANT_BAR) {
            listOf(0, -1, -2, -3)
        } else {
            listOf(0, -1)
        }

        for (dRow in rowKicks) {
            for (dCol in colKicks) {
                val candidate = piece.copy(
                    originCol = piece.originCol + dCol,
                    originRow = piece.originRow + dRow,
                    cells = rotatedCells,
                    rotationIndex = (piece.rotationIndex + 1) % 4
                )
                if (isValidPosition(board, candidate)) {
                    return candidate
                }
            }
        }
        return null
    }

    /**
     * Calcula la proyección fantasma donde aterrizará la pieza si cae verticalmente.
     */
    fun computeGhostPiece(
        board: List<List<BoardCell?>>,
        piece: ActivePiece
    ): ActivePiece {
        var ghost = piece
        while (true) {
            val next = tryMove(board, ghost, 0, 1) ?: break
            ghost = next
        }
        return ghost
    }

    /**
     * Fija la pieza activa en el tablero y devuelve una nueva copia del tablero.
     */
    fun lockPiece(
        board: List<List<BoardCell?>>,
        piece: ActivePiece
    ): List<List<BoardCell?>> {
        val mutable = board.map { it.toMutableList() }
        val cellValue = BoardCell.fromPiece(piece.type)
        for (pt in piece.absoluteCells()) {
            if (pt.row in 0 until ROWS && pt.col in 0 until COLS) {
                mutable[pt.row][pt.col] = cellValue
            }
        }
        return mutable
    }

    /**
     * Detecta qué filas están completamente llenas.
     */
    fun findFullRows(board: List<List<BoardCell?>>): Set<Int> {
        val full = mutableSetOf<Int>()
        for (r in 0 until ROWS) {
            if (board[r].all { it != null }) {
                full.add(r)
            }
        }
        return full
    }

    /**
     * Verifica si una fila completa está formada exclusivamente por bloques del mismo color.
     * Excluye bloques de basura gris y bombas.
     */
    fun isSingleColorRow(row: List<BoardCell?>): Boolean {
        val first = row.firstOrNull() ?: return false
        if (first.isGarbage || first.isBomb) return false
        return row.all { cell ->
            cell != null && !cell.isGarbage && !cell.isBomb && cell.colorKey == first.colorKey
        }
    }

    /**
     * Puntos base por líneas simultáneas antes de multiplicar por nivel o bono de color.
     */
    fun basePointsForLines(count: Int): Int = when (count) {
        1 -> 100
        2 -> 300
        3 -> 500
        4 -> 800
        5 -> 1200
        in 6..Int.MAX_VALUE -> 2000
        else -> 0
    }

    /**
     * Resuelve la eliminación de líneas completas, bono de color x2,
     * explosión de bomba 5×5 (con reacción en cadena) y caída por gravedad.
     */
    fun resolveClearedLines(
        board: List<List<BoardCell?>>,
        hardGarbageRows: Set<Int>,
        fullRows: Set<Int>,
        level: Int
    ): LineResolutionResult {
        if (fullRows.isEmpty()) {
            return LineResolutionResult(
                board = board,
                hardGarbageRows = hardGarbageRows,
                clearedRowIndices = emptySet(),
                linesCleared = 0,
                singleColorLines = 0,
                baseLinePoints = 0,
                bombCenters = emptyList(),
                destroyedByBombCount = 0,
                bombPoints = 0,
                triggerSixLineBonus = false
            )
        }

        val linesCleared = fullRows.size
        val singleColorCount = fullRows.count { r -> isSingleColorRow(board[r]) }
        val baseTotal = basePointsForLines(linesCleared) * level
        // Cada línea de un solo color duplica su aportación de puntos
        val totalLinePoints = if (singleColorCount > 0) {
            baseTotal + (baseTotal * singleColorCount) / linesCleared
        } else {
            baseTotal
        }

        // Localizar bombas ubicadas en cualquiera de las líneas completadas
        val bombsToDetonate = ArrayDeque<GridPoint>()
        for (r in fullRows) {
            for (c in 0 until COLS) {
                if (board[r][c]?.isBomb == true) {
                    bombsToDetonate.addLast(GridPoint(c, r))
                }
            }
        }

        val mutable = board.map { it.toMutableList() }
        val detonatedBombs = mutableListOf<GridPoint>()
        val detonatedSet = mutableSetOf<GridPoint>()
        var destroyedByExplosion = 0

        if (bombsToDetonate.isNotEmpty()) {
            // Primero resolvemos la explosión 5×5 alrededor de cada bomba detonada
            while (bombsToDetonate.isNotEmpty()) {
                val center = bombsToDetonate.removeFirst()
                if (!detonatedSet.add(center)) continue
                detonatedBombs.add(center)

                val minR = (center.row - 2).coerceAtLeast(0)
                val maxR = (center.row + 2).coerceAtMost(ROWS - 1)
                val minC = (center.col - 2).coerceAtLeast(0)
                val maxC = (center.col + 2).coerceAtMost(COLS - 1)

                for (r in minR..maxR) {
                    for (c in minC..maxC) {
                        val cell = mutable[r][c]
                        if (cell != null) {
                            if (cell.isBomb && GridPoint(c, r) != center && GridPoint(c, r) !in detonatedSet) {
                                bombsToDetonate.addLast(GridPoint(c, r))
                            }
                            mutable[r][c] = null
                            destroyedByExplosion++
                        }
                    }
                }
            }

            // Limpiar también el resto de las filas completadas
            for (r in fullRows) {
                for (c in 0 until COLS) {
                    mutable[r][c] = null
                }
            }

            // Aplicar gravedad columna por columna para que los bloques de arriba caigan tras la explosión
            for (c in 0 until COLS) {
                val surviving = mutableListOf<BoardCell>()
                for (r in ROWS - 1 downTo 0) {
                    mutable[r][c]?.let { surviving.add(it) }
                }
                for (r in ROWS - 1 downTo 0) {
                    val idx = ROWS - 1 - r
                    mutable[r][c] = surviving.getOrNull(idx)
                }
            }

            // Recalcular qué filas conservan basura de bajo contraste
            val updatedHardRows = mutableSetOf<Int>()
            for (r in 0 until ROWS) {
                if (mutable[r].any { it?.isHardGarbage == true }) {
                    updatedHardRows.add(r)
                }
            }

            return LineResolutionResult(
                board = mutable,
                hardGarbageRows = updatedHardRows,
                clearedRowIndices = fullRows,
                linesCleared = linesCleared,
                singleColorLines = singleColorCount,
                baseLinePoints = totalLinePoints,
                bombCenters = detonatedBombs,
                destroyedByBombCount = destroyedByExplosion,
                bombPoints = destroyedByExplosion * 10 * level,
                triggerSixLineBonus = linesCleared >= 6
            )
        }

        // Caso sin bomba: eliminar las filas completas y bajar las filas superiores
        val remainingRows = mutableListOf<List<BoardCell?>>()
        val remainingHardFlags = mutableListOf<Boolean>()
        for (r in 0 until ROWS) {
            if (r !in fullRows) {
                remainingRows.add(board[r])
                remainingHardFlags.add(r in hardGarbageRows)
            }
        }
        val missingCount = ROWS - remainingRows.size
        val finalBoard = List(missingCount) { List<BoardCell?>(COLS) { null } } + remainingRows
        val finalHardRows = mutableSetOf<Int>()
        for (i in remainingHardFlags.indices) {
            if (remainingHardFlags[i]) {
                finalHardRows.add(missingCount + i)
            }
        }

        return LineResolutionResult(
            board = finalBoard,
            hardGarbageRows = finalHardRows,
            clearedRowIndices = fullRows,
            linesCleared = linesCleared,
            singleColorLines = singleColorCount,
            baseLinePoints = totalLinePoints,
            bombCenters = emptyList(),
            destroyedByBombCount = 0,
            bombPoints = 0,
            triggerSixLineBonus = linesCleared >= 6
        )
    }

    /**
     * Inserta una fila de basura desde abajo (bloques grises con un solo hueco).
     * A partir del nivel 12 el contraste del hueco es más difícil de distinguir.
     * Devuelve el nuevo tablero, las filas de basura difícil y si el tablero desbordó arriba.
     */
    fun pushGarbageRow(
        board: List<List<BoardCell?>>,
        hardGarbageRows: Set<Int>,
        level: Int,
        random: Random = Random.Default
    ): Triple<List<List<BoardCell?>>, Set<Int>, Boolean> {
        val overflowed = board[0].any { it != null }
        val hardMode = level >= 12
        val gapCol = random.nextInt(COLS)
        val garbageRow = List(COLS) { c ->
            if (c == gapCol) null else BoardCell.garbage(hardVisibility = hardMode)
        }
        val shiftedBoard = board.drop(1) + listOf(garbageRow)
        val shiftedHardRows = hardGarbageRows
            .mapNotNull { r -> if (r - 1 >= 0) r - 1 else null }
            .toMutableSet()
        if (hardMode) {
            shiftedHardRows.add(ROWS - 1)
        }
        return Triple(shiftedBoard, shiftedHardRows, overflowed)
    }
}
