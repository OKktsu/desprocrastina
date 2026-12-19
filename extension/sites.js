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

  function siteForHost(hostname) {
    const h = String(hostname).toLowerCase();
    return SITES.find((s) => s.hosts.some((d) => h === d || h.endsWith('.' + d))) || null;
  }

  const api = { SITES, siteForHost };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
