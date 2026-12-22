// Só cuida dos sites que a pessoa adicionou: registra o content script nos que ela autorizou.
// (Os conhecidos já estão no manifest.)
importScripts('sites.js');
const D = self.Desprocrastina;
const SCRIPT_ID = 'meus-sites';
const FILES = ['sites.js', 'themes.js', 'messages.js', 'engine.js', 'stats.js', 'content.js'];

let queue = Promise.resolve();
/** Em fila: dois eventos seguidos não podem registrar o mesmo script duas vezes. */
const sync = () => { queue = queue.then(apply).catch((e) => console.warn('desprocrastina:', e.message)); };

async function apply() {
  const { customSites = [] } = await chrome.storage.local.get('customSites');
  const matches = [];
  for (const host of customSites) {
    const pattern = D.matchPattern(host);
    if (await chrome.permissions.contains({ origins: [pattern] })) matches.push(pattern);
  }

  const [current] = await chrome.scripting.getRegisteredContentScripts({ ids: [SCRIPT_ID] });
  const before = current ? current.matches : [];
  if (!matches.length) {
    if (current) await chrome.scripting.unregisterContentScripts({ ids: [SCRIPT_ID] });
  } else {
    const script = { id: SCRIPT_ID, matches, js: FILES, runAt: 'document_start' };
    if (current) await chrome.scripting.updateContentScripts([script]);
    else await chrome.scripting.registerContentScripts([script]);
  }

  // Abas já abertas de um site recém-adicionado passam a valer na hora.
  const added = matches.filter((m) => !before.includes(m));
  if (added.length) {
    for (const tab of await chrome.tabs.query({ url: added })) {
      chrome.scripting.executeScript({ target: { tabId: tab.id }, files: FILES }).catch(() => {});
    }
  }

  // Tira a autorização de sites removidos da lista.
  const { origins = [] } = await chrome.permissions.getAll();
  const wanted = new Set(customSites.map(D.matchPattern));
  const builtin = new Set(chrome.runtime.getManifest().content_scripts[0].matches);
  const extra = origins.filter((o) => o.startsWith('*://*.') && !wanted.has(o) && !builtin.has(o));
  if (extra.length) await chrome.permissions.remove({ origins: extra });
}

chrome.runtime.onInstalled.addListener(sync);
chrome.runtime.onStartup.addListener(sync);
chrome.permissions.onAdded.addListener(sync);
chrome.permissions.onRemoved.addListener(sync);
chrome.storage.onChanged.addListener((changes) => { if (changes.customSites) sync(); });
