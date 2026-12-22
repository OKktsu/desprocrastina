// Mesmos temas do app Android (core/Themes.kt).
(function (root) {
  const theme = (id, label, bg, surface, line, text, muted, primary, onPrimary, alert, radius = 16, chipRadius = 20, serif = false) =>
    ({ id, label, bg, surface, line, text, muted, primary, onPrimary, alert, radius, chipRadius, serif });

  const THEMES = [
    theme('escuro', 'Escuro', '#0F1412', '#18201D', '#2C3833', '#F2F5F3', '#9AA8A1', '#5FD39A', '#08130D', '#FF7A66'),
    theme('menta', 'Menta', '#F6F8F7', '#FFFFFF', '#D5DEDA', '#101A15', '#55635C', '#167A4A', '#FFFFFF', '#C23A28'),
    theme('areia', 'Areia', '#FBF6EE', '#F1E8D8', '#DCCFB8', '#2B2318', '#6B5D49', '#4F6B2F', '#FFFFFF', '#A8431C', 8, 8, true),
    theme('indigo', 'Índigo', '#F3F4FD', '#FFFFFF', '#D9DBF0', '#17163A', '#585A7D', '#4B47C9', '#FFFFFF', '#B82E55', 32, 20),
  ];

  const themeById = (id) => THEMES.find((t) => t.id === id) || THEMES[0];

  /** Variáveis CSS do tema, como pares [nome, valor]. */
  const themeVars = (t) => [
    ['--bg', t.bg], ['--surface', t.surface], ['--line', t.line], ['--text', t.text], ['--muted', t.muted],
    ['--primary', t.primary], ['--on-primary', t.onPrimary], ['--alert', t.alert],
    ['--radius', t.radius + 'px'], ['--chip-radius', t.chipRadius + 'px'],
    ['--title-font', t.serif ? 'Lora, Georgia, serif' : 'system-ui, sans-serif'],
  ];

  const api = { THEMES, themeById, themeVars };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
