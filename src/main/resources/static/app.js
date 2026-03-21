// ============================================================
// app.js - Lógica principal del cliente (frontend) de Totito
// Se encarga de comunicarse con la API del backend,
// dibujar el tablero, mostrar resultados y estadísticas.
// ============================================================

// --- Referencias a elementos del DOM ---
const boardElement = document.getElementById('board');       // Contenedor de la cuadrícula 3x3
const statusElement = document.getElementById('status');     // Texto de estado ("Tu turno", etc.)
const statsPanel = document.getElementById('statsPanel');   // Panel de estadísticas de aprendizaje
const statsLearned = document.getElementById('statsLearned'); // Número de estados aprendidos
const statsRecorded = document.getElementById('statsRecorded'); // Número de jugadas registradas
const statsSkill = document.getElementById('statsSkill');   // Porcentaje de habilidad de la IA
const newGameBtn = document.getElementById('newGameBtn');   // Botón "Nueva partida"
const resetLearningBtn = document.getElementById('resetLearningBtn'); // Botón "Reiniciar IA"
const modal = document.getElementById('modal');             // Modal de confirmación para reiniciar IA
const modalYes = document.getElementById('modalYes');       // Botón "Sí, reiniciar" del modal
const modalNo = document.getElementById('modalNo');         // Botón "Cancelar" del modal

// Estado actual de la partida recibido del servidor
let currentGame = null;

/**
 * Hace una petición HTTP al backend sin usar caché del navegador.
 * Envuelve fetch() agregando headers para evitar respuestas cacheadas.
 */
async function apiFetch(url, options = {}) {
    const response = await fetch(url, {
        cache: 'no-store',
        ...options,
        headers: {
            ...(options.headers || {}),
            'Cache-Control': 'no-cache'
        }
    });
    return response;
}

/**
 * Convierte el valor interno de una casilla a texto visible.
 * '-' (vacía) se muestra como cadena vacía; 'X' u 'O' se muestran tal cual.
 */
function symbolView(value) {
    return value === '-' ? '' : value;
}

/**
 * Verifica si la partida ya terminó (alguien ganó o hubo empate).
 */
function isGameFinished(status) {
    return status === 'HUMAN_WIN' || status === 'AI_WIN' || status === 'DRAW';
}

/**
 * Normaliza el tablero recibido del servidor.
 * Puede venir como array de caracteres o como string (ej: "X-O--X---").
 * Retorna siempre un array para poder iterar con forEach.
 */
function normalizeBoard(board) {
    if (Array.isArray(board)) {
        return board;
    }
    if (typeof board === 'string') {
        return board.split('');
    }
    return [];
}

// Todas las combinaciones posibles de línea ganadora (filas, columnas, diagonales)
const WIN_LINES = [
    [0, 1, 2], [3, 4, 5], [6, 7, 8],  // filas
    [0, 3, 6], [1, 4, 7], [2, 5, 8],  // columnas
    [0, 4, 8], [2, 4, 6]              // diagonales
];

/**
 * Obtiene la línea ganadora desde el estado del juego.
 * El backend envía winLine como array de 3 posiciones cuando hay ganador.
 */
function getWinLine(game) {
    if (game.winLine) return game.winLine;
    return null;
}

/**
 * Mapa de coordenadas centrales (en porcentaje) de cada celda en el tablero.
 * Se usa para calcular dónde dibujar la línea ganadora.
 * Cada posición (0-8) corresponde a una celda en la cuadrícula 3x3.
 */
const CELL_CENTERS = {
    0: [16.6, 16.6], 1: [50, 16.6], 2: [83.3, 16.6],
    3: [16.6, 50],    4: [50, 50],    5: [83.3, 50],
    6: [16.6, 83.3], 7: [50, 83.3], 8: [83.3, 83.3]
};

/**
 * Dibuja una línea SVG que cruza las 3 casillas ganadoras.
 * Si no hay línea ganadora, oculta el SVG.
 */
