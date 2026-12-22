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
  const left = state.blockedUntil - Date.now();
  if (left > 0) {
    statusEl.className = 'blocked';
    statusEl.textContent = 'Bloqueado por mais ' + D.formatRemaining(left);
  } else {
    statusEl.className = '';
    statusEl.textContent = 'Ativo. Vou perguntar quando você abrir uma rede.';
  }
}

function render() {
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

load();
setInterval(renderStatus, 1000);
