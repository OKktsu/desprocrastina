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
      overflow: hidden auto; padding: clamp(24px, 3.5vw, 72px); box-sizing: border-box;
      font-family: 'Inter Tight', system-ui, sans-serif; animation: fade .22s ease-out both; }
    .screen { width: 100%; min-height: 100%; display: flex; flex-direction: column; }
    .cols { flex: 1; display: grid; grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr); gap: clamp(32px, 7vw, 160px); align-items: center; }
    .side { display: flex; flex-direction: column; min-width: 0; }
    .side > * { flex-shrink: 0; animation: rise .38s ease-out both; }
    .side > :nth-child(2) { animation-delay: .07s; }
    .side > :nth-child(3) { animation-delay: .14s; }
    .side > :nth-child(4) { animation-delay: .21s; }
    h1 { margin: 0; font-size: clamp(48px, min(8vw, 15vh), 168px); font-weight: 800; line-height: .96; letter-spacing: -.035em; }
    p { margin: 0; font-size: clamp(18px, 1.5vw, 26px); line-height: 1.5; }
    .label { font-size: 15px; color: var(--muted); }
    .clock { font-size: min(36vh, 28vw, 440px); font-weight: 300; line-height: .9; letter-spacing: -.05em; font-variant-numeric: tabular-nums; }
    .clock span { display: block; }
    .track { height: 3px; flex-shrink: 0; background: var(--line); }
    .track i { display: block; height: 3px; background: var(--primary); transition: width .3s linear; }
    .step { font-size: clamp(26px, 3vw, 56px); font-weight: 600; line-height: 1.15; margin-bottom: 8px; }
    .today { margin-top: 24px; }
    .msg { color: var(--muted); margin-top: 24px; min-height: 3em; transition: opacity .35s ease; }
    button { min-height: 64px; margin-top: 12px; border-radius: var(--radius); font: 600 18px 'Inter Tight', system-ui, sans-serif; cursor: pointer; }
    @media (max-width: 860px) { .cols { grid-template-columns: minmax(0, 1fr); align-content: center; gap: 32px; } }
    .ok { margin-top: 32px; border: 0; background: var(--primary); color: var(--on-primary); }
    .bad { background: transparent; border: 1px solid var(--line); color: var(--text); }
    button:hover { filter: brightness(1.1); }
    .word { display: inline-block; white-space: pre; animation: word .45s ease-out both; }
    @keyframes word { from { opacity: 0; transform: translateY(6px); } }
    @keyframes fade { from { opacity: 0; } }
    @keyframes rise { from { opacity: 0; transform: translateY(18px); } }
    @media (prefers-reduced-motion: reduce) { *, .wrap, .side > * { animation: none !important; transition: none !important; } }
  `;

  // A fonte vai como bytes: assim a política de segurança do site não a bloqueia.
  for (const weight of [300, 400, 600, 800]) {
    fetch(chrome.runtime.getURL(`fonts/inter_tight_${weight}.ttf`))
      .then((r) => r.arrayBuffer())
      .then((data) => new FontFace('Inter Tight', data, { weight: String(weight) }).load())
      .then((font) => document.fonts.add(font))
      .catch(() => {}); // sem a fonte, usa a do sistema
  }

  /** Relógio gigante: minutos em cima, segundos embaixo. */
  function clock() {
    const box = el('div', 'clock');
    const set = (text) => {
      box.replaceChildren(...text.split(':').map((t) => el('span', null, t)));
      box.setAttribute('aria-label', text);
    };
    return { box, set };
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

  /** Duas colunas e, opcionalmente, algo de ponta a ponta embaixo. */
  function mount(left, right, bottom) {
    unmount();
    host = document.createElement('div');
    const shadow = host.attachShadow({ mode: 'closed' });
    const style = document.createElement('style');
    style.textContent = CSS;
    const wrap = el('div', 'wrap');
    const screen = el('div', 'screen');
    const cols = el('div', 'cols');
    for (const items of [left, right]) {
      const side = el('div', 'side');
      side.append(...items);
      cols.appendChild(side);
    }
    screen.appendChild(cols);
    if (bottom) screen.appendChild(bottom);
    wrap.appendChild(screen);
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
    mount(
      [el('h1', null, 'Você terminou sua atividade?')],
      [el('p', null, 'Seja sincero: abrir isso agora é descanso merecido ou fuga?'), messageCard(), yes, no],
    );
    mode = 'prompt';
  }

  function showBlocked(until, focus = false, total = 0, step = '') {
    blockedUntil = until;
    if (mode === 'blocked' && host && blockedFocus === focus) return;
    blockedFocus = focus; // já na tela; o relógio lê blockedUntil atualizado
    const counter = clock();
    const minutes = themeState ? themeState.blockMinutes : 5;
    const message = messageCard();
    const track = el('div', 'track');
    const fill = el('i');
    track.appendChild(fill);
    const today = el('p', 'label today');
    chrome.storage.local.get('stats').then(({ stats }) => {
      const { total } = D.summarize(stats, new Date(), 1);
      if (total >= 60000) today.textContent = `Hoje: ${D.formatDuration(total)} nas redes.`;
    });
    mount(
      [el('div', 'label', focus ? 'Foco do Pomodoro' : `Pausa de ${minutes} ${minutes === 1 ? 'minuto' : 'minutos'}`), counter.box],
      [...(step ? [el('p', 'label', 'Sua primeira ação'), el('p', 'step', step)] : []), message, today],
      track,
    );
    countdownEl = counter; // depois do mount(), que zera o estado anterior
    ringEl = fill;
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
      countdownEl.set(D.formatRemaining(left));
      ringEl.style.width = `${Math.min(100, (100 * left) / (focus ? total : minutes * 60000))}%`;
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
