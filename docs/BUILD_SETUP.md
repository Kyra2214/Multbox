# Configuração de desenvolvimento

## Ferramentas

- JDK 17.
- Android SDK Platform 37 para compileSdk.
- Android SDK Platform 36 para targetSdk.
- Android Gradle Plugin 9.5.0.
- Gradle 9.6.0 (versão mínima exigida pelo AGP 9.5).
- Kotlin 2.4.21.
- Jetpack Compose BOM 2026.08.00.
- AndroidX WebKit 1.18.0.

## Módulo atual

O projeto inicia com o módulo Gradle `:app`. Os módulos de domínio, dados e features serão separados incrementalmente conforme o roadmap exigir, evitando módulos vazios sem implementação.

## Dependências centrais

As versões estão centralizadas em `gradle/libs.versions.toml`. Repositórios são declarados em `settings.gradle.kts`.

## Estado do wrapper

O projeto ainda não contém os scripts e o JAR binário do Gradle Wrapper. A distribuição de referência é Gradle 9.6.0. A inclusão do wrapper completo permanece pendente; não criar um script chamado `gradlew` que apenas encaminhe para uma instalação local, pois isso seria enganoso.

## Comandos previstos após disponibilizar o wrapper

- `./gradlew :app:assembleDebug`
- `./gradlew :app:lint`

Esses comandos estão documentados para a validação final. Não foram executados durante a implementação.
