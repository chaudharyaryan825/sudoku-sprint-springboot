package com.aryan.sudokusprint.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** JSON request bodies the React app sends. */
public final class Requests {

    private Requests() {}

    /** POST /api/verify */
    public record VerifyRequest(int[][] puzzle, int[][] board) {}

    /** POST /api/solve */
    public record SolveRequest(int[][] puzzle) {}

    /** POST /api/scores */
    public record ScoreRequest(
            @NotBlank @Size(max = 20) String playerName,
            @NotNull @Min(1) @Max(86_400) Integer timeSeconds,
            @NotNull @Pattern(regexp = "easy|medium|hard") String difficulty) {}
}
