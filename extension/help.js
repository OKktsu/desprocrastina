const D = self.Desprocrastina;
const $ = (id) => document.getElementById(id);
const LENGTH = 2 * Math.PI * 104;
let state = D.defaults();

function render() {
  const now = D.pomodoroAt(state.pomodoroStartedAt, Date.now());
  const left = now ? now.endsAt - Date.now() : D.PHASES.focus.minutes * 60000;
  const total = (now ? now.phase : D.PHASES.focus).minutes * 60000;
  $('phase').textContent = now
    ? `${now.phase.title} · ${now.round} de ${D.ROUNDS}`
    : '25 min de foco, 5 de pausa. No 4º, pausa de 15.';
  $('time').textContent = D.formatRemaining(left);
  $('arc').setAttribute('stroke-dasharray', `${LENGTH * Math.min(1, left / total)} ${LENGTH}`);
  const text = now ? now.phase.instruction : '';
  if ($('instruction').textContent !== text) $('instruction').textContent = text;
  $('toggle').textContent = now ? 'Parar' : 'Iniciar Pomodoro';
  $('toggle').className = now ? 'stop' : '';
}

async function load() {
  state = D.normalize(await chrome.storage.local.get(null));
  D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));
  render();
}

$('toggle').addEventListener('click', async () => {
  const running = D.pomodoroAt(state.pomodoroStartedAt, Date.now());
  await chrome.storage.local.set({ pomodoroStartedAt: running ? 0 : Date.now() });
  load();
});

load();
setInterval(render, 500);
chrome.storage.onChanged.addListener((changes) => { if (changes.pomodoroStartedAt || changes.theme) load(); });
