const D = self.Desprocrastina;
const $ = (id) => document.getElementById(id);
let length = 7;
let raw = {};

function el(tag, cls, text) {
  const e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text != null) e.textContent = text;
  return e;
}

const shortDate = (d) => d.toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' });

function tooltip(target, text) {
  const tip = $('tip');
  const show = () => {
    tip.textContent = text;
    tip.hidden = false;
    const box = target.getBoundingClientRect();
    const left = box.left + box.width / 2 - tip.offsetWidth / 2;
    tip.style.left = Math.max(4, Math.min(left, document.documentElement.clientWidth - tip.offsetWidth - 4)) + 'px';
    tip.style.top = Math.max(4, box.top - 8) + 'px';
  };
  const hide = () => { tip.hidden = true; };
  target.addEventListener('mouseenter', show);
  target.addEventListener('focus', show);
  target.addEventListener('mouseleave', hide);
  target.addEventListener('blur', hide);
}

const PERIOD = { 1: 'hoje', 7: '7 dias', 30: '30 dias' };

/** "6h 58" em duas linhas gigantes; abaixo de uma hora, só os minutos. */
function bigTime(target, ms) {
  const min = Math.floor(ms / 60000);
  const h = Math.floor(min / 60);
  const lines = h ? [`${h}h`, String(min % 60).padStart(2, '0')] : [String(min)];
  target.replaceChildren(...lines.map((t) => el('span', null, t)));
  if (!h) target.firstChild.appendChild(el('small', null, 'min'));
  target.setAttribute('aria-label', D.formatDuration(ms));
}

function renderDelta(report) {
  const e = $('delta');
  const before = report.previousTotal;
  e.className = '';
  if (before === null) { e.textContent = 'Ainda sem período anterior para comparar.'; e.className = 'soft'; return; }
  const diff = report.total - before;
  if (Math.abs(diff) < 60000) { e.textContent = 'Igual ao período anterior.'; return; }
  e.textContent = `${D.formatDuration(Math.abs(diff))} a ${diff < 0 ? 'menos' : 'mais'} que antes`;
}

function render() {
  const state = D.normalize(raw);
  D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));
  const report = D.summarize(raw.stats, new Date(), length);
  $('tip').hidden = true;

  $('ranges').replaceChildren(...[1, 7, 30].map((n) => {
    const b = el('button', n === length ? 'on' : '', PERIOD[n]);
    b.addEventListener('click', () => { length = n; render(); });
    return b;
  }));

  $('period').textContent = length === 1 ? 'Nas redes hoje' : `Nas redes em ${length} dias`;
  bigTime($('total'), report.total);
  renderDelta(report);
  $('average').textContent = length === 1 ? '' : `${D.formatDuration(report.total / length)} por dia, em média`;

  $('daysCard').hidden = length === 1;
  const max = Math.max(1, ...report.perDay.map((d) => d.ms));
  $('plot').replaceChildren(...report.perDay.map((d, i) => {
    const col = el('div', i === report.perDay.length - 1 ? 'col today' : 'col');
    col.tabIndex = 0;
    const text = `${shortDate(d.date)} · ${D.formatDuration(d.ms)}`;
    col.setAttribute('aria-label', text);
    const bar = el('div', 'bar');
    bar.style.height = Math.max(1, (100 * d.ms) / max) + '%';
    bar.style.animationDelay = i * (300 / length) + 'ms';
    col.appendChild(bar);
    tooltip(col, text);
    return col;
  }));
  $('first').textContent = shortDate(report.perDay[0].date);

  $('ranking').replaceChildren(...(report.ranking.length ? report.ranking.map((r, i) => {
    const row = el('div', 'row');
    row.style.animationDelay = 60 * Math.min(i, 8) + 'ms';
    const name = el('div');
    const share = report.total ? Math.round((100 * r.ms) / report.total) : 0;
    name.append(el('strong', i === 0 && r.ms ? 'accent' : null, D.siteLabel(r.site)),
      el('small', null, `${share}% · terminei ${r.finished} · procrastinei ${r.procrastinating}`));
    row.append(name, el('span', 'time', D.formatDuration(r.ms)));
    return row;
  }) : [el('div', 'row soft', 'Nada medido neste período ainda.')]));

  $('choices').replaceChildren(...[[report.finished, 'terminei', ''], [report.procrastinating, 'procrastinei', 'bad']].map(([n, label, cls]) => {
    const d = el('div', cls);
    d.append(el('b', null, n), el('span', null, label));
    return d;
  }));

  const line = (tag, a, b) => {
    const tr = el('tr');
    tr.append(el(tag, null, a), el(tag, null, b));
    return tr;
  };
  $('table').replaceChildren(
    line('th', 'Dia', 'Tempo'),
    ...report.perDay.map((d) => line('td', shortDate(d.date), D.formatDuration(d.ms))).reverse(),
  );
}

async function load() {
  raw = await chrome.storage.local.get(null);
  render();
}

load();
// Atualiza ao voltar para a aba, sem repetir as animações a cada medição.
document.addEventListener('visibilitychange', () => { if (!document.hidden) load(); });
chrome.storage.onChanged.addListener((changes) => { if (changes.theme) load(); });
