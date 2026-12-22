// Tempo por site e respostas, por dia, guardados só no navegador (chrome.storage.local, chave "stats").
(function (root) {
  const KEEP_DAYS = 90;
  const pad = (n) => String(n).padStart(2, '0');

  /** 'aaaa-mm-dd' no fuso local. */
  const dayKey = (date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  const daysAgo = (now, n) => new Date(now.getFullYear(), now.getMonth(), now.getDate() - n);

  function change(stats, now, fn) {
    const limit = dayKey(daysAgo(now, KEEP_DAYS));
    const next = {};
    for (const [day, value] of Object.entries(stats || {})) if (day >= limit) next[day] = value;
    const key = dayKey(now);
    const day = Object.assign({ usage: {}, finished: 0, procrastinating: 0 }, next[key]);
    next[key] = fn(day);
    return next;
  }

  const addUsage = (stats, now, site, ms) => change(stats, now, (d) =>
    Object.assign(d, { usage: Object.assign({}, d.usage, { [site]: (d.usage[site] || 0) + ms }) }));

  /** field: 'finished' | 'procrastinating'. `sites` guarda as mesmas respostas separadas por site. */
  const addAnswer = (stats, now, field, site) => change(stats, now, (d) => {
    const sites = Object.assign({}, d.sites);
    if (site) {
      sites[site] = Object.assign({ finished: 0, procrastinating: 0 }, sites[site]);
      sites[site][field] += 1;
    }
    return Object.assign(d, { [field]: d[field] + 1, sites });
  });

  function summarize(stats, now, length) {
    const report = { total: 0, previousTotal: null, perDay: [], ranking: [], finished: 0, procrastinating: 0 };
    const rows = {};
    const row = (site) => (rows[site] = rows[site] || { site, ms: 0, finished: 0, procrastinating: 0 });
    for (let i = length - 1; i >= 0; i--) {
      const date = daysAgo(now, i);
      const day = (stats || {})[dayKey(date)] || {};
      let sum = 0;
      for (const [site, ms] of Object.entries(day.usage || {})) {
        row(site).ms += ms;
        sum += ms;
      }
      for (const [site, n] of Object.entries(day.sites || {})) {
        row(site).finished += n.finished || 0;
        row(site).procrastinating += n.procrastinating || 0;
      }
      report.perDay.push({ date, ms: sum });
      report.total += sum;
      report.finished += day.finished || 0;
      report.procrastinating += day.procrastinating || 0;

      const before = (stats || {})[dayKey(daysAgo(now, i + length))];
      if (before) {
        report.previousTotal = (report.previousTotal || 0) + Object.values(before.usage || {}).reduce((a, b) => a + b, 0);
      }
    }
    report.ranking = Object.values(rows)
      .sort((a, b) => b.ms - a.ms || b.finished + b.procrastinating - a.finished - a.procrastinating);
    return report;
  }

  function formatDuration(ms) {
    const min = Math.floor(ms / 60000);
    if (ms <= 0) return '0 min';
    if (min < 1) return '<1 min';
    if (min < 60) return `${min} min`;
    return `${Math.floor(min / 60)} h ${pad(min % 60)} min`;
  }

  const api = { dayKey, addUsage, addAnswer, summarize, formatDuration };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
