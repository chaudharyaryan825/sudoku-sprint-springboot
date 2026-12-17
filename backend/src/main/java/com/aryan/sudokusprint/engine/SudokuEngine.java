package com.aryan.sudokusprint.engine;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * All Sudoku logic, written in plain Java (no Spring or database code in here).
 * A grid is int[9][9]; 0 means an empty cell.
 */
@Component
public class SudokuEngine {

    private static final int MAX_NODES = 300_000; // safety cap for the visualiser solver
    private static final int MAX_STEPS = 4_000;   // steps sent to the browser for animation

    private final Random random = new Random();

    // ---------------------------------------------------------------- rules

    /** Can value v go at (r, c) without repeating in its row, column or 3x3 box? */
    public boolean isValid(int[][] g, int r, int c, int v) {
        for (int i = 0; i < 9; i++) {
            if (g[r][i] == v || g[i][c] == v) return false;
        }
        int br = r - r % 3, bc = c - c % 3;
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                if (g[br + i][bc + j] == v) return false;
        return true;
    }

    private List<Integer> candidates(int[][] g, int r, int c) {
        List<Integer> out = new ArrayList<>();
        for (int v = 1; v <= 9; v++) if (isValid(g, r, c, v)) out.add(v);
        return out;
    }

    /** Finds the empty cell with the fewest candidates (MRV heuristic). */
    private int[] bestEmptyCell(int[][] g, List<List<Integer>> bestCandOut) {
        int[] best = null;
        List<Integer> bestCand = null;
        for (int r = 0; r < 9; r++)
            for (int c = 0; c < 9; c++)
                if (g[r][c] == 0) {
                    List<Integer> cand = candidates(g, r, c);
                    if (cand.isEmpty()) {          // dead end
                        bestCandOut.add(cand);
                        return new int[]{r, c};
                    }
                    if (bestCand == null || cand.size() < bestCand.size()) {
                        best = new int[]{r, c};
                        bestCand = cand;
                    }
                }
        if (best != null) bestCandOut.add(bestCand);
        return best;
    }

    // --------------------------------------------------------------- solver

    /** Backtracking solver; fills g in place. Returns false if no solution exists. */
    public boolean solve(int[][] g) {
        return solve(g, false);
    }

    /** shuffle = true tries values in random order, used to build a random full grid. */
    private boolean solve(int[][] g, boolean shuffle) {
        List<List<Integer>> holder = new ArrayList<>(1);
        int[] cell = bestEmptyCell(g, holder);
        if (cell == null) return true;                 // no empty cell -> solved
        List<Integer> cand = holder.get(0);
        if (cand.isEmpty()) return false;              // dead end -> backtrack
        if (shuffle) Collections.shuffle(cand, random);
        for (int v : cand) {
            g[cell[0]][cell[1]] = v;
            if (solve(g, shuffle)) return true;
            g[cell[0]][cell[1]] = 0;                   // undo (backtrack)
        }
        return false;
    }

    /** Counts solutions but stops at `limit` (we only need to know 0, 1 or 2+). */
    public int countSolutions(int[][] g, int limit) {
        List<List<Integer>> holder = new ArrayList<>(1);
        int[] cell = bestEmptyCell(g, holder);
        if (cell == null) return 1;
        List<Integer> cand = holder.get(0);
        if (cand.isEmpty()) return 0;
        int n = 0;
        for (int v : cand) {
            g[cell[0]][cell[1]] = v;
            n += countSolutions(g, limit - n);
            g[cell[0]][cell[1]] = 0;
            if (n >= limit) break;
        }
        return n;
    }

    // ------------------------------------------------------------ generator

    /** How many cells to blank out for each level (45, 35 and 27 givens). */
    private static int cellsToRemove(Difficulty d) {
        return switch (d) {
            case EASY -> 36;
            case MEDIUM -> 46;
            case HARD -> 54;
        };
    }

