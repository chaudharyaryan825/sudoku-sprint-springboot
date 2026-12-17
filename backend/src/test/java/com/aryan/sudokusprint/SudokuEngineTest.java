package com.aryan.sudokusprint;

import com.aryan.sudokusprint.engine.SudokuEngine;
import com.aryan.sudokusprint.engine.SudokuEngine.Difficulty;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SudokuEngineTest {

    private final SudokuEngine engine = new SudokuEngine();

    private static int givens(int[][] g) {
        int n = 0;
        for (int[] row : g) for (int v : row) if (v != 0) n++;
        return n;
    }

    @Test
    void generatedPuzzlesHaveExactlyOneSolutionAndRightGivens() {
        int[] expectedGivens = {45, 35, 27};
        Difficulty[] levels = Difficulty.values();
        for (int i = 0; i < levels.length; i++) {
            SudokuEngine.Puzzle p = engine.generate(levels[i]);
            assertEquals(1, engine.countSolutions(SudokuEngine.copy(p.puzzle()), 2));
            assertTrue(givens(p.puzzle()) >= expectedGivens[i], levels[i] + " givens");
            int[][] solved = SudokuEngine.copy(p.puzzle());
            assertTrue(engine.solve(solved));
            assertArrayEquals(p.solution(), solved);
        }
    }

    @Test
    void verifyFindsWrongCells() {
        SudokuEngine.Puzzle p = engine.generate(Difficulty.EASY);
        int[][] board = SudokuEngine.copy(p.solution());
        assertTrue(engine.verify(p.puzzle(), board).correct());

        int r = -1, c = -1;
        outer:
        for (int i = 0; i < 9; i++)
            for (int j = 0; j < 9; j++)
                if (p.puzzle()[i][j] == 0) { r = i; c = j; break outer; }
        board[r][c] = board[r][c] % 9 + 1; // a wrong digit
        var res = engine.verify(p.puzzle(), board);
        assertFalse(res.correct());
        assertEquals(1, res.wrongCells().size());
        assertEquals(new SudokuEngine.Cell(r, c), res.wrongCells().get(0));
    }

    @Test
    void solveWithStepsRecordsMovesAndSolution() {
        SudokuEngine.Puzzle p = engine.generate(Difficulty.MEDIUM);
        var trace = engine.solveWithSteps(p.puzzle());
        assertFalse(trace.steps().isEmpty());
        assertArrayEquals(p.solution(), trace.solution());
        assertTrue(trace.placements() >= 81 - givens(p.puzzle()));
    }

    @Test
    void rejectsBadGrids() {
        assertFalse(SudokuEngine.isValidGrid(null));
        assertFalse(SudokuEngine.isValidGrid(new int[8][9]));
        int[][] g = new int[9][9];
        g[0][0] = 10;
        assertFalse(SudokuEngine.isValidGrid(g));
    }
}
