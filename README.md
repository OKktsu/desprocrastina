# desprocrastina

App pessoal contra procrastinação. Ao abrir uma rede social, pergunta **"você terminou sua atividade?"**.
Se a resposta for "estou procrastinando", bloqueia todas as redes monitoradas por 5 minutos.

## Estrutura

- `core/` – regras (Kotlin puro, testável na JVM): `./gradlew :core:test`
- `app/` – app Android (Kotlin + Compose). Um `AccessibilityService` detecta o app em primeiro plano e desenha o pop-up.
- `extension/` – extensão do Chrome (Manifest V3, JS puro, sem build). Testes: `node --test extension/test/*.test.js`

## Rodar no Android

1. Abra no Android Studio (ou `./gradlew :app:assembleDebug` e instale o APK).
2. Abra o app → "Abrir configurações de acessibilidade" → ative **desprocrastina**.
   (Em Android 13+, apps instalados fora da Play Store pedem antes: Info do app → ⋮ → "Permitir configurações restritas".)
3. Abra o TikTok/Instagram e responda ao pop-up.

## Temas

Escuro, Menta, Areia e Índigo, escolhidos na tela do app e na janela do ícone da extensão (cada um guarda a sua escolha).
As cores ficam em `core/.../Themes.kt` e `extension/themes.js`; mantenha os dois iguais.
Design: https://www.figma.com/design/I4uvYVbaEz6I6CrNGKtF5m

## Meus sites

Na janela do ícone da extensão dá para adicionar qualquer site (vale o domínio inteiro, com subdomínios).
O Chrome pede autorização para cada um. No celular isso ainda não existe.

## Painel de uso

Tempo por app (celular, aba "Painel") e por site (Chrome, botão na janela do ícone): hoje, 7 e 30 dias, e quantas vezes
você respondeu "terminei" ou "estou procrastinando". Só o que é monitorado; cada aparelho tem o seu, guardado localmente.
No Android é preciso permitir "Acesso ao uso". O histórico acumula a partir da instalação (o sistema guarda poucos dias).

## Pomodoro e ajuda

Aba "Ajuda" no app e botão "Pomodoro e ajuda" na extensão:

- **Só 5 minutos** e **Planeje o começo** (tarefa, primeiro passo, quando e onde).
- **Pomodoro** com tempos ajustáveis (padrão: 4 focos de 25 min, pausas de 5 e uma de 15). Desliga sozinho no fim.
- Tela de foco preta em tela cheia, com o tempo e o primeiro passo; muda de cor no descanso.
- Textos curtos sobre por que a gente adia e como dividir uma tarefa. Fontes: Sirois e Pychyl (2013), sobre
  procrastinação e regulação de humor; Gollwitzer e Sheeran (2006), sobre planos "quando, então".

Durante o foco as redes monitoradas ficam bloqueadas; na pausa, liberadas.

## Visual

Preto, um laranja só, números gigantes e blocos com borda para separar cada assunto, abas em cima no computador e menu no canto no celular. Fonte Inter Tight (licença OFL, em
`extension/fonts/OFL.txt`). Os outros temas trocam só as cores.

## Privacidade

Tudo local. O serviço só lê o nome do pacote do app em primeiro plano; `canRetrieveWindowContent=false`.

## Extensão do Chrome

Mesmo comportamento do app, nos sites de redes sociais. Baixe `desprocrastina-chrome.zip` na página de Releases,
extraia, abra `chrome://extensions`, ligue o **Modo do desenvolvedor** → **Carregar sem compactação** → escolha a pasta extraída.
O bloqueio vale para todas as redes e todas as abas do Chrome. (O estado não é sincronizado com o celular.)
