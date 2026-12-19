# desprocrastina

App pessoal contra procrastinação. Ao abrir uma rede social, pergunta **"você terminou sua atividade?"**.
Se a resposta for "estou procrastinando", bloqueia todas as redes monitoradas por 5 minutos.

## Estrutura

- `core/` – regras (Kotlin puro, testável na JVM): `./gradlew :core:test`
- `app/` – app Android (Kotlin + Compose). Um `AccessibilityService` detecta o app em primeiro plano e desenha o pop-up.
- `extension/` – (próxima fase) extensão do Chrome.

## Rodar no Android

1. Abra no Android Studio (ou `./gradlew :app:assembleDebug` e instale o APK).
2. Abra o app → "Abrir configurações de acessibilidade" → ative **desprocrastina**.
   (Em Android 13+, apps instalados fora da Play Store pedem antes: Info do app → ⋮ → "Permitir configurações restritas".)
3. Abra o TikTok/Instagram e responda ao pop-up.

## Privacidade

Tudo local. O serviço só lê o nome do pacote do app em primeiro plano; `canRetrieveWindowContent=false`.
