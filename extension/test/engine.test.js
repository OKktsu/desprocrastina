const test = require('node:test');
const assert = require('node:assert/strict');
const D = require('../sites.js');
const T = require('../themes.js');
Object.assign(globalThis, { Desprocrastina: Object.assign({}, D, T) }); // engine.js lê SITES e temas daqui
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