    /**
     * 1) build a random full grid, 2) remove cells one at a time, keeping a removal
     * only if the puzzle still has exactly one solution.
     */
    public Puzzle generate(Difficulty difficulty) {
        int[][] solution = new int[9][9];
        solve(solution, true);
        int[][] puzzle = copy(solution);

        List<Integer> cells = new ArrayList<>();
        for (int k = 0; k < 81; k++) cells.add(k);
        Collections.shuffle(cells, random);

        int target = cellsToRemove(difficulty), removed = 0;
        for (int k : cells) {
            if (removed >= target) break;
            int r = k / 9, c = k % 9, keep = puzzle[r][c];
            puzzle[r][c] = 0;
            if (countSolutions(copy(puzzle), 2) != 1) puzzle[r][c] = keep;
            else removed++;
        }
        return new Puzzle(puzzle, solution);
    }

    // ----------------------------------------------------- verify the board

    public VerifyResult verify(int[][] puzzle, int[][] board) {
        int[][] solution = copy(puzzle);
        solve(solution);
        List<Cell> wrong = new ArrayList<>();
        int empty = 0;
        for (int r = 0; r < 9; r++)
            for (int c = 0; c < 9; c++) {
                if (board[r][c] == 0) empty++;
                else if (board[r][c] != solution[r][c]) wrong.add(new Cell(r, c));
            }
        return new VerifyResult(wrong.isEmpty() && empty == 0, wrong, empty);
    }

    // ------------------------------------------- solver that records steps

    /**
     * Plain row-by-row backtracking that records every move so the browser can animate it.
     * step = [row, col, value, 1] -> placed a number
     * step = [row, col, 0, 0]     -> backtracked (removed it)
     */
    public SolveTrace solveWithSteps(int[][] grid) {
        StepRecorder rec = new StepRecorder(copy(grid));
        rec.go();
        int[][] solution = copy(grid);
        solve(solution); // the fast solver gives the final answer even if the animation was capped
        return new SolveTrace(rec.steps, rec.placements, rec.backtracks, solution,
                rec.steps.size() >= MAX_STEPS);
    }

    private class StepRecorder {
        final int[][] g;
        final List<int[]> steps = new ArrayList<>();
        int placements, backtracks, nodes;
        boolean truncated;

        StepRecorder(int[][] g) { this.g = g; }

        boolean go() {
            int r = -1, c = -1;
            outer:
            for (int i = 0; i < 9; i++)
                for (int j = 0; j < 9; j++)
                    if (g[i][j] == 0) { r = i; c = j; break outer; }
            if (r < 0) return true;
            for (int v = 1; v <= 9; v++) {
                if (!isValid(g, r, c, v)) continue;
                if (++nodes > MAX_NODES) { truncated = true; return false; }
                g[r][c] = v;
                placements++;
                if (steps.size() < MAX_STEPS) steps.add(new int[]{r, c, v, 1});
                if (go()) return true;
                if (truncated) return false;
                g[r][c] = 0;
                backtracks++;
                if (steps.size() < MAX_STEPS) steps.add(new int[]{r, c, 0, 0});
            }
            return false;
        }
    }

    // ------------------------------------------------------------- helpers

    /** A grid is valid input if it is 9x9 and every value is 0-9. */
    public static boolean isValidGrid(int[][] g) {
        if (g == null || g.length != 9) return false;
        for (int[] row : g) {
            if (row == null || row.length != 9) return false;
            for (int v : row) if (v < 0 || v > 9) return false;
        }
        return true;
    }

    public static int[][] copy(int[][] g) {
        int[][] out = new int[9][];
        for (int i = 0; i < 9; i++) out[i] = g[i].clone();
        return out;
    }

    // ------------------------------------------------------ result types

    public enum Difficulty {
        EASY, MEDIUM, HARD;

        /** "easy" / "hard" -> enum; anything else falls back to MEDIUM, like the old API. */
        public static Difficulty from(String s) {
            if (s == null) return MEDIUM;
            try {
                return valueOf(s.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return MEDIUM;
            }
        }
    }

    public record Puzzle(int[][] puzzle, int[][] solution) {}

    public record Cell(int row, int col) {}

    public record VerifyResult(boolean correct, List<Cell> wrongCells, int empty) {}

    public record SolveTrace(List<int[]> steps, int placements, int backtracks,
                             int[][] solution, boolean capped) {}
}
