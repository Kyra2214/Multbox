# Configuração de desenvolvimento

## Ferramentas

- JDK 17.
- Android SDK Platform 37 para compileSdk.
- Android SDK Platform 36 para targetSdk.
- Android Gradle Plugin 9.3.1.
- Gradle 9.9.3 via Gradle Wrapper versionado.
- Kotlin 2.4.21.
- Jetpack Compose BOM 2026.08.00.
- AndroidX WebKit 1.18.0.

## Módulo atual

O projeto inicia com o módulo Gradle `:app`. Os módulos de domínio, dados e features serão separados incrementalmente conforme o roadmap exigir, evitando módulos vazios sem implementação.

## Dependências centrais

As versões estão centralizadas em `gradle/libs.versions.toml`. Repositórios são declarados em `settings.gradle.kts`.

## Estado do wrapper

O projeto contém os scripts e o JAR binário do Gradle Wrapper. O wrapper fixa a distribuição Gradle 9.9.3 para que o build local e o CI usem a mesma versão.

## CI

O workflow `.github/workflows/android-ci.yml` executa lint e `assembleDebug` em pushes para `main`, pull requests e disparos manuais. O APK debug é publicado como artefato do workflow por 14 dias.

## Comandos locais

- `./gradlew :app:assembleDebug`
- `./gradlew :app:lint`

Esses comandos são os mesmos usados pelo CI. O build local requer JDK 17 e Android SDK com as plataformas 36 e 37.
