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
const labelOf = (id) => (D.SITES.find((s) => s.id === id) || { label: id }).label;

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

  $('tiles').replaceChildren(...[
    [D.formatDuration(report.total), 'nas redes'],
    [report.procrastinating, 'vezes "estou procrastinando"'],
    [report.finished, 'vezes "terminei"'],
  ].map(([value, name]) => {
    const card = el('div', 'card');
    card.append(el('div', 'value', value), el('div', 'soft', name));
    return card;
  }));

  $('daysCard').hidden = length === 1;
  const max = Math.max(1, ...report.perDay.map((d) => d.ms));
  $('plot').replaceChildren(...report.perDay.map((d) => {
    const col = el('div', 'col');
    col.tabIndex = 0;
    const text = `${shortDate(d.date)} · ${D.formatDuration(d.ms)}`;
    col.setAttribute('aria-label', text);
    const bar = el('div', 'bar');
    bar.style.height = (100 * d.ms) / max + '%';
    col.appendChild(bar);
    tooltip(col, text);
    return col;
  }));
  $('first').textContent = shortDate(report.perDay[0].date);

  const top = report.ranking[0];
  $('ranking').replaceChildren(...(top ? report.ranking.map((r) => {
    const row = el('div', 'row');
    const head = el('div');
    head.append(el('span', null, labelOf(r.site)), el('span', 'soft', D.formatDuration(r.ms)));
    const track = el('div', 'track');
    const bar = el('div', 'bar');
    bar.style.width = Math.max(1, (100 * r.ms) / top.ms) + '%';
    track.appendChild(bar);
    row.append(head, track);
    return row;
  }) : [el('div', 'soft', 'Nada medido neste período ainda.')]));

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
