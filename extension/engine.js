// Mesmas regras do app Android (core/GuardEngine.kt), em funções puras.
//
// - Abrir rede monitorada → pergunta.
// - "Terminei" → libera aquele site por graceMinutes.
// - "Estou procrastinando" → bloqueia TODAS as redes monitoradas por blockMinutes.
(function (root) {
  const MIN = 60000;

  function defaults() {
    const enabled = {};
    for (const s of root.Desprocrastina.SITES) enabled[s.id] = s.defaultOn;
    return { theme: 'escuro', blockMinutes: 5, graceMinutes: 10, enabled, blockedUntil: 0, allowedUntil: {} };
  }

  /** Completa o que veio do chrome.storage com os valores padrão. */
  function normalize(raw) {
    const d = defaults();
    raw = raw || {};
    return {
      theme: root.Desprocrastina.themeById(raw.theme).id,
      blockMinutes: Number(raw.blockMinutes) > 0 ? Number(raw.blockMinutes) : d.blockMinutes,
      graceMinutes: Number(raw.graceMinutes) > 0 ? Number(raw.graceMinutes) : d.graceMinutes,
      // Sites próprios começam ligados.
      enabled: Object.assign(d.enabled, Object.fromEntries((raw.customSites || []).map((h) => ['c:' + h, true])), raw.enabled || {}),
      customSites: Array.isArray(raw.customSites) ? raw.customSites : [],
      blockedUntil: Number(raw.blockedUntil) || 0,
      pomodoroStartedAt: Number(raw.pomodoroStartedAt) || 0,
      pomodoroRun: raw.pomodoroRun || null,
      plan: Object.assign({ task: '', step: '', when: '' }, raw.plan || {}),
      allowedUntil: Object.assign({}, raw.allowedUntil || {}),
    };
  }

  /** → { type: 'ignore' } | { type: 'prompt' } | { type: 'blocked', until, remainingMs } */
  function decide(state, siteId, now) {
    if (!state.enabled[siteId]) return { type: 'ignore' };
    // Pomodoro: no foco bloqueia; na pausa libera sem perguntar.
    const pomodoro = root.Desprocrastina.pomodoroAt(state.pomodoroStartedAt, now, state.pomodoroRun);
    if (pomodoro && pomodoro.phase.id === 'focus') {
      return { type: 'blocked', until: pomodoro.endsAt, remainingMs: pomodoro.endsAt - now, focus: true, total: pomodoro.minutes * MIN };
    }
    if (now < state.blockedUntil) {
      return { type: 'blocked', until: state.blockedUntil, remainingMs: state.blockedUntil - now };
    }
    if (pomodoro) return { type: 'ignore' };
    if (now < (state.allowedUntil[siteId] || 0)) return { type: 'ignore' };
    return { type: 'prompt' };
  }

  function finished(state, siteId, now) {
    const allowedUntil = Object.assign({}, state.allowedUntil, { [siteId]: now + state.graceMinutes * MIN });
    return Object.assign({}, state, { allowedUntil });
  }

  function procrastinating(state, now) {
    return Object.assign({}, state, { blockedUntil: now + state.blockMinutes * MIN, allowedUntil: {} });
  }

  function formatRemaining(ms) {
    const total = Math.max(0, Math.ceil(ms / 1000));
    const m = Math.floor(total / 60);
    const s = total % 60;
    return m + ':' + String(s).padStart(2, '0');
  }

  const api = { defaults, normalize, decide, finished, procrastinating, formatRemaining };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
