package com.totito.service;

import com.totito.model.GameSnapshot;
import com.totito.model.GameStatus;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Service
public class GameService {

    private static final char HUMAN = 'X';
    private static final char AI = 'O';
    private static final char EMPTY = '-';

    private final TotitoAiService aiService;
    private final LearningMemoryService learningMemoryService;

    private char[] board = createEmptyBoard();
    private GameStatus status = GameStatus.IN_PROGRESS;
    private boolean humanTurn = true;
    private int aiLastMove = -1;

    public GameService(TotitoAiService aiService, LearningMemoryService learningMemoryService) {
        this.aiService = aiService;
        this.learningMemoryService = learningMemoryService;
    }

    public synchronized GameSnapshot newGame() {
        board = createEmptyBoard();
        status = GameStatus.IN_PROGRESS;
        humanTurn = true;
        aiLastMove = -1;
        return snapshot("Tu turno");
    }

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

        String stateBeforeHuman = aiService.boardToState(board);
        board[index] = HUMAN;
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

    public synchronized Map<String, Object> resetLearning() {
        learningMemoryService.resetLearning();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Memoria de la IA reiniciada.");
        response.put("learnedStates", 0);
        response.put("recordedMoves", 0);
        response.put("skillLevel", 0);
        return response;
    }

    private GameSnapshot snapshot(String message) {
        return new GameSnapshot(Arrays.copyOf(board, board.length), humanTurn, status, message, aiLastMove);
    }

    private static char[] createEmptyBoard() {
        char[] newBoard = new char[9];
        Arrays.fill(newBoard, EMPTY);
        return newBoard;
    }
}
