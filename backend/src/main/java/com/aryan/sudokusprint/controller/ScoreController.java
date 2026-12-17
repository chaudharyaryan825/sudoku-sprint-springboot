package com.aryan.sudokusprint.controller;

import com.aryan.sudokusprint.dto.Requests.ScoreRequest;
import com.aryan.sudokusprint.model.Score;
import com.aryan.sudokusprint.repository.ScoreRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/** Leaderboard endpoints, stored in MySQL through Spring Data JPA. */
@RestController
@RequestMapping("/api/scores")
public class ScoreController {

    private static final Set<String> LEVELS = Set.of("easy", "medium", "hard");

    private final ScoreRepository repo;

    public ScoreController(ScoreRepository repo) {
        this.repo = repo;
    }

    /** POST /api/scores {playerName, timeSeconds, difficulty} -> save a result */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Score save(@Valid @RequestBody ScoreRequest req) {
        return repo.save(new Score(req.playerName().trim(), req.timeSeconds(), req.difficulty()));
    }

    /** GET /api/scores?difficulty=easy -> top 10 fastest times (all levels if none given) */
    @GetMapping
    public List<Score> top10(@RequestParam(required = false) String difficulty) {
        return LEVELS.contains(difficulty)
                ? repo.findTop10ByDifficultyOrderByTimeSecondsAsc(difficulty)
                : repo.findTop10ByOrderByTimeSecondsAsc();
    }
}
