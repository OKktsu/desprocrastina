// Mesmo ciclo do app Android (core/Pomodoro.kt): focos, pausas curtas e uma longa no fim.
(function (root) {
  const PHASES = {
    focus: { id: 'focus', title: 'Foco', instruction: 'Escolha uma tarefa só e trabalhe nela até o aviso. As redes ficam bloqueadas.' },
    break: { id: 'break', title: 'Pausa curta', instruction: 'Agora é o momento de descansar. Levante, beba água, olhe para longe.' },
    longBreak: { id: 'longBreak', title: 'Pausa longa', instruction: 'Agora é o momento de descansar de verdade.' },
  };
  const DEFAULT_CONFIG = { focus: 25, shortBreak: 5, longBreak: 15, rounds: 4 };
  /** Um foco só de 5 minutos, para vencer o começo. */
  const QUICK_CONFIG = { focus: 5, shortBreak: 0, longBreak: 0, rounds: 1 };

  const pomodoroConfig = (raw) => Object.assign({}, DEFAULT_CONFIG, raw || {});

  /** Fase em andamento, ou null se desligado (startedAt = 0) ou terminado. */
  function pomodoroAt(startedAt, now, config) {
    if (!(startedAt > 0) || now < startedAt) return null;
    const c = pomodoroConfig(config);
    let end = startedAt;
    for (let round = 1; round <= c.rounds; round++) {
      const last = round === c.rounds;
      const parts = [[PHASES.focus, c.focus], last ? [PHASES.longBreak, c.longBreak] : [PHASES.break, c.shortBreak]];
      for (const [phase, minutes] of parts) {
        end += minutes * 60000;
        if (now < end) return { phase, minutes, round, rounds: c.rounds, endsAt: end };
      }
    }
    return null;
  }

  const api = { PHASES, DEFAULT_CONFIG, QUICK_CONFIG, pomodoroConfig, pomodoroAt };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
