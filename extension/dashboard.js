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

/** Formato curto, como no protótipo: 3h32, 0h56. */
function short(ms) {
  const min = Math.floor(ms / 60000);
  return `${Math.floor(min / 60)}h${String(min % 60).padStart(2, '0')}`;
}

/** Uma frase que resume os números. */
function insight(report) {
  if (!report.total) return 'Ainda não há tempo medido neste período. Ele aparece conforme você usa as redes.';
  const top = report.ranking[0];
  let text = `${D.siteLabel(top.site)} é ${Math.round((100 * top.ms) / report.total)}% do seu tempo nas redes`;
  if (report.perDay.length > 1) {
    const worst = report.perDay.reduce((a, b) => (b.ms > a.ms ? b : a));
    text += `. O dia mais pesado foi ${worst.date.toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric' })} (${short(worst.ms)})`;
  }
  return text + '.';
}

function renderDelta(report) {
  const before = report.previousTotal;
  const diff = report.total - (before || 0);
  $('delta').textContent = before === null ? 'ainda sem período anterior para comparar'
    : Math.abs(diff) < 60000 ? 'igual ao período anterior'
    : `${diff < 0 ? '↓' : '↑'} ${short(Math.abs(diff))} a ${diff < 0 ? 'menos' : 'mais'} que antes`;
}

function render() {
  const state = D.normalize(raw);
  D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));
  const report = D.summarize(raw.stats, new Date(), length);
  $('tip').hidden = true;

  $('ranges').replaceChildren(...[1, 7, 30].map((n) => {
    const b = el('button', n === length ? 'on' : '', n === 1 ? 'Hoje' : PERIOD[n]);
    b.setAttribute('aria-pressed', String(n === length));
    b.addEventListener('click', () => { length = n; render(); });
    return b;
  }));

  $('total').textContent = short(report.total);
  renderDelta(report);
  $('finished').textContent = report.finished;
  $('procrastinated').textContent = report.procrastinating;
  $('insight').textContent = insight(report);

  $('daysCard').hidden = length === 1;
  $('duo').classList.toggle('single', length === 1);
  const max = Math.max(1, ...report.perDay.map((d) => d.ms));
  const week = report.perDay.length <= 7;
  $('plot').replaceChildren(...report.perDay.map((d, i) => {
    const col = el('div', i === report.perDay.length - 1 ? 'col today' : 'col');
    col.tabIndex = 0;
    const text = `${shortDate(d.date)} · ${D.formatDuration(d.ms)}`;
    col.setAttribute('aria-label', text);
    const bar = el('div', 'bar');
    // 85% deixa espaço para o valor escrito em cima.
    bar.style.height = Math.max(1, (85 * d.ms) / max) + '%';
    bar.style.animationDelay = i * (300 / length) + 'ms';
    if (week) col.appendChild(el('span', 'v', short(d.ms)));
    col.appendChild(bar);
    tooltip(col, text);
    return col;
  }));
  const day = (d, i) => (i === report.perDay.length - 1 ? 'hoje'
    : `${d.date.toLocaleDateString('pt-BR', { weekday: 'short' }).replace('.', '')} ${d.date.getDate()}`);
  $('axis').className = week ? 'axis' : 'axis ends';
  $('axis').replaceChildren(...(week
    ? report.perDay.map((d, i) => el('span', null, day(d, i)))
    : [el('span', null, shortDate(report.perDay[0].date)), el('span', null, 'hoje')]));

  $('ranking').replaceChildren(...(report.ranking.length ? report.ranking.map((r) => {
    const row = el('tr');
    const name = el('td', null, D.siteLabel(r.site));
    const share = el('span', 'share');
    share.style.width = `${report.total ? (100 * r.ms) / report.total : 0}%`;
    name.appendChild(share);
    row.append(name, el('td', null, short(r.ms)), el('td', null, r.finished), el('td', null, r.procrastinating));
    return row;
  }) : [(() => {
    const row = el('tr');
    const cell = el('td', null, 'Nada medido neste período ainda.');
    cell.colSpan = 4;
    row.appendChild(cell);
    return row;
  })()]));
}

async function load() {
  raw = await chrome.storage.local.get(null);
  render();
}

load();
// Atualiza ao voltar para a aba, sem repetir as animações a cada medição.
document.addEventListener('visibilitychange', () => { if (!document.hidden) load(); });
chrome.storage.onChanged.addListener((changes) => { if (changes.theme || changes.customSites) load(); });
