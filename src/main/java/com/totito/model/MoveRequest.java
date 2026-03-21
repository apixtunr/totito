package com.totito.model;

/**
 * Petición de jugada del humano.
 * @param index Posición del tablero donde quiere jugar (0-8)
 */
public record MoveRequest(int index) {
}
