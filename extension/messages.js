// Mesmas frases do app Android (core/Messages.kt).
(function (root) {
  const MESSAGES = [
    'Os primeiros minutos são os mais pesados. Atravesse só eles.',
    'Você está sem as redes agora. Use esse tempo para começar.',
    'Qual é o menor passo? Abra o arquivo, escreva o título, separe o material.',
    'Não precisa terminar. Precisa começar.',
    'Só 5 minutos na tarefa. Depois você decide se continua.',
    'Vontade costuma vir depois de começar, não antes.',
    'Começar mal é melhor que não começar.',
    'Troque "fazer o trabalho" por uma ação que dá para ver: "escrever três linhas".',
    'Decida agora: quando essa tela sumir, qual é a primeira coisa que você faz?',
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
