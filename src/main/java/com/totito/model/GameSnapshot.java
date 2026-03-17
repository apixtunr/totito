package com.totito.model;

public record GameSnapshot(
        char[] board,
        boolean humanTurn,
        GameStatus status,
        String message,
        int aiLastMove
) {
}
