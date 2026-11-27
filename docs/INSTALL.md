# Instalação do Multbox

**Estado:** nenhum APK foi gerado até agora. O projeto nunca foi compilado (o ambiente de implementação não tem Gradle, Android SDK nem rede). Este guia descreve o procedimento previsto para a Fase 11; nenhum passo abaixo foi executado.

## Requisitos do aparelho
- Android 9 (API 28) ou superior (`minSdk = 28`).
- Android System WebView atualizado. Com suporte a perfis múltiplos (AndroidX `MULTI_PROFILE`), cada Box usa um perfil nomeado; sem esse suporte, o app usa o modo isolado por processo (até 4 Boxes). A Configurações > Sobre mostra o modo ativo.
- Conexão à internet para abrir os sites.

## Compilar (em máquina com SDK)
1. Instalar JDK 17 e Android SDK Platforms 36 e 37 (ver `docs/BUILD_SETUP.md`).
2. Gerar o Gradle Wrapper 9.5.0 (`gradle wrapper --gradle-version 9.5.0`); o wrapper ainda não está no repositório.
3. Executar `./gradlew :app:assembleDebug`. O APK de depuração fica em `app/build/outputs/apk/debug/`.
4. Corrigir eventuais erros de compilação: o código dos workers, IPC e telas recentes nunca foi compilado.

## Instalar
1. No aparelho, permitir a instalação de apps de fonte desconhecida para o gerenciador de arquivos ou navegador usado.
2. Copiar o APK para o aparelho e abri-lo, ou usar `adb install -r app-debug.apk` com depuração USB ativada.
3. Abrir o Multbox, criar duas Boxes e conferir o modo de isolamento em Configurações > Sobre.

## Assinatura e release
Um APK de release exige keystore própria e configuração de assinatura, ainda não definidas. Não há distribuição pela Play Store nesta fase.

## Desinstalar e dados
Desinstalar remove banco, preferências, cache e perfis WebView do app. Arquivos exportados para locais escolhidos pelo usuário permanecem.
