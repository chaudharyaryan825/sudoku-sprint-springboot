package com.aryan.sudokusprint.controller;

import com.aryan.sudokusprint.dto.Requests.SolveRequest;
import com.aryan.sudokusprint.dto.Requests.VerifyRequest;
import com.aryan.sudokusprint.engine.SudokuEngine;
import com.aryan.sudokusprint.engine.SudokuEngine.Difficulty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Thin REST layer: every endpoint just calls the Java engine. */
@RestController
@RequestMapping("/api")
public class SudokuController {

    private final SudokuEngine engine;

    public SudokuController(SudokuEngine engine) {
        this.engine = engine;
    }

    /** GET /api/generate?difficulty=easy|medium|hard -> new puzzle + its unique solution */
    @GetMapping("/generate")
    public SudokuEngine.Puzzle generate(@RequestParam(required = false) String difficulty) {
        return engine.generate(Difficulty.from(difficulty));
    }

    /** POST /api/verify {puzzle, board} -> which filled cells are wrong */
    @PostMapping("/verify")
    public ResponseEntity<?> verify(@RequestBody VerifyRequest req) {
        if (!SudokuEngine.isValidGrid(req.puzzle()) || !SudokuEngine.isValidGrid(req.board()))
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid grid"));
        return ResponseEntity.ok(engine.verify(req.puzzle(), req.board()));
    }

    /** POST /api/solve {puzzle} -> every backtracking step, for the visualiser */
    @PostMapping("/solve")
    public ResponseEntity<?> solve(@RequestBody SolveRequest req) {
        if (!SudokuEngine.isValidGrid(req.puzzle()))
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid grid"));
        return ResponseEntity.ok(engine.solveWithSteps(req.puzzle()));
    }
}
