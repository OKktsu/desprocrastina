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

  const CSS = `
    :host { all: initial; }
    .wrap { position: fixed; inset: 0; z-index: 2147483647; background: rgba(17,17,17,.97);
      display: flex; flex-direction: column; align-items: center; justify-content: center;
      padding: 32px; box-sizing: border-box; text-align: center;
      font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; color: #fff; }
    h1 { margin: 0 0 8px; font-size: 30px; }
    p { margin: 0 0 24px; font-size: 16px; color: #bbb; max-width: 420px; }
    .big { font-size: 56px; font-variant-numeric: tabular-nums; margin: 0 0 12px; font-weight: 700; }
    button { width: min(360px, 100%); margin-top: 12px; padding: 16px; border: 0; border-radius: 10px;
      font-size: 17px; color: #fff; cursor: pointer; }
    .ok { background: #2e7d32; } .bad { background: #c62828; }
    button:hover { filter: brightness(1.15); }
  `;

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
    const big = el('div', 'big', '');
    mount([
      el('h1', null, 'Bloqueado'),
      big,
      el('p', null, 'Volte pra sua atividade. Isso aqui espera 💪'),
    ]);
    countdownEl = big; // depois do mount(), que zera o estado anterior
    mode = 'blocked';
    const update = () => {
      const left = blockedUntil - Date.now();
      if (left <= 0) { check(); return; }
      countdownEl.textContent = D.formatRemaining(left);
    };
    update();
    ticker = setInterval(update, 250);
  }

  async function check() {
    const d = D.decide(await load(), site.id, Date.now());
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
