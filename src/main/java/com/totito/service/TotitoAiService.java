package com.totito.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Servicio de inteligencia artificial del Totito.
 * Decide la mejor jugada según el nivel de habilidad de la IA,
 * que crece conforme acumula experiencia observando al humano.
 *
 * Etapas de habilidad:
 *   - Inicial (< 35%): jugadas aleatorias/exploratorias
 *   - Media (35%-75%): combinación de patrones aprendidos + heurísticas
 *   - Avanzada (> 75%): algoritmo minimax con ajustes por aprendizaje
 */
@Service
public class TotitoAiService {

    private static final char HUMAN = 'X';
    private static final char AI = 'O';
    private static final char EMPTY = '-';

    private final LearningMemoryService learningMemoryService;

    public TotitoAiService(LearningMemoryService learningMemoryService) {
        this.learningMemoryService = learningMemoryService;
    }

    /**
     * Elige la mejor jugada disponible para la IA.
     * La estrategia depende del nivel de habilidad acumulado.
     */
    public int chooseMove(char[] board) {
        List<Integer> availableMoves = getAvailableMoves(board);
        if (availableMoves.isEmpty()) {
            return -1;
        }

        double skillLevel = getSkillLevel();

        // Con poca experiencia la IA a veces no detecta oportunidades inmediatas.
        int immediateWin = findImmediateWinningMove(board, AI);
        if (immediateWin >= 0 && shouldUseTacticalMove(skillLevel, 0.45)) {
            return immediateWin;
        }

        // Bloquear al humano se vuelve más consistente conforme aprende.
        int immediateBlock = findImmediateWinningMove(board, HUMAN);
        if (immediateBlock >= 0 && shouldUseTacticalMove(skillLevel, 0.15)) {
            return immediateBlock;
        }

        // Etapa inicial: exploración con movimientos sencillos/aleatorios.
        if (skillLevel < 0.35) {
            return chooseExploratoryMove(availableMoves);
        }

        // Etapa media: mezcla aprendizaje observado + heurística posicional.
        if (skillLevel < 0.75) {
            int learnedMove = chooseLearningDrivenMove(board);
            if (learnedMove >= 0) {
                return learnedMove;
            }
            return chooseHeuristicMove(board, availableMoves);
        }

        // Etapa avanzada: minimax + ajuste por patrones aprendidos.
        // Evalúa cada jugada posible con minimax y penaliza aquellas
        // donde el humano probablemente respondería con una jugada ganadora.
        int bestScore = Integer.MIN_VALUE;
        List<Integer> bestMoves = new ArrayList<>();

        for (int move : availableMoves) {
            board[move] = AI;
            int score = minimax(board, false, 0);

            // Consultar patrones aprendidos: si el humano suele responder
            // con una jugada ganadora en este estado, penalizar este movimiento
            String futureState = boardToState(board);
            List<Integer> futureAvailable = getAvailableMoves(board);
            OptionalInt predictedHuman = learningMemoryService.predictMostLikelyHumanMove(futureState, futureAvailable);
            if (predictedHuman.isPresent() && isWinningMove(board, predictedHuman.getAsInt(), HUMAN)) {
                score -= 3;
            }

            board[move] = EMPTY;

            if (score > bestScore) {
                bestScore = score;
                bestMoves.clear();
                bestMoves.add(move);
            } else if (score == bestScore) {
                bestMoves.add(move);
            }
        }

        if (bestMoves.size() == 1) {
            return bestMoves.getFirst();
        }

        // Si hay empate entre varias jugadas, elegir la más segura:
        // la que tiene menor riesgo de que el humano gane en el siguiente turno
        int safestMove = bestMoves.getFirst();
        int lowestRisk = Integer.MAX_VALUE;
        for (int move : bestMoves) {
            board[move] = AI;
            String stateAfterAi = boardToState(board);
            List<Integer> humanResponses = getAvailableMoves(board);
            OptionalInt predictedHumanMove = learningMemoryService.predictMostLikelyHumanMove(stateAfterAi, humanResponses);
            int risk = predictedHumanMove.isPresent() && isWinningMove(board, predictedHumanMove.getAsInt(), HUMAN) ? 1 : 0;
            board[move] = EMPTY;

            if (risk < lowestRisk) {
                lowestRisk = risk;
                safestMove = move;
            }
        }

        return safestMove;
    }

    /**
     * Calcula el nivel de habilidad de la IA (0.0 a 1.0).
     * Se basa en la cantidad total de jugadas humanas registradas.
     * Con 120 jugadas registradas la IA alcanza su máximo nivel.
     */
    private double getSkillLevel() {
        int totalMoves = learningMemoryService.totalRecordedMoves();
        return Math.min(1.0, totalMoves / 120.0);
    }

