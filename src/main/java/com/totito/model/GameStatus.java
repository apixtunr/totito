package com.totito.model;

/**
 * Estados posibles de una partida de Totito.
 */
public enum GameStatus {
    IN_PROGRESS,  // Partida en curso
    HUMAN_WIN,    // Ganó el humano
    AI_WIN,       // Ganó la IA
    DRAW          // Empate
}
