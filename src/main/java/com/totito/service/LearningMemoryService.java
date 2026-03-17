package com.totito.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LearningMemoryService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, int[]> humanMoveCountsByState = new ConcurrentHashMap<>();
    private final Path storagePath = Path.of("data", "human-learning.json");

    @PostConstruct
    public void init() {
        load();
    }

    public synchronized void recordHumanMove(String boardState, int moveIndex) {
        if (moveIndex < 0 || moveIndex > 8) {
            return;
        }
        int[] counts = humanMoveCountsByState.computeIfAbsent(boardState, key -> new int[9]);
        counts[moveIndex]++;
        save();
    }

    public OptionalInt predictMostLikelyHumanMove(String boardState, List<Integer> availableMoves) {
        int[] counts = humanMoveCountsByState.get(boardState);
        if (counts == null || availableMoves.isEmpty()) {
            return OptionalInt.empty();
        }

        int bestMove = -1;
        int bestCount = -1;
        for (int move : availableMoves) {
            if (counts[move] > bestCount) {
                bestCount = counts[move];
                bestMove = move;
            }
        }

        return bestMove >= 0 ? OptionalInt.of(bestMove) : OptionalInt.empty();
    }

    public int learnedStatesCount() {
        return humanMoveCountsByState.size();
    }

    public int totalRecordedMoves() {
        int total = 0;
        for (int[] counts : humanMoveCountsByState.values()) {
            for (int count : counts) {
                total += count;
            }
        }
        return total;
    }

    public Map<String, int[]> getAllLearningData() {
        Map<String, int[]> copy = new HashMap<>();
        for (Map.Entry<String, int[]> entry : humanMoveCountsByState.entrySet()) {
            copy.put(entry.getKey(), Arrays.copyOf(entry.getValue(), entry.getValue().length));
        }
        return copy;
    }

    public synchronized void resetLearning() {
        humanMoveCountsByState.clear();
        try {
            Files.deleteIfExists(storagePath);
        } catch (IOException ignored) {
        }
    }

    private synchronized void load() {
        try {
            if (!Files.exists(storagePath)) {
                return;
            }
            Map<String, int[]> loaded = objectMapper.readValue(
                    storagePath.toFile(),
                    new TypeReference<>() {
                    }
            );
            humanMoveCountsByState.clear();
            humanMoveCountsByState.putAll(loaded);
        } catch (IOException ignored) {
        }
    }

    private synchronized void save() {
        try {
            Files.createDirectories(storagePath.getParent());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), humanMoveCountsByState);
        } catch (IOException ignored) {
        }
    }
}
