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

const PERIOD = { 1: 'hoje', 7: 'nos últimos 7 dias', 30: 'nos últimos 30 dias' };
const times = (n) => (n === 1 ? '1 vez' : `${n} vezes`);

/** O número principal sobe de zero até o valor. */
function countUp(target, ms) {
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) { target.textContent = D.formatDuration(ms); return; }
  const start = performance.now();
  const step = (now) => {
    const t = Math.min(1, (now - start) / 700);
    target.textContent = D.formatDuration(ms * (1 - (1 - t) ** 3));
    if (t < 1) requestAnimationFrame(step);
  };
  requestAnimationFrame(step);
  target.textContent = D.formatDuration(ms); // vale mesmo se a aba não estiver sendo desenhada
}

function renderDelta(report) {
  const e = $('delta');
  e.className = 'delta';
  const before = report.previousTotal;
  if (before === null) { e.textContent = 'Ainda sem período anterior para comparar.'; e.className = 'delta soft'; return; }
  const diff = report.total - before;
  const than = length === 1 ? 'que ontem' : `que nos ${length} dias antes`;
  if (Math.abs(diff) < 60000) { e.textContent = length === 1 ? 'Igual a ontem.' : 'Igual ao período anterior.'; return; }
  e.textContent = `${diff < 0 ? '▼' : '▲'} ${D.formatDuration(Math.abs(diff))} a ${diff < 0 ? 'menos' : 'mais'} ${than}`;
  e.classList.add(diff < 0 ? 'good' : 'bad');
}

function renderChoices(report) {
  const total = report.finished + report.procrastinating;
  const side = (n, label, color) => {
    const d = el('div');
    const dot = el('i', 'dot');
    dot.style.background = `var(${color})`;
    const cap = el('div', 'soft');
    cap.append(dot, label);
    d.append(el('div', 'big', n), cap);
    return d;
  };
  const pair = el('div', 'pair');
  pair.append(side(report.finished, '"Sim, terminei"', '--primary'), side(report.procrastinating, '"Estou procrastinando"', '--alert'));
  const split = el('div', 'split');
  if (total) {
    for (const [n, color] of [[report.finished, '--primary'], [report.procrastinating, '--alert']]) {
      if (!n) continue;
      const part = el('i');
      part.style.flexGrow = n;
      part.style.background = `var(${color})`;
      split.appendChild(part);
    }
  }
  const note = total
    ? `Você respondeu ao pop-up ${times(total)}. Em ${times(report.procrastinating)} reconheceu que estava procrastinando e parou.`
    : 'Suas respostas ao pop-up aparecem aqui.';
  $('choices').replaceChildren(el('h2', null, 'Suas escolhas'), pair, split, el('div', 'soft', note));
  $('choices').querySelector('h2').style.margin = '0 0 12px';
}

function render() {
  const state = D.normalize(raw);
  D.themeVars(D.themeById(state.theme)).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));
  const report = D.summarize(raw.stats, new Date(), length);
  $('tip').hidden = true;

  $('ranges').replaceChildren(...[[1, 'Hoje'], [7, '7 dias'], [30, '30 dias']].map(([n, name]) => {
    const b = el('button', n === length ? 'on' : '', name);
    b.addEventListener('click', () => { length = n; render(); });
    return b;
  }));

  $('period').textContent = 'Tempo nas redes ' + PERIOD[length];
  countUp($('total'), report.total);
  renderDelta(report);
  $('average').textContent = length === 1 ? '' : `Média de ${D.formatDuration(report.total / length)} por dia`;

  $('daysCard').hidden = length === 1;
  const max = Math.max(1, ...report.perDay.map((d) => d.ms));
  $('plot').replaceChildren(...report.perDay.map((d, i) => {
    const col = el('div', i === report.perDay.length - 1 ? 'col today' : 'col');
    col.tabIndex = 0;
    const text = `${shortDate(d.date)} · ${D.formatDuration(d.ms)}`;
    col.setAttribute('aria-label', text);
    const bar = el('div', 'bar');
    bar.style.height = (100 * d.ms) / max + '%';
    bar.style.animationDelay = i * (300 / length) + 'ms';
    col.appendChild(bar);
    tooltip(col, text);
    return col;
  }));
  $('first').textContent = shortDate(report.perDay[0].date);
  renderChoices(report);

  const top = report.ranking[0] && report.ranking[0].ms > 0 ? report.ranking[0] : null;
  const share = (ms) => (report.total ? Math.round((100 * ms) / report.total) : 0);
  $('top').hidden = !top;
  if (top) {
    $('top').replaceChildren(el('div', null, 'O que você mais usou'), el('div', 'name', D.siteLabel(top.site)),
      el('div', null, `${D.formatDuration(top.ms)} · ${share(top.ms)}% do seu tempo nas redes`));
  }

  $('ranking').replaceChildren(...(report.ranking.length ? report.ranking.map((r, i) => {
    const card = el('div', 'card app');
    card.style.animationDelay = 80 * Math.min(i, 8) + 'ms';
    const name = D.siteLabel(r.site);
    const body = el('div');
    const head = el('div', 'line');
    head.append(el('strong', null, name), el('span', 'soft', `${D.formatDuration(r.ms)} · ${share(r.ms)}%`));
    const track = el('div', 'track');
    const bar = el('div', 'bar');
    bar.style.width = top && r.ms ? Math.max(2, (100 * r.ms) / top.ms) + '%' : '0';
    track.appendChild(bar);
    const tags = el('div', 'tags soft');
    tags.append(el('span', null, `terminei ${times(r.finished)}`), el('span', null, `procrastinando ${times(r.procrastinating)}`));
    body.append(head, track, tags);
    card.append(el('div', 'avatar', name[0].toUpperCase()), body);
    return card;
  }) : [el('div', 'card soft', 'Nada medido neste período ainda.')]));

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
