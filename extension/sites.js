// Redes sociais conhecidas. `hosts` casa o domínio e subdomínios.
(function (root) {
  const SITES = [
    { id: 'tiktok', label: 'TikTok', hosts: ['tiktok.com'], defaultOn: true },
    { id: 'instagram', label: 'Instagram', hosts: ['instagram.com'], defaultOn: true },
    { id: 'threads', label: 'Threads', hosts: ['threads.net', 'threads.com'], defaultOn: true },
    { id: 'facebook', label: 'Facebook', hosts: ['facebook.com'], defaultOn: true },
    { id: 'x', label: 'X (Twitter)', hosts: ['x.com', 'twitter.com'], defaultOn: true },
    { id: 'kwai', label: 'Kwai', hosts: ['kwai.com'], defaultOn: true },
    { id: 'reddit', label: 'Reddit', hosts: ['reddit.com'], defaultOn: true },
    { id: 'snapchat', label: 'Snapchat', hosts: ['snapchat.com'], defaultOn: true },
    { id: 'pinterest', label: 'Pinterest', hosts: ['pinterest.com'], defaultOn: false },
    { id: 'youtube', label: 'YouTube', hosts: ['youtube.com'], defaultOn: false },
  ];

  /** Site que a própria pessoa adicionou. `id` leva o prefixo "c:" para não colidir com os conhecidos. */
  const customSite = (host) => ({ id: 'c:' + host, label: host, hosts: [host], custom: true, defaultOn: true });

  const allSites = (custom) => SITES.concat((custom || []).map(customSite));

  function siteForHost(hostname, custom) {
    const h = String(hostname).toLowerCase();
    return allSites(custom).find((s) => s.hosts.some((d) => h === d || h.endsWith('.' + d))) || null;
  }

  /** "https://www.Exemplo.com/pagina" → "exemplo.com"; null se não parecer um site. */
  function parseHost(input) {
    const text = String(input || '').trim();
    if (!text) return null;
    let url;
    try { url = new URL(text.includes('://') ? text : 'https://' + text); } catch (_) { return null; }
    if (url.protocol !== 'http:' && url.protocol !== 'https:') return null;
    const host = url.hostname.replace(/\.$/, '').replace(/^www\./, '');
    return /^[a-z0-9-]+(\.[a-z0-9-]+)+$/.test(host) ? host : null;
  }

  const matchPattern = (host) => `*://*.${host}/*`;
  const siteLabel = (id) => (id.startsWith('c:') ? id.slice(2) : (SITES.find((s) => s.id === id) || { label: id }).label);

  const api = { SITES, allSites, siteForHost, parseHost, matchPattern, siteLabel };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
