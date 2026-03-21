package com.totito.service;

import com.totito.model.GameSnapshot;
import com.totito.model.GameStatus;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Servicio principal del juego. Maneja el estado de la partida,
 * procesa los turnos del usuario y la IA y contiene la lógica del aprendizaje de la IA.
 */
@Service
public class GameService {

    private static final char HUMAN = 'X';   // Símbolo del jugador usuario
    private static final char AI = 'O';      // Símbolo de la IA
    private static final char EMPTY = '-';   // Casilla vacía

    private final TotitoAiService aiService;
    private final LearningMemoryService learningMemoryService;

    // Estado de la partida actual, se reinicia coon una nueva partida
    private char[] board = createEmptyBoard();
    private GameStatus status = GameStatus.IN_PROGRESS;
    private boolean humanTurn = true;
    private int aiLastMove = -1;

    public GameService(TotitoAiService aiService, LearningMemoryService learningMemoryService) {
        this.aiService = aiService;
        this.learningMemoryService = learningMemoryService;
    }

    /** Reinicia el tablero y crea una nueva partida */
    public synchronized GameSnapshot newGame() {
        board = createEmptyBoard();
        status = GameStatus.IN_PROGRESS;
        humanTurn = true;
        aiLastMove = -1;
        return snapshot("Tu turno");
    }

    /**
     * Procesa la jugada del usuario y luego ejecuta la respuesta de la IA.
     * Valida que la jugada sea válida, registra el patrón para aprendizaje,
     * verifica si alguien ganó o si hay empate, y luego deja que la IA juegue.
     */
    public synchronized GameSnapshot humanMove(int index) {
        if (status != GameStatus.IN_PROGRESS) {
            return snapshot("La partida terminó. Presiona 'Nueva partida'.");
        }
        if (!humanTurn) {
            return snapshot("Es turno de la IA.");
        }
        if (index < 0 || index > 8) {
            return snapshot("Movimiento inválido.");
        }
        if (board[index] != EMPTY) {
            return snapshot("Casilla ocupada.");
        }

        // Guardar el estado del tablero ANTES de la jugada para el aprendizaje
        String stateBeforeHuman = aiService.boardToState(board);
        board[index] = HUMAN;
        // Registrar qué posición eligió el usuario en este estado (para que la IA aprenda)
        learningMemoryService.recordHumanMove(stateBeforeHuman, index);

        if (aiService.hasWinner(board, HUMAN)) {
            status = GameStatus.HUMAN_WIN;
            humanTurn = false;
            return snapshot("¡Ganaste! La IA aprendió esta jugada.");
        }
        if (aiService.isDraw(board)) {
            status = GameStatus.DRAW;
            humanTurn = false;
            return snapshot("Empate.");
        }

        // Turno de la IA: elige su mejor jugada según su nivel de habilidad
        humanTurn = false;
        aiLastMove = aiService.chooseMove(board);
        if (aiLastMove >= 0) {
            board[aiLastMove] = AI;
        }

        if (aiService.hasWinner(board, AI)) {
            status = GameStatus.AI_WIN;
            return snapshot("La IA ganó.");
        }
        if (aiService.isDraw(board)) {
            status = GameStatus.DRAW;
            return snapshot("Empate.");
        }

        humanTurn = true;
        return snapshot("Tu turno");
    }

    /** Retorna las estadísticas actuales de aprendizaje de la IA */
    public synchronized Map<String, Object> learningStats() {
        Map<String, Object> response = new HashMap<>();
        int learnedStates = learningMemoryService.learnedStatesCount();
        int recordedMoves = learningMemoryService.totalRecordedMoves();
        response.put("learnedStates", learnedStates);
        response.put("recordedMoves", recordedMoves);
        response.put("skillLevel", Math.min(100, (int) Math.round((recordedMoves / 120.0) * 100)));
        response.put("examples", learningMemoryService.getAllLearningData());
        return response;
    }

    /** Borra toda la memoria aprendida y reinicia las estadísticas a cero */
    public synchronized Map<String, Object> resetLearning() {
        learningMemoryService.resetLearning();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Memoria de la IA reiniciada.");
        response.put("learnedStates", 0);
        response.put("recordedMoves", 0);
        response.put("skillLevel", 0);
        return response;
    }

    /** Crea una instantánea del estado actual, incluyendo la línea ganadora si la hay */
    private GameSnapshot snapshot(String message) {
        int[] winLine = null;
        if (status == GameStatus.HUMAN_WIN) {
            winLine = aiService.getWinningLine(board, HUMAN);
        } else if (status == GameStatus.AI_WIN) {
            winLine = aiService.getWinningLine(board, AI);
        }
        return new GameSnapshot(Arrays.copyOf(board, board.length), humanTurn, status, message, aiLastMove, winLine);
    }

    private static char[] createEmptyBoard() {
        char[] newBoard = new char[9];
        Arrays.fill(newBoard, EMPTY);
        return newBoard;
    }
}
