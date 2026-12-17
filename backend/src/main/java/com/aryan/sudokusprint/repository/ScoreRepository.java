package com.aryan.sudokusprint.repository;

import com.aryan.sudokusprint.model.Score;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScoreRepository extends JpaRepository<Score, Long> {

    // Spring Data builds the SQL from the method name:
    // SELECT * FROM scores WHERE difficulty = ? ORDER BY time_seconds ASC LIMIT 10
    List<Score> findTop10ByDifficultyOrderByTimeSecondsAsc(String difficulty);

    List<Score> findTop10ByOrderByTimeSecondsAsc();
}
