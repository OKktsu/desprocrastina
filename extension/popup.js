(() => {
const D = self.Desprocrastina;
const statusEl = document.getElementById('status');
const minutesEl = document.getElementById('minutes');
const sitesEl = document.getElementById('sites');
const themesEl = document.getElementById('themes');
let state = D.defaults();

async function load() {
  state = D.normalize(await chrome.storage.local.get(null));
  render();
}

function renderStatus() {
  const base = statusEl.classList.contains('pill') ? 'pill ' : '';
  const pomodoro = D.pomodoroAt(state.pomodoroStartedAt, Date.now(), state.pomodoroRun);
  if (pomodoro) {
    statusEl.className = base + (pomodoro.phase.id === 'focus' ? 'blocked' : '');
    statusEl.textContent = `${pomodoro.phase.title} do Pomodoro: ${D.formatRemaining(pomodoro.endsAt - Date.now())}`;
    return;
  }
  const left = state.blockedUntil - Date.now();
  if (left > 0) {
    statusEl.className = base + 'blocked';
    statusEl.textContent = 'Bloqueado por mais ' + D.formatRemaining(left);
  } else {
    statusEl.className = base.trim();
    statusEl.textContent = base ? 'Ativo' : 'Ativo.';
  }
}

function render() {
  if (!minutesEl) { renderStatus(); return; }
  renderCustom();
  D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));
  renderStatus();
  themesEl.replaceChildren(...D.THEMES.map((t) => {
    const b = document.createElement('button');
    const dot = document.createElement('span');
    dot.className = 'dot';
    dot.style.background = t.primary;
    b.append(dot, t.label);
    if (state.theme === t.id) b.className = 'on';
    b.addEventListener('click', async () => {
      await chrome.storage.local.set({ theme: t.id });
      load();
    });
    return b;
  }));
  minutesEl.replaceChildren(...[1, 5, 10, 15, 30].map((m) => {
    const b = document.createElement('button');
    b.textContent = m + ' min';
    if (state.blockMinutes === m) b.className = 'on';
    b.addEventListener('click', async () => {
      await chrome.storage.local.set({ blockMinutes: m });
      load();
    });
    return b;
  }));
  sitesEl.replaceChildren(...D.SITES.map((s) => {
    const label = document.createElement('label');
    const name = document.createElement('span');
    name.textContent = s.label;
    const box = document.createElement('input');
    box.type = 'checkbox';
    box.checked = !!state.enabled[s.id];
    box.addEventListener('change', async () => {
      const enabled = Object.assign({}, state.enabled, { [s.id]: box.checked });
      await chrome.storage.local.set({ enabled });
      load();
    });
    label.append(name, box);
    return label;
  }));
}

// ---- Meus sites ----
const customEl = document.getElementById('custom');
const hostInput = document.getElementById('host');
const errorEl = document.getElementById('addError');

/** O Chrome pergunta à pessoa; a janela pode até fechar, e o background.js cuida do resto. */
const askAccess = (host) => chrome.permissions.request({ origins: [D.matchPattern(host)] });

async function renderCustom() {
  const rows = await Promise.all(state.customSites.map(async (host) => {
    const granted = await chrome.permissions.contains({ origins: [D.matchPattern(host)] });
    const id = 'c:' + host;
    const row = document.createElement('div');
    row.className = 'site';
    const name = document.createElement('span');
    name.textContent = host;
    row.appendChild(name);

    if (granted) {
      const box = document.createElement('input');
      box.type = 'checkbox';
      box.checked = !!state.enabled[id];
      box.setAttribute('aria-label', 'Monitorar ' + host);
      box.addEventListener('change', async () => {
        await chrome.storage.local.set({ enabled: Object.assign({}, state.enabled, { [id]: box.checked }) });
        load();
      });
      row.appendChild(box);
    } else {
      const allow = document.createElement('button');
      allow.className = 'allow';
      allow.textContent = 'Autorizar';
      allow.addEventListener('click', async () => { await askAccess(host); load(); });
      row.appendChild(allow);
    }

    const remove = document.createElement('button');
    remove.textContent = '✕';
    remove.title = 'Remover ' + host;
    remove.setAttribute('aria-label', 'Remover ' + host);
    remove.addEventListener('click', async () => {
      const enabled = Object.assign({}, state.enabled);
      delete enabled[id];
      await chrome.storage.local.set({ customSites: state.customSites.filter((h) => h !== host), enabled });
      load();
    });
    row.appendChild(remove);
    return row;
  }));
  customEl.replaceChildren(...rows);
}

document.getElementById('add')?.addEventListener('submit', async (event) => {
  event.preventDefault();
  errorEl.textContent = '';
  const host = D.parseHost(hostInput.value);
  if (!host) { errorEl.textContent = 'Digite um endereço como exemplo.com.'; return; }
  if (D.siteForHost(host, state.customSites)) { errorEl.textContent = 'Esse site já está na lista.'; return; }
  hostInput.value = '';
  // Salva antes de pedir: se a janela fechar no meio, o site não se perde.
  // O pedido precisa sair direto do clique, por isso não há await antes dele.
  const saved = chrome.storage.local.set({ customSites: [...state.customSites, host] });
  const asked = askAccess(host);
  await saved;
  await asked;
  load();
});

load();
setInterval(renderStatus, 1000);
chrome.storage.onChanged.addListener((changes) => {
  if (changes.blockedUntil || changes.pomodoroStartedAt || changes.theme) load();
});
})();