    /**
     * Decide si la IA debe usar un movimiento táctico (ganar o bloquear).
     * Con poca experiencia, la IA a veces "no ve" la jugada obvia.
     * Conforme sube el nivel, es más probable que la detecte.
     */
    private boolean shouldUseTacticalMove(double skillLevel, double minSkillToStart) {
        if (skillLevel <= 0.0) {
            return false;
        }
        if (skillLevel < minSkillToStart) {
            return ThreadLocalRandom.current().nextDouble() < skillLevel;
        }
        return ThreadLocalRandom.current().nextDouble() < (0.55 + (0.45 * skillLevel));
    }

    /** Elige una casilla al azar de las disponibles (etapa exploratoria) */
    private int chooseExploratoryMove(List<Integer> availableMoves) {
        int randomIndex = ThreadLocalRandom.current().nextInt(availableMoves.size());
        return availableMoves.get(randomIndex);
    }

    /** Intenta elegir la casilla que el humano más suele jugar en este estado (etapa media) */
    private int chooseLearningDrivenMove(char[] board) {
        OptionalInt learned = learningMemoryService.predictMostLikelyHumanMove(boardToState(board), getAvailableMoves(board));
        if (learned.isEmpty()) {
            return -1;
        }
        return learned.getAsInt();
    }

    /**
     * Heurística posicional: prioriza el centro (posición 4),
     * luego las esquinas, y si no hay nada mejor, elige al azar.
     */
    private int chooseHeuristicMove(char[] board, List<Integer> availableMoves) {
        if (availableMoves.contains(4)) {
            return 4; // Centro: posición más fuerte
        }

        int[] corners = {0, 2, 6, 8};
        for (int corner : corners) {
            if (board[corner] == EMPTY) {
                return corner; // Esquinas: segunda mejor opción
            }
        }

        return chooseExploratoryMove(availableMoves);
    }

    /**
     * Algoritmo Minimax: simula todas las jugadas posibles alternando turnos.
     * La IA maximiza su puntaje y asume que el humano minimiza.
     * Puntuación: +10 si gana la IA, -10 si gana el humano, 0 empate.
     * Resta profundidad para preferir ganar en menos turnos.
     */
    private int minimax(char[] board, boolean isMaximizing, int depth) {
        if (hasWinner(board, AI)) {
            return 10 - depth;
        }
        if (hasWinner(board, HUMAN)) {
            return depth - 10;
        }
        if (isDraw(board)) {
            return 0;
        }

        if (isMaximizing) {
            int best = Integer.MIN_VALUE;
            for (int move : getAvailableMoves(board)) {
                board[move] = AI;
                best = Math.max(best, minimax(board, false, depth + 1));
                board[move] = EMPTY;
            }
            return best;
        }

        int best = Integer.MAX_VALUE;
        for (int move : getAvailableMoves(board)) {
            board[move] = HUMAN;
            best = Math.min(best, minimax(board, true, depth + 1));
            board[move] = EMPTY;
        }
        return best;
    }

    /** Verifica si el símbolo dado tiene una línea completa (3 en raya) */
    public boolean hasWinner(char[] board, char symbol) {
        return getWinningLine(board, symbol) != null;
    }

    /**
     * Busca y retorna las 3 posiciones de la línea ganadora.
     * Retorna null si no hay línea completa para ese símbolo.
     */
    public int[] getWinningLine(char[] board, char symbol) {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };

        for (int[] line : lines) {
            if (board[line[0]] == symbol && board[line[1]] == symbol && board[line[2]] == symbol) {
                return line;
            }
        }
        return null;
    }

    /** Verifica si hay empate (tablero lleno sin ganador) */
    public boolean isDraw(char[] board) {
        if (hasWinner(board, HUMAN) || hasWinner(board, AI)) {
            return false;
        }
        for (char cell : board) {
            if (cell == EMPTY) {
                return false;
            }
        }
        return true;
    }

    /** Convierte el tablero a string para usarlo como clave en el mapa de aprendizaje */
    public String boardToState(char[] board) {
        return new String(board);
    }

    /** Busca si hay una casilla donde el símbolo dado puede ganar de inmediato */
    private int findImmediateWinningMove(char[] board, char symbol) {
        for (int move : getAvailableMoves(board)) {
            if (isWinningMove(board, move, symbol)) {
                return move;
            }
        }
        return -1;
    }

    /** Simula colocar el símbolo en la posición y verifica si eso genera una victoria */
    private boolean isWinningMove(char[] board, int move, char symbol) {
        char original = board[move];
        board[move] = symbol;
        boolean wins = hasWinner(board, symbol);
        board[move] = original;
        return wins;
    }

    /** Retorna la lista de posiciones vacías (jugadas disponibles) */
    private List<Integer> getAvailableMoves(char[] board) {
        List<Integer> moves = new ArrayList<>();
        for (int i = 0; i < board.length; i++) {
            if (board[i] == EMPTY) {
                moves.add(i);
            }
        }
        return moves;
    }
}
