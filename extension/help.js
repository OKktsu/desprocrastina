const D = self.Desprocrastina;
const $ = (id) => document.getElementById(id);
const inputs = [...document.querySelectorAll('[data-key]')];
let state = D.defaults();
let config = D.DEFAULT_CONFIG;
let away = false; // a pessoa saiu da tela de foco sem encerrar
let message = D.nextMessage();
let messageAt = Date.now();
let wakeLock = null;

const running = () => D.pomodoroAt(state.pomodoroStartedAt, Date.now(), state.pomodoroRun);

function render() {
  const now = running();
  $('reopen').hidden = !now || !away;
  $('focus').hidden = !now || away;
  document.documentElement.style.overflow = $('focus').hidden ? '' : 'hidden';
  if ($('focus').hidden) { leaveFullscreen(); return; }

  const rest = now.phase.id !== 'focus';
  const left = now.endsAt - Date.now();
  if (Date.now() - messageAt > 15000) { message = D.nextMessage(message); messageAt = Date.now(); }
  $('focus').classList.toggle('rest', rest);
  $('phase').textContent = rest ? 'hora de descansar' : now.rounds === 1 ? 'foco' : `foco ${now.round} / ${now.rounds}`;
  const [min, sec] = D.formatRemaining(left).split(':');
  $('time').replaceChildren(...[min, sec].map((t) => Object.assign(document.createElement('span'), { textContent: t })));
  $('time').setAttribute('aria-label', `${min} minutos e ${sec} segundos`);
  $('fill').style.width = `${Math.min(100, (100 * left) / (now.minutes * 60000))}%`;
  $('task').textContent = rest ? now.phase.instruction : state.plan.step || state.plan.task || 'Faça uma coisa só.';
  const text = rest ? 'O próximo foco começa sozinho.' : message;
  if ($('instruction').textContent !== text) $('instruction').textContent = text;
  document.title = `${D.formatRemaining(left)} · ${now.phase.title}`;
}

function enterFullscreen() {
  if (document.fullscreenElement) return;
  // Só funciona a partir de um clique; se o navegador recusar, a tela preta continua cobrindo a página.
  document.documentElement.requestFullscreen().catch(() => {});
  if (navigator.wakeLock) navigator.wakeLock.request('screen').then((l) => { wakeLock = l; }).catch(() => {});
}

function leaveFullscreen() {
  document.title = 'desprocrastina · ajuda';
  if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
  if (wakeLock) wakeLock.release().catch(() => {});
  wakeLock = null;
}

async function load() {
  state = D.normalize(await chrome.storage.local.get(null));
  const { pomodoroConfig } = await chrome.storage.local.get('pomodoroConfig');
  config = D.pomodoroConfig(pomodoroConfig);
  D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));
  inputs.forEach((i) => { if (document.activeElement !== i) i.value = config[i.dataset.key]; });
  for (const [id, key] of [['task-input', 'task'], ['step-input', 'step'], ['when-input', 'when']]) {
    if (document.activeElement !== $(id)) $(id).value = state.plan[key];
  }
  $('start').textContent = `Pomodoro ${config.focus} / ${config.shortBreak}`;
  render();
}

async function start(run) {
  away = false;
  enterFullscreen(); // antes de qualquer await, enquanto o clique ainda vale
  await chrome.storage.local.set({ pomodoroRun: run, pomodoroStartedAt: Date.now() });
  await load();
}

inputs.forEach((input) => input.addEventListener('change', async () => {
  const value = Math.round(Number(input.value));
  const ok = value >= Number(input.min) && value <= Number(input.max);
  config = Object.assign({}, config, { [input.dataset.key]: ok ? value : D.DEFAULT_CONFIG[input.dataset.key] });
  input.value = config[input.dataset.key];
  await chrome.storage.local.set({ pomodoroConfig: config });
  $('start').textContent = `Pomodoro ${config.focus} / ${config.shortBreak}`;
}));
$('start').addEventListener('click', () => start(config));
$('plan').addEventListener('submit', async (event) => {
  event.preventDefault();
  const plan = { task: $('task-input').value.trim(), step: $('step-input').value.trim(), when: $('when-input').value.trim() };
  state.plan = plan;
  chrome.storage.local.set({ plan });
  start(D.QUICK_CONFIG);
});
$('full').addEventListener('click', enterFullscreen);
$('leave').addEventListener('click', () => { away = true; render(); });
$('reopen').addEventListener('click', () => { away = false; enterFullscreen(); render(); });
$('stop').addEventListener('click', async () => {
  await chrome.storage.local.set({ pomodoroStartedAt: 0 });
  await load();
});

load();
setInterval(render, 250);
chrome.storage.onChanged.addListener((changes) => {
  if (changes.pomodoroStartedAt || changes.theme) load();
});
