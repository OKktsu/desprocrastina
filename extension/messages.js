// Mesmas frases do app Android (core/Messages.kt).
(function (root) {
  const MESSAGES = [
    'O começo é a parte mais difícil. Faça só os primeiros 2 minutos.',
    'Escolha o menor passo possível e faça agora.',
    'Feito é melhor que perfeito.',
    'A vontade costuma chegar depois que você começa.',
    'Só 5 minutos na tarefa. Depois você decide se continua.',
    'Uma coisa de cada vez.',
    'Abrir o material da tarefa já é começar.',
    'Cada vez que você volta para a atividade conta.',
  ];

  /** Sorteia uma frase diferente da anterior. */
  function nextMessage(previous) {
    const options = MESSAGES.filter((m) => m !== previous);
    return options[Math.floor(Math.random() * options.length)];
  }

  const api = { MESSAGES, nextMessage };
  root.Desprocrastina = Object.assign(root.Desprocrastina || {}, api);
  if (typeof module !== 'undefined') module.exports = api;
})(typeof self !== 'undefined' ? self : globalThis);
