const boardElement = document.getElementById('board');
const statusElement = document.getElementById('status');
const statsPanel = document.getElementById('statsPanel');
const statsLearned = document.getElementById('statsLearned');
const statsRecorded = document.getElementById('statsRecorded');
const statsSkill = document.getElementById('statsSkill');
const newGameBtn = document.getElementById('newGameBtn');
const refreshLearningBtn = document.getElementById('refreshLearningBtn');
const resetLearningBtn = document.getElementById('resetLearningBtn');
const modal = document.getElementById('modal');
const modalYes = document.getElementById('modalYes');
const modalNo = document.getElementById('modalNo');

let currentGame = null;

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

function symbolView(value) {
    return value === '-' ? '' : value;
}

function isGameFinished(status) {
    return status === 'HUMAN_WIN' || status === 'AI_WIN' || status === 'DRAW';
}

function normalizeBoard(board) {
    if (Array.isArray(board)) {
        return board;
    }
    if (typeof board === 'string') {
        return board.split('');
    }
    return [];
}

function renderBoard(game) {
    boardElement.innerHTML = '';

    const boardValues = normalizeBoard(game.board);

    boardValues.forEach((value, index) => {
        const cellButton = document.createElement('button');
        cellButton.className = 'cell';
        cellButton.type = 'button';
        cellButton.textContent = symbolView(value);

        const blocked = value !== '-' || !game.humanTurn || isGameFinished(game.status);
        cellButton.disabled = blocked;
        cellButton.addEventListener('click', () => playMove(index));
        boardElement.appendChild(cellButton);
    });
}

function renderStatus(game) {
    statusElement.textContent = game.message;
}

async function updateStatsDisplay(data) {
    const recordedMoves = Number.isInteger(data.recordedMoves) ? data.recordedMoves : 0;
    const learnedStates = Number.isInteger(data.learnedStates) ? data.learnedStates : 0;
    const skillLevel = Number.isInteger(data.skillLevel) ? data.skillLevel : 0;
    
    statsLearned.textContent = learnedStates;
    statsRecorded.textContent = recordedMoves;
    statsSkill.textContent = skillLevel + '%';
}

async function loadLearning() {
    refreshLearningBtn.disabled = true;
    const originalButtonText = refreshLearningBtn.textContent;
    refreshLearningBtn.textContent = '⏳ Cargando...';

    try {
        const response = await apiFetch('/api/game/learning');
        if (!response.ok) {
            throw new Error('No se pudo obtener el aprendizaje.');
        }

        const data = await response.json();
        await updateStatsDisplay(data);
        statusElement.textContent = '✓ Estadísticas actualizadas';
    } catch (error) {
        const message = error instanceof Error ? error.message : 'Error desconocido.';
        statusElement.textContent = `✗ Error: ${message}`;
    } finally {
        refreshLearningBtn.disabled = false;
        refreshLearningBtn.textContent = originalButtonText;
    }
}

async function newGame() {
    const response = await apiFetch('/api/game/new', {
        method: 'POST'
    });

    currentGame = await response.json();
    renderBoard(currentGame);
    renderStatus(currentGame);
    await loadLearning();
}

async function playMove(index) {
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
    await loadLearning();
}

function showResetModal() {
    modal.classList.add('show');
}

function hideResetModal() {
    modal.classList.remove('show');
}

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

newGameBtn.addEventListener('click', newGame);
refreshLearningBtn.addEventListener('click', loadLearning);
resetLearningBtn.addEventListener('click', showResetModal);
modalYes.addEventListener('click', confirmReset);
modalNo.addEventListener('click', hideResetModal);

newGame();
