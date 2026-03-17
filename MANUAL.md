# Manual de Totito Inteligente

## 1. Objetivo
Este proyecto implementa un juego de Totito (3 rayas) con:
- Backend en Spring Boot (Java 21).
- Frontend HTML/CSS/JavaScript.
- IA con estrategia minimax + memoria de patrones del jugador humano.

## 2. Requisitos
- Java 21 instalado.
- Maven 3.9+ (o wrapper si luego se agrega).

## 3. Ejecutar el proyecto
Desde la carpeta raiz del proyecto:

```bash
mvn spring-boot:run
```

Abrir en navegador:

- http://localhost:8080

## 4. Como jugar
- El humano usa `X`.
- La IA usa `O`.
- Haz clic en una casilla para jugar tu turno.
- Las estadisticas de aprendizaje (estados aprendidos, jugadas registradas y habilidad IA) se muestran en el tablero y se actualizan automaticamente despues de cada jugada.
- Boton `Nueva partida`: reinicia tablero.
- Boton `Reiniciar memoria IA`: borra lo aprendido y vuelve a nivel inicial.

## 5. Como aprende la IA
La IA registra la jugada humana por estado del tablero:
1. Antes de que juegue el humano, se toma el estado actual del tablero (ejemplo: `X-O--X---`).
2. Se incrementa el contador de la posicion elegida por el humano en ese estado.
3. Esos datos se guardan en disco y se reutilizan en partidas futuras.

Archivo persistente:
- `data/human-learning.json`

## 6. Logica de decision de la IA
La IA no empieza jugando perfecto. Tiene etapas de habilidad basadas en experiencia acumulada (`recordedMoves`):
1. Etapa inicial (baja experiencia): juega explorando y puede cometer errores, incluso no bloquear siempre.
2. Etapa media: combina patrones aprendidos + heuristicas (centro/esquinas).
3. Etapa avanzada: usa minimax con ajustes por aprendizaje.

Esto permite aprendizaje incremental real desde una IA "novata" hasta una IA mas fuerte.

## 7. Estructura principal
- `src/main/java/com/totito/TotitoApplication.java`: arranque Spring Boot.
- `src/main/java/com/totito/controller/GameController.java`: API REST.
- `src/main/java/com/totito/service/GameService.java`: estado de partida y flujo de turnos.
- `src/main/java/com/totito/service/TotitoAiService.java`: estrategia IA.
- `src/main/java/com/totito/service/LearningMemoryService.java`: persistencia de aprendizaje.
- `src/main/resources/static/index.html`: UI del juego.
- `src/main/resources/static/app.js`: logica cliente.
- `src/main/resources/static/style.css`: estilos.

## 8. Endpoints API
### POST /api/game/new
Inicia nueva partida.

Respuesta (ejemplo):

```json
{
  "board": "---------",
  "humanTurn": true,
  "status": "IN_PROGRESS",
  "message": "Tu turno",
  "aiLastMove": -1
}
```

### POST /api/game/human-move
Registra jugada humana.

Body:

```json
{
  "index": 4
}
```

Respuesta: snapshot actualizado de la partida.

### GET /api/game/learning
Obtiene estadisticas de aprendizaje.

Respuesta (ejemplo):

```json
{
  "learnedStates": 21,
  "recordedMoves": 128,
  "skillLevel": 100,
  "examples": {
    "---------": [0,0,1,0,9,0,0,0,0]
  }
}
```

### POST /api/game/learning/reset
Reinicia memoria de aprendizaje de la IA.

Respuesta (ejemplo):

```json
{
  "message": "Memoria de la IA reiniciada.",
  "learnedStates": 0,
  "recordedMoves": 0,
  "skillLevel": 0
}
```

## 9. Compilar paquete
```bash
mvn -DskipTests package
```

Jar generado en:
- `target/totito-0.0.1-SNAPSHOT.jar`

## 10. Solucion de problemas comunes
### El boton Nueva partida da error en board
Si aparece error por tipo de `board`, confirmar que en frontend se normaliza string/array en `app.js`.

### No levanta en puerto 8080
Verificar que no haya otro proceso usando 8080 y revisar logs de arranque.

### No se guarda aprendizaje
Verificar permisos de escritura sobre carpeta `data/`.

## 11. Mejores practicas recomendadas (siguientes pasos)
- Agregar pruebas unitarias para IA y servicio de juego.
- Separar estado de juego por sesion/usuario para multijugador web real.
- Limitar o paginar `examples` en endpoint de aprendizaje para no crecer sin control.
