// Mesmo ciclo do app Android (core/Pomodoro.kt): 4 focos, pausas curtas e uma longa no fim.
(function (root) {
  const PHASES = {
    focus: { id: 'focus', minutes: 25, title: 'Foco', instruction: 'Escolha uma tarefa só e trabalhe nela até o aviso. As redes ficam bloqueadas.' },
    break: { id: 'break', minutes: 5, title: 'Pausa curta', instruction: 'Levante, beba água, alongue as costas. As redes estão liberadas.' },
    longBreak: { id: 'longBreak', minutes: 15, title: 'Pausa longa', instruction: 'Quatro focos feitos. Descanse de verdade.' },
  };
  const ROUNDS = 4;
  const SCHEDULE = [];
  for (let round = 1; round <= ROUNDS; round++) {
    SCHEDULE.push([PHASES.focus, round], [round === ROUNDS ? PHASES.longBreak : PHASES.break, round]);
  }

  /** Fase em andamento, ou null se desligado (startedAt = 0) ou terminado. */
  function pomodoroAt(startedAt, now) {
    if (!(startedAt > 0) || now < startedAt) return null;
    let end = startedAt;
    for (const [phase, round] of SCHEDULE) {
      end += phase.minutes * 60000;
      if (now < end) return { phase, round, endsAt: end };
    }
    return null;
  }

  const api = { PHASES, ROUNDS, pomodoroAt };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
