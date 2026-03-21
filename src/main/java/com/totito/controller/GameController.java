package com.totito.controller;

import com.totito.model.GameSnapshot;
import com.totito.model.MoveRequest;
import com.totito.service.GameService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * RestController que expone los endpoints de la API del juego.
 * Mapea las rutas bajo /api/game.
 */
@RestController
@RequestMapping("/api/game")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    /** POST /api/game/new - Crea una nueva partida con el tablero vacío */
    @PostMapping("/new")
    public ResponseEntity<GameSnapshot> newGame() {
        return ResponseEntity.ok(gameService.newGame());
    }

    /** POST /api/game/human-move - Recibe la jugada del humano (índice 0-8) */
    @PostMapping("/human-move")
    public ResponseEntity<GameSnapshot> humanMove(@RequestBody MoveRequest request) {
        if (request == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        return ResponseEntity.ok(gameService.humanMove(request.index()));
    }

    /** GET /api/game/learning - Devuelve estadísticas de aprendizaje de la IA */
    @GetMapping("/learning")
    public ResponseEntity<Map<String, Object>> learningStats() {
        return ResponseEntity.ok(gameService.learningStats());
    }

    /** POST /api/game/learning/reset - Borra toda la memoria aprendida de la IA */
    @PostMapping("/learning/reset")
    public ResponseEntity<Map<String, Object>> resetLearning() {
        return ResponseEntity.ok(gameService.resetLearning());
    }
}