function renderWinLine(winLine) {
    const overlay = document.getElementById('winLineOverlay');
    const line = document.getElementById('winLineSvg');

    if (!winLine || winLine.length < 2) {
        overlay.classList.remove('show');
        return;
    }

    // Tomar la primera y última celda de la línea para los extremos
    const [x1, y1] = CELL_CENTERS[winLine[0]];
    const [x2, y2] = CELL_CENTERS[winLine[winLine.length - 1]];

    // Convertir porcentajes al viewBox de 300x300
    line.setAttribute('x1', x1 * 3);
    line.setAttribute('y1', y1 * 3);
    line.setAttribute('x2', x2 * 3);
    line.setAttribute('y2', y2 * 3);

    overlay.classList.add('show');
}

/**
 * Dibuja o actualiza el tablero en la pantalla.
 * Si las celdas ya existen, solo actualiza su contenido (evita parpadeo).
 * Si no existen, las crea desde cero.
 * También resalta en verde las celdas de la línea ganadora
 * y dibuja la línea que las cruza.
 */
function renderBoard(game) {
    const boardValues = normalizeBoard(game.board);
    const existingCells = boardElement.querySelectorAll('.cell');
    const winLine = getWinLine(game);

    if (existingCells.length === boardValues.length) {
        // Las celdas ya existen: solo actualizar texto, estado y estilo
        boardValues.forEach((value, index) => {
            existingCells[index].textContent = symbolView(value);
            existingCells[index].disabled = value !== '-' || !game.humanTurn || isGameFinished(game.status);
            existingCells[index].classList.toggle('cell-win', winLine !== null && winLine.includes(index));
        });
    } else {
        // Primera vez: crear las 9 celdas del tablero
        boardElement.innerHTML = '';
        boardValues.forEach((value, index) => {
            const cellButton = document.createElement('button');
            cellButton.className = 'cell';
            cellButton.type = 'button';
            cellButton.textContent = symbolView(value);
            cellButton.disabled = value !== '-' || !game.humanTurn || isGameFinished(game.status);
            if (winLine !== null && winLine.includes(index)) {
                cellButton.classList.add('cell-win');
            }
            cellButton.addEventListener('click', () => playMove(index));
            boardElement.appendChild(cellButton);
        });
    }

    // Dibujar la línea que cruza las casillas ganadoras
    renderWinLine(winLine);
}

// Temporizador para cerrar el modal de resultado automáticamente
let resultTimeout = null;

/**
 * Actualiza el texto de estado y muestra un modal con el resultado
 * cuando la partida termina (victoria, derrota o empate).
 * El modal se cierra solo después de 2 segundos.
 */
function renderStatus(game) {
    statusElement.textContent = game.message;

    const resultModal = document.getElementById('resultModal');
    const resultContent = document.getElementById('resultModalContent');
    const resultIcon = document.getElementById('resultIcon');
    const resultText = document.getElementById('resultText');

    // Cancelar temporizador anterior si existe
    if (resultTimeout) {
        clearTimeout(resultTimeout);
        resultTimeout = null;
    }

    // Mostrar modal según el resultado de la partida
    if (game.status === 'HUMAN_WIN') {
        resultIcon.textContent = '🏆';
        resultText.textContent = '¡Ganaste!';
        resultContent.className = 'result-modal-content result-win';
        resultModal.classList.add('show');
    } else if (game.status === 'AI_WIN') {
        resultIcon.textContent = '🤖';
        resultText.textContent = 'La IA ganó';
        resultContent.className = 'result-modal-content result-lose';
        resultModal.classList.add('show');
    } else if (game.status === 'DRAW') {
        resultIcon.textContent = '🤝';
        resultText.textContent = 'Empate';
        resultContent.className = 'result-modal-content result-draw';
        resultModal.classList.add('show');
    } else {
        // Partida en progreso: ocultar modal
        resultModal.classList.remove('show');
        return;
    }

    // Cerrar el modal automáticamente después de 2 segundos
    resultTimeout = setTimeout(() => {
        resultModal.classList.remove('show');
    },1500);
}

