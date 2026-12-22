// Roda nas redes sociais: pergunta, bloqueia e mostra a contagem regressiva.
// A interface usa só APIs do DOM (nada de innerHTML) e Shadow DOM para o CSS do site não interferir.
(function () {
  const D = self.Desprocrastina;
  const site = D.siteForHost(location.hostname);
  if (!site) return;

  let mode = 'ignore'; // 'ignore' | 'prompt' | 'blocked'
  let host = null;
  let countdownEl = null;
  let blockedUntil = 0;
  let ticker = null;
  let mediaTimer = null;
  let ringEl = null;
  let themeState = null;

  const CSS = `
    :host { all: initial; }
    .wrap { position: fixed; inset: 0; z-index: 2147483647; background: var(--bg); color: var(--text);
      display: flex; flex-direction: column; align-items: center; justify-content: center;
      padding: 32px; box-sizing: border-box; text-align: center;
      font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
    h1 { margin: 0 0 8px; font-size: 30px; font-family: var(--title-font); }
    p { margin: 0 0 24px; font-size: 16px; color: var(--muted); max-width: 420px; }
    svg { margin-bottom: 16px; }
    .big { font-size: 48px; font-weight: 700; font-variant-numeric: tabular-nums; fill: var(--text); }
    button { width: min(400px, 100%); margin-top: 12px; padding: 16px; border-radius: var(--radius);
      font: 600 17px system-ui, sans-serif; cursor: pointer; border: 2px solid; }
    .ok { background: var(--primary); border-color: var(--primary); color: var(--on-primary); }
    .bad { background: transparent; border-color: var(--alert); color: var(--alert); }
    button:hover { filter: brightness(1.08); }
  `;

  /** Anel aberto (logo) ou, com `withTrack`, o anel da contagem regressiva. */
  function ring(size, width, withTrack) {
    const NS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('width', size);
    svg.setAttribute('height', size);
    svg.setAttribute('viewBox', `0 0 ${size} ${size}`);
    const circle = (stroke) => {
      const c = document.createElementNS(NS, 'circle');
      c.setAttribute('cx', size / 2);
      c.setAttribute('cy', size / 2);
      c.setAttribute('r', (size - width) / 2);
      c.setAttribute('fill', 'none');
      c.setAttribute('stroke-width', width);
      c.style.stroke = `var(${stroke})`;
      svg.appendChild(c);
      return c;
    };
    if (withTrack) circle('--line');
    const arc = circle('--primary');
    const length = Math.PI * (size - width);
    arc.setAttribute('transform', `rotate(-90 ${size / 2} ${size / 2})`);
    const setFraction = (f) => arc.setAttribute('stroke-dasharray', `${length * Math.max(0, Math.min(1, f))} ${length}`);
    setFraction(0.82);
    const label = document.createElementNS(NS, 'text');
    label.setAttribute('x', '50%');
    label.setAttribute('y', '50%');
    label.setAttribute('text-anchor', 'middle');
    label.setAttribute('dominant-baseline', 'central');
    label.setAttribute('class', 'big');
    svg.appendChild(label);
    return { svg, label, setFraction };
  }

  function applyTheme(state) {
    themeState = state;
    if (host) D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => host.style.setProperty(k, v));
  }

  function el(tag, cls, text) {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text != null) e.textContent = text;
    return e;
  }

  function mount(children) {
    unmount();
    host = document.createElement('div');
    const shadow = host.attachShadow({ mode: 'closed' });
    const style = document.createElement('style');
    style.textContent = CSS;
    const wrap = el('div', 'wrap');
    children.forEach((c) => wrap.appendChild(c));
    shadow.append(style, wrap);
    (document.documentElement || document).appendChild(host);
    if (themeState) applyTheme(themeState);
    // Pausa vídeos/áudio que estiverem tocando por trás (TikTok e cia. dão autoplay).
    const pauseAll = () => document.querySelectorAll('video, audio').forEach((m) => { try { m.pause(); } catch (_) {} });
    pauseAll();
    mediaTimer = setInterval(pauseAll, 500);
  }

  function unmount() {
    if (host) host.remove();
    host = null;
    countdownEl = null;
    clearInterval(ticker);
    clearInterval(mediaTimer);
    ticker = mediaTimer = null;
  }

  async function load() {
    return D.normalize(await chrome.storage.local.get(null));
  }

  async function save(state) {
    await chrome.storage.local.set({
      blockedUntil: state.blockedUntil,
      allowedUntil: state.allowedUntil,
    });
  }

  function showPrompt() {
    const yes = el('button', 'ok', 'Sim, terminei');
    const no = el('button', 'bad', 'Estou procrastinando');
    yes.addEventListener('click', async () => {
      await save(D.finished(await load(), site.id, Date.now()));
      mode = 'ignore';
      unmount();
    });
    no.addEventListener('click', async () => {
      const state = D.procrastinating(await load(), Date.now());
      await save(state);
      showBlocked(state.blockedUntil);
    });
    mount([
      ring(64, 12, false).svg,
      el('h1', null, 'Você terminou sua atividade?'),
      el('p', null, 'Seja sincero: abrir isso agora é descanso merecido ou fuga?'),
      yes,
      no,
    ]);
    mode = 'prompt';
  }

  function showBlocked(until) {
    blockedUntil = until;
    if (mode === 'blocked' && host) return; // já na tela; o relógio lê blockedUntil atualizado
    const counter = ring(200, 10, true);
    const minutes = themeState ? themeState.blockMinutes : 5;
    mount([
      el('h1', null, `Pausa de ${minutes} ${minutes === 1 ? 'minuto' : 'minutos'}`),
      counter.svg,
      el('p', null, 'Volte para a sua atividade. As redes esperam.'),
    ]);
    ringEl = counter; // depois do mount(), que zera o estado anterior
    countdownEl = counter.label;
    mode = 'blocked';
    const update = () => {
      const left = blockedUntil - Date.now();
      if (left <= 0) { check(); return; }
      countdownEl.textContent = D.formatRemaining(left);
      ringEl.setFraction(left / ((themeState ? themeState.blockMinutes : 5) * 60000));
    };
    update();
    ticker = setInterval(update, 250);
  }

  async function check() {
    const state = await load();
    applyTheme(state);
    const d = D.decide(state, site.id, Date.now());
    if (d.type === 'blocked') return showBlocked(d.until);
    if (d.type === 'prompt') { if (mode !== 'prompt') showPrompt(); return; }
    mode = 'ignore';
    unmount();
  }

  check();
  // Voltou pra esta aba (ou outra aba mudou o estado): reavalia.
  document.addEventListener('visibilitychange', () => { if (!document.hidden) check(); });
  chrome.storage.onChanged.addListener(() => check());
})();
