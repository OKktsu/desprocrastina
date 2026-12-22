// Roda nas redes sociais: pergunta, bloqueia e mostra a contagem regressiva.
// A interface usa só APIs do DOM (nada de innerHTML) e Shadow DOM para o CSS do site não interferir.
(async function () {
  // Pode ser injetado de novo numa aba já aberta quando um site é adicionado.
  if (self.desprocrastinaRunning) return;
  self.desprocrastinaRunning = true;
  const D = self.Desprocrastina;
  const { customSites } = await chrome.storage.local.get('customSites');
  const site = D.siteForHost(location.hostname, customSites);
  if (!site) { self.desprocrastinaRunning = false; return; }

  let mode = 'ignore'; // 'ignore' | 'prompt' | 'blocked'
  let host = null;
  let countdownEl = null;
  let blockedUntil = 0;
  let blockedFocus = false;
  let phaseTimer = null;
  let ticker = null;
  let mediaTimer = null;
  let ringEl = null;
  let messageTimer = null;
  let themeState = null;

  const CSS = `
    :host { all: initial; }
    .wrap { position: fixed; inset: 0; z-index: 2147483647; background: var(--bg); color: var(--text);
      display: flex; flex-direction: column; align-items: center; justify-content: center;
      padding: 32px; box-sizing: border-box; text-align: center;
      font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
    .step { color: var(--text); font-weight: 600; margin-bottom: 12px; }
    h1 { margin: 0 0 8px; font-size: 30px; font-family: var(--title-font); }
    p { margin: 0 0 24px; font-size: 16px; color: var(--muted); max-width: 420px; }
    svg { margin-bottom: 16px; }
    .big { font-size: 48px; font-weight: 700; font-variant-numeric: tabular-nums; fill: var(--text); }
    button { width: min(400px, 100%); margin-top: 12px; padding: 16px; border-radius: var(--radius);
      font: 600 17px system-ui, sans-serif; cursor: pointer; border: 2px solid; }
    .word { display: inline-block; white-space: pre; animation: word .45s ease-out both; }
    @keyframes word { from { opacity: 0; transform: translateY(6px); } }
    @media (prefers-reduced-motion: reduce) { .word { animation: none; } }
    .ok { background: var(--primary); border-color: var(--primary); color: var(--on-primary); }
    .bad { background: transparent; border-color: var(--alert); color: var(--alert); }
    button:hover { filter: brightness(1.08); }
    button { transition: transform .15s ease, filter .15s ease; }
    button:hover { transform: translateY(-2px); }
    button:active { transform: scale(.98); }
    .msg { margin: 0 0 16px; padding: 14px 18px; width: min(400px, 100%); box-sizing: border-box;
      background: var(--surface); color: var(--text); border-radius: min(var(--radius), 20px);
      transition: opacity .35s ease; }
    .wrap { overflow: hidden auto; justify-content: safe center; animation: fade .22s ease-out both; }
    .wrap > * { flex-shrink: 0; animation: rise .38s ease-out both; }
    .wrap > :nth-child(2) { animation-delay: .07s; }
    .wrap > :nth-child(3) { animation-delay: .14s; }
    .wrap > :nth-child(4) { animation-delay: .21s; }
    .wrap > :nth-child(5) { animation-delay: .28s; }
    .wrap > :nth-child(6) { animation-delay: .35s; }
    .arc { transition: stroke-dasharray .9s cubic-bezier(.2,.7,.2,1); }
    @keyframes fade { from { opacity: 0; } }
    @keyframes rise { from { opacity: 0; transform: translateY(18px); } }
    @media (prefers-reduced-motion: reduce) {
      *, .wrap, .wrap > * { animation: none !important; transition: none !important; }
    }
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
    arc.setAttribute('class', 'arc');
    const length = Math.PI * (size - width);
    arc.setAttribute('transform', `rotate(-90 ${size / 2} ${size / 2})`);
    // Começa vazio e se desenha no primeiro quadro; depois acompanha a contagem.
    let target = 0.82;
    let drawn = false;
    const apply = (f) => arc.setAttribute('stroke-dasharray', `${length * Math.max(0, Math.min(1, f))} ${length}`);
    const setFraction = (f) => { target = f; if (drawn) apply(f); };
    apply(0);
    requestAnimationFrame(() => requestAnimationFrame(() => { drawn = true; apply(target); }));
    const label = document.createElementNS(NS, 'text');
    label.setAttribute('x', '50%');
    label.setAttribute('y', '50%');
    label.setAttribute('text-anchor', 'middle');
    label.setAttribute('dominant-baseline', 'central');
    label.setAttribute('class', 'big');
    svg.appendChild(label);
    return { svg, label, setFraction };
  }

  /** Cartão com uma frase de apoio, que aparece palavra por palavra. */
  function messageCard() {
    const card = el('p', 'msg');
    setWords(card, D.nextMessage());
    return card;
  }

  function setWords(target, text) {
    target.dataset.text = text;
    target.replaceChildren(...text.split(' ').flatMap((word, i) => {
      const span = el('span', 'word', word);
      span.style.animationDelay = `${250 + i * 70}ms`;
      return [span, ' '];
    }));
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
    clearInterval(messageTimer);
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

  // ---- Medição de uso ----
  const TICK_MS = 5000;
  const IDLE_MS = 2 * 60000;
  let monitored = false;
  let lastInput = Date.now();
  let lastTick = Date.now();
  let writing = Promise.resolve();

  /** Grava em fila, para uma escrita não atropelar a outra. */
  function record(change) {
    writing = writing
      .then(async () => {
        const { stats } = await chrome.storage.local.get('stats');
        await chrome.storage.local.set({ stats: change(stats, new Date()) });
      })
      .catch(() => {}); // extensão recarregada com a aba aberta
    return writing;
  }

  for (const type of ['pointermove', 'pointerdown', 'keydown', 'wheel', 'scroll', 'touchstart']) {
    addEventListener(type, () => { lastInput = Date.now(); }, { capture: true, passive: true });
  }

  setInterval(() => {
    const now = Date.now();
    const elapsed = Math.min(now - lastTick, TICK_MS * 2);
    lastTick = now;
    if (!monitored || mode !== 'ignore' || document.hidden || !document.hasFocus()) return;
    const watching = [...document.querySelectorAll('video')].some((v) => !v.paused);
    if (watching || now - lastInput < IDLE_MS) record((stats, date) => D.addUsage(stats, date, site.id, elapsed));
  }, TICK_MS);

  function showPrompt() {
    const yes = el('button', 'ok', 'Sim, terminei');
    const no = el('button', 'bad', 'Estou procrastinando');
    yes.addEventListener('click', async () => {
      await save(D.finished(await load(), site.id, Date.now()));
      record((stats, date) => D.addAnswer(stats, date, 'finished', site.id));
      lastTick = Date.now();
      mode = 'ignore';
      unmount();
    });
    no.addEventListener('click', async () => {
      const state = D.procrastinating(await load(), Date.now());
      await save(state);
      record((stats, date) => D.addAnswer(stats, date, 'procrastinating', site.id));
      showBlocked(state.blockedUntil);
    });
    mount([
      ring(64, 12, false).svg,
      el('h1', null, 'Você terminou sua atividade?'),
      el('p', null, 'Seja sincero: abrir isso agora é descanso merecido ou fuga?'),
      messageCard(),
      yes,
      no,
    ]);
    mode = 'prompt';
  }

  function showBlocked(until, focus = false, total = 0, step = '') {
    blockedUntil = until;
    if (mode === 'blocked' && host && blockedFocus === focus) return;
    blockedFocus = focus; // já na tela; o relógio lê blockedUntil atualizado
    const counter = ring(200, 10, true);
    const minutes = themeState ? themeState.blockMinutes : 5;
    const message = messageCard();
    mount([
      el('h1', null, focus ? 'Foco do Pomodoro' : `Pausa de ${minutes} ${minutes === 1 ? 'minuto' : 'minutos'}`),
      counter.svg,
      ...(step ? [el('p', 'step', 'Seu primeiro passo: ' + step)] : []),
      message,
    ]);
    ringEl = counter; // depois do mount(), que zera o estado anterior
    countdownEl = counter.label;
    mode = 'blocked';
    messageTimer = setInterval(() => {
      message.style.opacity = '0';
      setTimeout(() => {
        setWords(message, D.nextMessage(message.dataset.text));
        message.style.opacity = '1';
      }, 350);
    }, 9000);
    const update = () => {
      const left = blockedUntil - Date.now();
      if (left <= 0) { check(); return; }
      countdownEl.textContent = D.formatRemaining(left);
      ringEl.setFraction(left / (focus ? total : minutes * 60000));
    };
    update();
    ticker = setInterval(update, 250);
  }

  async function check() {
    const state = await load();
    applyTheme(state);
    monitored = !!state.enabled[site.id];
    const d = D.decide(state, site.id, Date.now());
    // A próxima fase do Pomodoro muda o que vale nesta aba.
    clearTimeout(phaseTimer);
    const pomodoro = D.pomodoroAt(state.pomodoroStartedAt, Date.now(), state.pomodoroRun);
    if (pomodoro) phaseTimer = setTimeout(check, pomodoro.endsAt - Date.now() + 500);
    if (d.type === 'blocked') return showBlocked(d.until, d.focus, d.total, state.plan.step);
    if (d.type === 'prompt') { if (mode !== 'prompt') showPrompt(); return; }
    mode = 'ignore';
    unmount();
  }

  check();
  // Voltou pra esta aba (ou outra aba mudou o estado): reavalia.
  document.addEventListener('visibilitychange', () => { if (!document.hidden) check(); });
  // As medições mudam a cada poucos segundos e não interessam ao pop-up.
  chrome.storage.onChanged.addListener((changes) => {
    if (Object.keys(changes).some((k) => k !== 'stats')) check();
  });
})();
