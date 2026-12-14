package com.example.tetris.model

enum class Tetromino(val shape: List<List<Int>>) {
    I(listOf(listOf(1, 1, 1, 1))),
    J(listOf(listOf(1, 0, 0), listOf(1, 1, 1))),
    L(listOf(listOf(0, 0, 1), listOf(1, 1, 1))),
    O(listOf(listOf(1, 1), listOf(1, 1))),
    S(listOf(listOf(0, 1, 1), listOf(1, 1, 0))),
    T(listOf(listOf(0, 1, 0), listOf(1, 1, 1))),
    Z(listOf(listOf(1, 1, 0), listOf(0, 1, 1)));

    fun toBoardCell(): BoardCell = when (this) {
        I -> BoardCell.I
        J -> BoardCell.J
        L -> BoardCell.L
        O -> BoardCell.O
        S -> BoardCell.S
        T -> BoardCell.T
        Z -> BoardCell.Z
    }

    companion object {
        fun fromNameOrNull(name: String): Tetromino? = entries.firstOrNull { it.name == name }
    }
}

enum class BoardCell(val compactCode: Char) {
    I('I'),
    J('J'),
    L('L'),
    O('O'),
    S('S'),
    T('T'),
    Z('Z'),
    GARBAGE('G');

    companion object {
        fun fromNameOrNull(name: String): BoardCell? = entries.firstOrNull { it.name == name }

        fun fromCompactCode(code: Char): BoardCell? = entries.firstOrNull { it.compactCode == code }
    }
}