/**
 * Actualiza los valores del panel de estadísticas en la UI.
 * Recibe un objeto con learnedStates, recordedMoves y skillLevel.
 */
async function updateStatsDisplay(data) {
    const recordedMoves = Number.isInteger(data.recordedMoves) ? data.recordedMoves : 0;
    const learnedStates = Number.isInteger(data.learnedStates) ? data.learnedStates : 0;
    const skillLevel = Number.isInteger(data.skillLevel) ? data.skillLevel : 0;
    
    statsLearned.textContent = learnedStates;
    statsRecorded.textContent = recordedMoves;
    statsSkill.textContent = skillLevel + '%';
}

/**
 * Consulta las estadísticas de aprendizaje en segundo plano (sin feedback visual).
 * Se usa después de cada jugada y al crear nueva partida para mantener
 * el panel actualizado sin interrumpir la experiencia de juego.
 */
async function loadLearningSilent() {
    try {
        const response = await apiFetch('/api/game/learning');
        if (response.ok) {
            const data = await response.json();
            updateStatsDisplay(data);
        }
    } catch (_) { /* silencioso: no mostrar error al usuario */ }
}

/**
 * Inicia una nueva partida llamando al backend.
 * Limpia el tablero y actualiza las estadísticas.
 */
async function newGame() {
    const response = await apiFetch('/api/game/new', {
        method: 'POST'
    });

    currentGame = await response.json();
    renderBoard(currentGame);
    renderStatus(currentGame);
    loadLearningSilent();
}

/**
 * Envía la jugada del humano al backend.
 * Recibe la posición (0-8) de la casilla donde hizo clic.
 * El backend responde con el tablero actualizado (incluye la jugada de la IA).
 */
async function playMove(index) {
    // Ignorar si no hay partida, no es turno del humano o el juego terminó
    if (!currentGame || !currentGame.humanTurn || isGameFinished(currentGame.status)) {
        return;
    }

    const response = await apiFetch('/api/game/human-move', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify({index})
    });

    currentGame = await response.json();
    renderBoard(currentGame);
    renderStatus(currentGame);
    loadLearningSilent();
}

/** Muestra el modal de confirmación para reiniciar la memoria de la IA */
function showResetModal() {
    modal.classList.add('show');
}

/** Oculta el modal de confirmación */
function hideResetModal() {
    modal.classList.remove('show');
}

/**
 * Confirma el reinicio de la memoria de la IA.
 * Llama al endpoint de reset, limpia las estadísticas e inicia nueva partida.
 */
async function confirmReset() {
    hideResetModal();
    resetLearningBtn.disabled = true;
    const originalButtonText = resetLearningBtn.textContent;
    resetLearningBtn.textContent = '⏳ Reiniciando...';

    try {
        const response = await apiFetch('/api/game/learning/reset', {
            method: 'POST'
        });
        if (!response.ok) {
            throw new Error('No se pudo reiniciar la memoria.');
        }

        await updateStatsDisplay({ learnedStates: 0, recordedMoves: 0, skillLevel: 0 });
        statusElement.textContent = '✓ Memoria reiniciada. IA en nivel inicial.';
        await newGame();
    } catch (error) {
        const message = error instanceof Error ? error.message : 'Error desconocido.';
        statusElement.textContent = `✗ Error: ${message}`;
    } finally {
        resetLearningBtn.disabled = false;
        resetLearningBtn.textContent = originalButtonText;
    }
}

// --- Registro de eventos de los botones ---
newGameBtn.addEventListener('click', newGame);                // Botón "Nueva partida"
resetLearningBtn.addEventListener('click', showResetModal);   // Botón "Reiniciar IA" → abre modal
modalYes.addEventListener('click', confirmReset);             // Confirmar reinicio en el modal
modalNo.addEventListener('click', hideResetModal);            // Cancelar reinicio en el modal

// Iniciar la primera partida al cargar la página
newGame();
