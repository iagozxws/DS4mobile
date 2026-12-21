# DS4toXbox Bridge

App Android (Kotlin + Jetpack Compose + C++/NDK) que intercepta um DualShock 4 (Bluetooth/USB)
e cria um controle virtual Xbox 360 (045E:028E) via `evdev` + `uinput`, usando o Shizuku (sem root).

## Build (GitHub Actions)
1. Suba esta pasta para um repositório no GitHub (branch qualquer).
2. O workflow `.github/workflows/build_apk.yml` roda a cada push e publica o APK em *Actions > Artifacts*.
3. (Opcional) Para APK release assinado, crie os secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
   `KEY_ALIAS` e `KEY_PASSWORD`.

O Gradle Wrapper não é necessário: o workflow instala o Gradle 8.9 diretamente.

## Primeiro uso no aparelho
1. Siga o "Guia de configuração" dentro do app (Shizuku + Depuração USB (Configurações de segurança) no HyperOS).
2. Configurações > **Testar ambiente**: confirma se o uid do Shizuku consegue abrir `/dev/uinput`.
3. Aba Ponte > **Iniciar ponte**; confira na aba Testador.
