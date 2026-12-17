package com.aryan.sudokusprint.model;

import jakarta.persistence.*;

import java.time.Instant;

/** One finished game on the leaderboard (table: scores). */
@Entity
@Table(name = "scores")
public class Score {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String playerName;

    @Column(nullable = false)
    private int timeSeconds;

    @Column(nullable = false, length = 10)
    private String difficulty; // easy | medium | hard

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Score() {} // required by JPA

    public Score(String playerName, int timeSeconds, String difficulty) {
        this.playerName = playerName;
        this.timeSeconds = timeSeconds;
        this.difficulty = difficulty;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getPlayerName() { return playerName; }
    public int getTimeSeconds() { return timeSeconds; }
    public String getDifficulty() { return difficulty; }
    public Instant getCreatedAt() { return createdAt; }
}
