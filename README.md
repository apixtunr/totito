# Totito Inteligente 🎮

Juego de Totito (3 rayas) con IA que aprende de forma incremental de los patrones de juego del usuario.

## Características

- **IA Inteligente**: Usa algoritmo minimax combinado con memoria de patrones del jugador humano.
- **Aprendizaje Incremental**: La IA comienza como "novata" y mejora conforme acumula experiencia.
- **Persistencia**: Los patrones aprendidos se guardan en disco entre sesiones.
- **Interfaz Web**: HTML5/CSS3/JavaScript con UX clara y responsiva.
- **API REST**: Endpoints para nuevas partidas, movimientos y estadísticas de aprendizaje.

## Tecnologías

- **Backend**: Spring Boot 3.5.11, Java 21
- **Frontend**: HTML5, CSS3, Vanilla JavaScript
- **Build**: Maven 3.9+

## Instalación

```bash
git clone https://github.com/tu-usuario/totito.git
cd totito
mvn spring-boot:run
```

Luego abre en navegador: **http://localhost:8080**

## Como jugar

- Juegas con **X**, la IA usa **O**.
- Haz clic en una casilla para jugar.
- Botón **Nueva partida**: reinicia el tablero.
- Botón **📊 Ver estadísticas**: consulta el aprendizaje actual (estados, jugadas, habilidad%).
- Botón **🔄 Reiniciar IA**: limpia la memoria y IA vuelve a nivel inicial (novata).

## Estructura del proyecto

```
src/
├── main/java/com/totito/
│   ├── TotitoApplication.java       # Arranque Spring Boot
│   ├── controller/GameController.java # API REST
│   ├── service/
│   │   ├── GameService.java         # Lógica de partidas
│   │   ├── TotitoAiService.java     # Motor IA con minimax
│   │   └── LearningMemoryService.java # Persistencia de aprendizaje
│   └── model/
│       ├── GameSnapshot.java        # Estado de partida
│       ├── GameStatus.java          # Enum de estados
│       └── MoveRequest.java         # DTO para movimientos
└── resources/
    └── static/
        ├── index.html               # UI principal
        ├── app.js                   # Lógica cliente
        └── style.css                # Estilos
```

## API Endpoints

### POST /api/game/new
Inicia nueva partida.

**Respuesta**: Snapshot con board, estado, turno, mensaje.

### POST /api/game/human-move
Registra movimiento del humano.

**Body**: `{"index": 0-8}`

**Respuesta**: Snapshot actualizado con la respuesta de la IA.

### GET /api/game/learning
Obtiene estadísticas de aprendizaje.

**Respuesta**:
```json
{
  "learnedStates": 49,
  "recordedMoves": 115,
  "skillLevel": 96,
  "examples": {...}
}
```

### POST /api/game/learning/reset
Reinicia la memoria de aprendizaje de la IA.

**Respuesta**: Confirmación con valores en 0.

## Lógica de aprendizaje

La IA tiene 3 etapas de habilidad basadas en `recordedMoves`:

1. **Novata (0-40 jugadas)**: Juega explorando, puede no bloquear.
2. **Media (40-120 jugadas)**: Mezcla patrones aprendidos + heurística.
3. **Avanzada (120+ jugadas)**: Minimax + ajuste por patrones.

Cada movimiento humano se guarda por estado de tablero (`data/human-learning.json`).

## Compilar y empaquetar

```bash
mvn -DskipTests package
```

JAR generado en `target/totito-0.0.1-SNAPSHOT.jar`

Ejecutar JAR:
```bash
java -jar target/totito-0.0.1-SNAPSHOT.jar
```

## Licencia

MIT

## Autor

Desarrollado con Spring Boot y Vanilla JS.
