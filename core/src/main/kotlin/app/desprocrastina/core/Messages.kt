package app.desprocrastina.core

/** Frases de apoio para começar a tarefa. A extensão tem a mesma lista em messages.js. */
val MESSAGES = listOf(
    "O começo é a parte mais difícil. Faça só os primeiros 2 minutos.",
    "Escolha o menor passo possível e faça agora.",
    "Feito é melhor que perfeito.",
    "A vontade costuma chegar depois que você começa.",
    "Só 5 minutos na tarefa. Depois você decide se continua.",
    "Uma coisa de cada vez.",
    "Abrir o material da tarefa já é começar.",
    "Cada vez que você volta para a atividade conta.",
)

/** Sorteia uma frase diferente da anterior. */
fun nextMessage(previous: String? = null): String = MESSAGES.filter { it != previous }.random()
