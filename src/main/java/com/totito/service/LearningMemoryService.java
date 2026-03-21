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

/**
 * Servicio de memoria y aprendizaje.
 * Registra las jugadas del humano por estado del tablero y las persiste en disco.
 * La IA usa estos datos para predecir qué jugará el humano.
 *
 * Estructura de datos:
 *   Mapa donde la clave es el estado del tablero (ej: "X-O--X---")
 *   y el valor es un array de 9 enteros con el conteo de veces que
 *   el humano eligió cada posición en ese estado.
 */
@Service
public class LearningMemoryService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    // Mapa: estado del tablero → conteo de jugadas humanas por posición
    private final Map<String, int[]> humanMoveCountsByState = new ConcurrentHashMap<>();
    // Ruta del archivo donde se persiste el aprendizaje
    private final Path storagePath = Path.of("data", "human-learning.json");

    /** Carga los datos de aprendizaje del disco al iniciar la aplicación */
    @PostConstruct
    public void init() {
        load();
    }

    /**
     * Registra una jugada del humano: incrementa el contador de la posición
     * elegida para el estado actual del tablero y guarda en disco.
     */
    public synchronized void recordHumanMove(String boardState, int moveIndex) {
        if (moveIndex < 0 || moveIndex > 8) {
            return;
        }
        int[] counts = humanMoveCountsByState.computeIfAbsent(boardState, key -> new int[9]);
        counts[moveIndex]++;
        save();
    }

    /**
     * Predice la jugada más probable del humano para un estado dado.
     * Retorna la posición con mayor conteo entre las casillas disponibles.
     */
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

    /** Cantidad de estados de tablero distintos que la IA ha observado */
    public int learnedStatesCount() {
        return humanMoveCountsByState.size();
    }

    /** Suma total de todas las jugadas humanas registradas */
    public int totalRecordedMoves() {
        int total = 0;
        for (int[] counts : humanMoveCountsByState.values()) {
            for (int count : counts) {
                total += count;
            }
        }
        return total;
    }

    /** Retorna una copia de todos los datos de aprendizaje (para las estadísticas) */
    public Map<String, int[]> getAllLearningData() {
        Map<String, int[]> copy = new HashMap<>();
        for (Map.Entry<String, int[]> entry : humanMoveCountsByState.entrySet()) {
            copy.put(entry.getKey(), Arrays.copyOf(entry.getValue(), entry.getValue().length));
        }
        return copy;
    }

    /** Borra toda la memoria aprendida y elimina el archivo de disco */
    public synchronized void resetLearning() {
        humanMoveCountsByState.clear();
        try {
            Files.deleteIfExists(storagePath);
        } catch (IOException ignored) {
        }
    }

    /** Lee los datos de aprendizaje desde el archivo JSON en disco */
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

    /** Guarda los datos de aprendizaje en el archivo JSON en disco */
    private synchronized void save() {
        try {
            Files.createDirectories(storagePath.getParent());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), humanMoveCountsByState);
        } catch (IOException ignored) {
        }
    }
}
