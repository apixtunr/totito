package com.totito.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class TotitoAiService {

    private static final char HUMAN = 'X';
    private static final char AI = 'O';
    private static final char EMPTY = '-';

    private final LearningMemoryService learningMemoryService;

    public TotitoAiService(LearningMemoryService learningMemoryService) {
        this.learningMemoryService = learningMemoryService;
    }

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
        int bestScore = Integer.MIN_VALUE;
        List<Integer> bestMoves = new ArrayList<>();

        for (int move : availableMoves) {
            board[move] = AI;
            int score = minimax(board, false, 0);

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

    private double getSkillLevel() {
        // Escala 0..1 en función de la cantidad de jugadas humanas registradas.
        int totalMoves = learningMemoryService.totalRecordedMoves();
        return Math.min(1.0, totalMoves / 120.0);
    }

    private boolean shouldUseTacticalMove(double skillLevel, double minSkillToStart) {
        if (skillLevel <= 0.0) {
            return false;
        }
        if (skillLevel < minSkillToStart) {
            return ThreadLocalRandom.current().nextDouble() < skillLevel;
        }
        return ThreadLocalRandom.current().nextDouble() < (0.55 + (0.45 * skillLevel));
    }

    private int chooseExploratoryMove(List<Integer> availableMoves) {
        int randomIndex = ThreadLocalRandom.current().nextInt(availableMoves.size());
        return availableMoves.get(randomIndex);
    }

    private int chooseLearningDrivenMove(char[] board) {
        OptionalInt learned = learningMemoryService.predictMostLikelyHumanMove(boardToState(board), getAvailableMoves(board));
        if (learned.isEmpty()) {
            return -1;
        }
        return learned.getAsInt();
    }

    private int chooseHeuristicMove(char[] board, List<Integer> availableMoves) {
        if (availableMoves.contains(4)) {
            return 4;
        }

        int[] corners = {0, 2, 6, 8};
        for (int corner : corners) {
            if (board[corner] == EMPTY) {
                return corner;
            }
        }

        return chooseExploratoryMove(availableMoves);
    }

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

    public boolean hasWinner(char[] board, char symbol) {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };

        for (int[] line : lines) {
            if (board[line[0]] == symbol && board[line[1]] == symbol && board[line[2]] == symbol) {
                return true;
            }
        }
        return false;
    }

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

    public String boardToState(char[] board) {
        return new String(board);
    }

    private int findImmediateWinningMove(char[] board, char symbol) {
        for (int move : getAvailableMoves(board)) {
            if (isWinningMove(board, move, symbol)) {
                return move;
            }
        }
        return -1;
    }

    private boolean isWinningMove(char[] board, int move, char symbol) {
        char original = board[move];
        board[move] = symbol;
        boolean wins = hasWinner(board, symbol);
        board[move] = original;
        return wins;
    }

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
