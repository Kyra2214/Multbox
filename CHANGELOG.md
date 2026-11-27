# Changelog

Todas as alterações relevantes do Multbox serão registradas aqui.

## [Unreleased]

### 2026-11-27
- Iniciada a execução do Roadmap na branch `main`.
- Concluído o primeiro submódulo da Fase 0: inspeção remota do repositório e registro da estrutura inicial.
- Criado `docs/REPOSITORY_AUDIT.md` com inventário, commit de referência, limitações da inspeção e pendências.
- Criado `RESUME_SESSION.md` para retomada precisa da execução.
- Nenhum teste, build ou validação foi executado, conforme instrução do usuário.

### 2026-11-27 (continuação)
- Definido baseline inicial: minSdk 28, compileSdk 36 e targetSdk 36.
- Registradas plataformas-alvo e implicações de `WebView.setDataDirectorySuffix()` em `docs/ANDROID_BASELINE.md`.
- Nenhuma configuração Gradle, build ou teste foi executado nesta etapa.

### 2026-11-27 (continuação)
- Definida arquitetura Gradle multi-módulo, responsabilidades e regras de dependência em `docs/ARCHITECTURE.md`.
- Registrada separação entre domínio, features, dados, plataforma WebView e adaptadores de provedores.

### 2026-11-27 (continuação)
- Documentadas limitações de diretório de dados por processo, inicialização WebView e pool finito de workers em `docs/WEBVIEW_LIMITATIONS.md`.
- Mantida como pendente a prova técnica de isolamento; não foi declarada comprovação sem código e validação.

### 2026-11-27 (continuação)
- Adicionado protótipo Kotlin para associar WebViews a perfis AndroidX Multi-Profile por Box em `poc/src/main/java/com/kyra2214/multbox/poc/WebViewProfileFactory.kt`.
- Documentada a estratégia preferencial/fallback em `docs/ISOLATION_DESIGN.md` e atualizados os documentos de arquitetura e limitações.
- Definida política de ciclo de vida, persistência e retenção em `docs/LIFECYCLE_AND_DATA_POLICY.md`.
- A prova prática permanece pendente de integração ao projeto Android e validação final.
