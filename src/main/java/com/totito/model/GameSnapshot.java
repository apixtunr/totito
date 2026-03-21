package com.totito.model;

/**
 * Instantánea (snapshot) del estado actual de la partida.
 * Se envía al frontend como respuesta JSON en cada jugada.
 *
 * @param board      Tablero de 9 posiciones ('X', 'O' o '-' para vacía)
 * @param humanTurn  true si es el turno del humano
 * @param status     Estado de la partida (EN_PROGRESO, GANÓ_HUMANO, GANÓ_IA, EMPATE)
 * @param message    Mensaje descriptivo para mostrar en la UI
 * @param aiLastMove Última posición donde jugó la IA (-1 si no ha jugado)
 * @param winLine    Posiciones de la línea ganadora (null si no hay ganador aún)
 */
public record GameSnapshot(
        char[] board,
        boolean humanTurn,
        GameStatus status,
        String message,
        int aiLastMove,
        int[] winLine
) {
}
