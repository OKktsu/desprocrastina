const test = require('node:test');
const assert = require('node:assert/strict');
const D = require('../sites.js');
const T = require('../themes.js');
Object.assign(globalThis, { Desprocrastina: Object.assign({}, D, T) }); // engine.js lê SITES e temas daqui
const P = require('../pomodoro.js');
Object.assign(globalThis.Desprocrastina, P);
const E = require('../engine.js');

const MIN = 60000;
const NOW = 1_000_000;
const fresh = () => E.normalize({});

test('site desconhecido não é reconhecido; subdomínios sim', () => {
  assert.equal(D.siteForHost('www.google.com'), null);
  assert.equal(D.siteForHost('www.tiktok.com').id, 'tiktok');
  assert.equal(D.siteForHost('x.com').id, 'x');
  assert.equal(D.siteForHost('notx.com'), null);
});

test('rede monitorada pergunta; desligada é ignorada', () => {
  assert.equal(E.decide(fresh(), 'instagram', NOW).type, 'prompt');
  assert.equal(E.decide(fresh(), 'youtube', NOW).type, 'ignore'); // desligado por padrão
});

test('terminei libera só durante a carência e só aquele site', () => {
  const s = E.finished(fresh(), 'instagram', NOW);
  assert.equal(E.decide(s, 'instagram', NOW + 9 * MIN).type, 'ignore');
  assert.equal(E.decide(s, 'instagram', NOW + 11 * MIN).type, 'prompt');
  assert.equal(E.decide(s, 'tiktok', NOW).type, 'prompt');
});

test('procrastinando bloqueia todas as redes por 5 min e depois volta a perguntar', () => {
  const s = E.procrastinating(E.finished(fresh(), 'tiktok', NOW), NOW);
  const d = E.decide(s, 'instagram', NOW + MIN);
  assert.equal(d.type, 'blocked');
  assert.equal(d.remainingMs, 4 * MIN);
  assert.equal(E.decide(s, 'tiktok', NOW + 5 * MIN).type, 'prompt');
});

test('normalize ignora lixo e formata contagem', () => {
  assert.equal(E.normalize({ blockMinutes: 'abc' }).blockMinutes, 5);
  assert.equal(E.formatRemaining(4 * MIN + 1), '4:01');
  assert.equal(E.formatRemaining(0), '0:00');
});

test('tema desconhecido cai no escuro; os quatro temas definem as mesmas variáveis', () => {
  assert.equal(E.normalize({ theme: 'areia' }).theme, 'areia');
  assert.equal(E.normalize({ theme: 'rosa' }).theme, 'escuro');
  assert.equal(T.THEMES.length, 4);
  const keys = T.THEMES.map((t) => T.themeVars(t).map(([k, v]) => (assert.ok(v), k)).join());
  assert.equal(new Set(keys).size, 1);
});

test('a frase de apoio nunca repete a anterior', () => {
  const M = require('../messages.js');
  let last = M.nextMessage();
  for (let i = 0; i < 200; i++) {
    const next = M.nextMessage(last);
    assert.notEqual(next, last);
    last = next;
  }
});

test('estatísticas: soma por dia e site, ranking e descarte do que é antigo', () => {
  const S = require('../stats.js');
  const today = new Date(2026, 0, 10, 12);
  let stats = S.addUsage({ '2025-01-01': { usage: { x: 1 } } }, new Date(2026, 0, 9, 23), 'tiktok', 5 * MIN);
  stats = S.addUsage(stats, today, 'tiktok', MIN);
  stats = S.addUsage(stats, today, 'instagram', 10 * MIN);
  stats = S.addAnswer(stats, today, 'procrastinating', 'tiktok');
  assert.equal(stats['2025-01-01'], undefined);

  const week = S.summarize(stats, today, 7);
  assert.equal(week.total, 16 * MIN);
  assert.equal(week.perDay.length, 7);
  assert.deepEqual(week.ranking.map((r) => r.site), ['instagram', 'tiktok']);
  assert.equal(week.procrastinating, 1);
  assert.equal(week.ranking[1].procrastinating, 1);
  assert.equal(week.previousTotal, null);
  assert.equal(S.summarize(stats, today, 1).previousTotal, 5 * MIN);
  assert.equal(S.summarize(stats, today, 1).total, 11 * MIN);
  assert.equal(S.formatDuration(125 * MIN), '2 h 05 min');
});

test('meus sites: entende o endereço digitado, casa subdomínios e começa ligado', () => {
  assert.equal(D.parseHost('https://www.Exemplo.com/pagina?x=1'), 'exemplo.com');
  assert.equal(D.parseHost('  ge.globo.com '), 'ge.globo.com');
  for (const bad of ['', 'exemplo', 'a b.com', 'chrome://extensions', 'ftp://a.com']) assert.equal(D.parseHost(bad), null, bad);
  assert.equal(D.siteForHost('m.exemplo.com', ['exemplo.com']).id, 'c:exemplo.com');
  assert.equal(D.siteForHost('outroexemplo.com', ['exemplo.com']), null);
  const s = E.normalize({ customSites: ['exemplo.com'] });
  assert.equal(E.decide(s, 'c:exemplo.com', NOW).type, 'prompt');
  assert.equal(E.decide(E.normalize({}), 'c:exemplo.com', NOW).type, 'ignore'); // removido
  assert.equal(D.siteLabel('c:exemplo.com'), 'exemplo.com');
});

test('pomodoro: foco bloqueia, pausa libera, ciclo termina sozinho', () => {
  const s = E.normalize({ pomodoroStartedAt: NOW });
  const focus = E.decide(s, 'tiktok', NOW + MIN);
  assert.equal(focus.type, 'blocked');
  assert.equal(focus.focus, true);
  assert.equal(focus.remainingMs, 24 * MIN);
  assert.equal(E.decide(s, 'tiktok', NOW + 26 * MIN).type, 'ignore');
  assert.equal(E.decide(s, 'tiktok', NOW + 131 * MIN).type, 'prompt');
  assert.equal(E.decide(s, 'youtube', NOW + MIN).type, 'ignore'); // não monitorado
  assert.equal(P.pomodoroAt(NOW, NOW + 115 * MIN).phase.id, 'longBreak');
});

test('pomodoro com tempos escolhidos e só 5 minutos', () => {
  assert.equal(P.pomodoroAt(NOW, NOW + 4 * MIN, P.QUICK_CONFIG).phase.id, 'focus');
  assert.equal(P.pomodoroAt(NOW, NOW + 5 * MIN, P.QUICK_CONFIG), null);
  const s = E.normalize({ pomodoroStartedAt: NOW, pomodoroRun: { focus: 50, shortBreak: 10, longBreak: 20, rounds: 2 } });
  assert.equal(E.decide(s, 'tiktok', NOW + MIN).total, 50 * MIN);
  assert.equal(E.decide(s, 'tiktok', NOW + 55 * MIN).type, 'ignore');
});
