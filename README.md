# Multbox

> Navegador Android com ambientes de navegação isolados, gerenciamento de sessões e transferência de contexto entre serviços web.

## Visão do produto

O Multbox será um aplicativo Android que gerencia múltiplos ambientes independentes de navegação. A inspiração funcional é o gerenciador de múltiplas instâncias do BlueStacks, mas o projeto não virtualizará Androids completos: cada Box será um perfil de navegador gerenciado pelo aplicativo.

A primeira integração de referência será a interface web da Venice AI. O desenho permitirá adicionar outros sites no futuro, sem depender de APIs. O usuário utilizará os próprios sites e os mecanismos normais de autenticação oferecidos por eles.

## Decisões já tomadas

1. Uma Box equivale a uma sessão/perfil independente.
2. Cada Box terá cookies, cache, Local Storage, IndexedDB, dados de sites e estado de navegação próprios, desde que a arquitetura Android escolhida comprove esse isolamento.
3. O usuário poderá criar, abrir, suspender, restaurar, clonar configurações e excluir Boxes.
4. Cada Box poderá manter um login diferente. Exemplo: Box A com uma conta Google e Box B com outra, quando o site permitir autenticação Google.
5. O login ocorrerá diretamente no site. O Multbox não capturará senhas nem tokens.
6. Venice será o primeiro site de referência. Outros provedores serão avaliados depois.
7. Não haverá integração por API no escopo inicial. O usuário utilizará as interfaces web dos serviços.
8. O histórico não será monitorado nem armazenado continuamente. A coleta ocorrerá somente quando o usuário tocar em Gerar Contexto.
9. O Context Engine produzirá Markdown com objetivo, instruções, decisões, progresso, problemas, pendências e próxima tarefa.
10. O usuário poderá copiar, exportar, compartilhar e importar o arquivo Markdown para continuar em outra IA.
11. VPN, proxy, mascaramento de IP e roteamento por Box ficam fora do MVP. Poderão ser avaliados futuramente para privacidade e conectividade legítimas.
12. Isolamento de perfil não garante novas cotas de serviços. O Multbox não automatizará rotação de contas, IPs ou identidades para contornar limites, CAPTCHA ou regras de plataformas.
13. O produto será um navegador com perfis isolados, não uma VM Android nem um emulador de sistema operacional.

## Arquitetura e módulos

### 1. AppShell e interface
- AppShell: navegação principal, tema, preferências e tratamento global de erros.
- Dashboard: visão geral das Boxes e ações rápidas.
- BoxWorkspace: exibe diretamente a página selecionada; a única ação fixa no topo é “Trocar Box”, que alterna entre perfis sem retornar ao dashboard. Não há barra de endereço nem controles de navegação do navegador na tela da Box.
- ContextWorkspace: geração, pré-visualização, edição, cópia, exportação e importação de contexto.
- Settings: preferências, privacidade, armazenamento e informações do aplicativo.

### 2. BoxManager
- BoxProfile: ID estável, nome, ícone, datas, preferências e site inicial.
- BoxRepository: persistência dos metadados.
- BoxLifecycle: estados ativa, suspensa, arquivada e erro.
- BoxFactory: criação de novos perfis.
- BoxCloner: clonagem de configurações sem copiar credenciais ou cookies por padrão.
- BoxDeletion: exclusão com confirmação explícita.
- BoxDashboard: listagem, seleção e organização das Boxes.

### 3. BrowserEngine
- WebViewHost: criação e ciclo de vida da WebView.
- NavigationController: endereço, voltar, avançar, atualizar e parar.
- QuickBoxSwitcher: alternância direta entre Boxes a partir do navegador Multi-Profile e também nas Activities worker via IPC autenticado, preservando URL/rolagem e o slot de cada sessão.
- LoadingState: progresso e falhas de carregamento.
- DownloadManager: downloads iniciados pelo usuário.
- ExternalNavigation: abertura externa quando um site não funcionar em WebView.
- SiteCompatibility: JavaScript, cookies, armazenamento web e ajustes de compatibilidade.
- WebPermissions: câmera, microfone, localização e arquivos com consentimento contextual.
- SoftInputLayout: redimensionamento previsível da janela quando o teclado virtual aparece.

### 4. ProfileStorage e isolamento
- CookieStore: cookies separados por perfil.
- CacheStore: cache separado.
- WebStorage: Local Storage e IndexedDB.
- ServiceWorkerStorage: dados de Service Workers e Cache Storage.
- PermissionStore: permissões por Box.
- ProfilePersistence: persistência e restauração.
- StorageIsolation: estratégia real de isolamento entre processos/perfis.
- DataDeletion: limpeza seletiva de uma Box sem afetar as demais.

**Risco técnico central:** a estratégia principal agora usa AndroidX WebKit Multi-Profile, com um perfil nomeado por Box e `WebViewCompat.setProfile()` antes de qualquer navegação. A disponibilidade é verificada em runtime. Se o provedor não oferecer MULTI_PROFILE, a Box não usa silenciosamente o perfil Default; o fallback por processos/sufixos permanece pendente de decisão técnica. A comprovação cruzada de cookies, Local Storage, IndexedDB e Service Workers fica para a validação final.

### 5. IdentityManager
- AccountAssociation: apelido opcional, domínio/provedor e Box associada.
- LoginFlow: autenticação manual diretamente no site.
- GoogleSignInCompatibility: testar o fluxo “Entrar com Google” quando permitido pelo site e pelo ambiente.
- ExternalAuth: alternativa de navegador externo quando exigida pelo provedor.
- SessionStatus: conectado, expirado, desconectado ou desconhecido.
- DisconnectAccount: desconectar e limpar os dados de autenticação daquela Box.
- CredentialSafety: não armazenar senhas em texto puro nem interceptar tokens.

O e-mail/apelido é informado pelo usuário; o estado conectado também é confirmado manualmente. O Multbox não presume que conseguirá ler automaticamente a conta autenticada. A autenticação ocorre no site dentro do perfil isolado. Google pode bloquear WebViews incorporadas; o app avisa e oferece abertura externa sem prometer transferência de cookies.

### 6. SessionManager e ResourceManager
- NavigationSnapshot: URL e estado de navegação recuperável.
- SessionRestore: restauração após fechar e reabrir o app.
- SessionExpiry: indicação de sessão expirada quando detectável.
- BoxSuspend: suspensão e liberação de recursos.
- BoxResume: retomada sob demanda.
- MemoryMonitor: acompanhamento aproximado de RAM.
- CrashRecovery: recuperação após encerramento inesperado.
- ActiveBoxLimit: limitar Boxes simultaneamente ativas conforme memória do aparelho.

### 7. ProviderRegistry e adaptadores web
- ProviderRegistry: nome, domínio, URL inicial, ícone e capacidades.
- GenericWebAdapter: navegação genérica para sites comuns.
- VeniceAdapter: primeira integração de referência.
- ProviderCompatibility: particularidades de cada site.
- FutureAdapters: estrutura para adicionar outros serviços após a primeira versão estável.

### 8. ConversationExtractors
- ExtractorContract: interface comum para extratores.
- VeniceConversationExtractor: coleta sob demanda do conteúdo acessível na página Venice.
- MessageNormalizer: normalização de autor, conteúdo e ordem.
- ExtractionValidator: detectar mensagens ausentes ou extração incompleta.
- ManualFallback: colar ou importar a conversa quando a página não permitir extração.
- SiteChangeDetection: identificar quando mudanças no site quebram o extrator.

A extração automática não será prometida para qualquer site. Cada plataforma poderá exigir um extrator próprio e algumas conversas poderão exigir captura manual.

### 9. ContextEngine
- ContextRequest: execução somente após ação explícita do usuário.
- ConversationCollector: obter conteúdo disponível na página atual.
- ContextAnalyzer: identificar objetivo, decisões e estado do trabalho.
- InstructionPreserver: preservar regras, restrições e instruções importantes.
- ProgressTracker: registrar concluído, em andamento e pendente.
- IssueTracker: problemas, tentativas e resultados conhecidos.
- NextStepGenerator: próxima tarefa recomendada.
- UncertaintyMarker: destacar lacunas, ambiguidades e dados não verificados.
- ContextComposer: montar o documento final.

### 10. MarkdownManager
- MarkdownPreview: pré-visualização.
- MarkdownExporter: gerar arquivo .md.
- ClipboardAction: copiar conteúdo.
- ShareAction: compartilhar arquivo.
- ContextImporter: importar arquivo ou texto.
- ImportPreview: revisar antes de aceitar.
- ContextVersioning: manter versões anteriores.
- ProjectAssociation: associar contexto a um projeto/Box.

### 11. ProjectMemory
- ProjectProfile: nome e objetivo do projeto.
- ProjectRules: instruções e restrições permanentes.
- ProjectDecisions: decisões confirmadas.
- ProjectStatus: progresso e pendências.
- ProjectContextHistory: versões dos contextos gerados.
- ProjectReferences: links e arquivos citados.
- ProjectRestore: reconstrução do estado de trabalho a partir do contexto importado.

### 12. DataLayer
- RoomDatabase: banco local.
- BoxDao: metadados das Boxes.
- ProviderDao: provedores e configurações.
- ProjectDao: projetos.
- ContextDao: contextos e versões.
- PreferencesStore: preferências.
- DatabaseMigrations: migrações versionadas.
- RetentionPolicy: não armazenar conversas continuamente; guardar somente o que o usuário solicitar salvar/importar.

### 13. SecurityPrivacy
- SecureStorage: proteção de configurações sensíveis.
- PermissionReview: revisão de permissões.
- TransportSecurity: HTTPS/TLS e validação de certificados.
- CookieControls: controles de cookies compatíveis.
- PrivacyDashboard: transparência sobre dados locais.
- SecureLogging: logs sem senhas, tokens ou cookies.
- ExplicitDeletion: nenhuma exclusão de dados persistentes sem ação clara do usuário.

### 14. NetworkPrivacy (futuro, fora do MVP)
- Estudo de VPN/Proxy para privacidade e conectividade legítimas.
- Diagnóstico de IP e DNS, se aprovado em fase futura.
- Avaliação técnica de roteamento por Box.
- Nenhuma promessa de IP independente por Box sem suporte comprovado.
- Nenhuma rotação destinada a contornar limites de plataformas.

## Roadmap completo

### Fase 0 — Especificação e prova técnica
- [x] Inspecionar o repositório e registrar a estrutura inicial.
- [x] Definir versão mínima do Android e dispositivos-alvo.
- [x] Definir arquitetura de módulos e convenções.
- [x] Documentar limitações do Android WebView.
- [ ] Fazer prova técnica de isolamento por perfil/processo.
- [x] Definir ciclo de vida, persistência e política de dados.
**Entrega:** especificação técnica e decisão fundamentada sobre isolamento.

### Fase 1 — Fundação Android
- [x] Criar projeto Kotlin/Android.
- [x] Configurar Gradle e dependências essenciais.
- [x] Criar Activity principal e navegação Compose.
- [x] Criar tema, componentes e tratamento global de erros.
**Entrega:** aplicativo inicial compilável.

### Fase 2 — BoxManager
- [x] Criar BoxProfile e estados.
- [x] Criar banco Room e BoxRepository.
- [x] Criar Dashboard de Boxes.
- [x] Criar, renomear, selecionar e excluir com confirmação.
- [x] Criar clonagem segura de configurações.
**Entrega:** gerenciamento básico de Boxes.

### Fase 3 — BrowserEngine
- [x] Integrar Android WebView.
- [x] Implementar navegação interna por endereço e controles (a interface final da Box oculta esses controles e mantém apenas “Trocar Box” no topo).
- [x] Implementar navegação e estados de carregamento.
- [x] Implementar downloads HTTPS iniciados pelo usuário, com confirmação, destino escolhido e cookies do perfil da Box.
- [x] Tratar erros HTTP e SSL sem ignorar certificados inválidos.
- [x] Implementar permissões web com consentimento.
- [x] Implementar abertura externa para sites incompatíveis.
- [x] Definir política de compatibilidade WebView por perfil e cookies de terceiros.
**Entrega:** navegador funcional dentro de uma Box.

### Fase 4 — Isolamento real
- [ ] Validar o comportamento padrão de armazenamento WebView.
- [x] Implementar diretórios/perfis isolados.
- [ ] Implementar processos separados quando exigidos. (parcial: 4 workers `IsolatedBoxActivity0..3` declarados com `android:process`, `WorkerSlotAllocator` com vínculo permanente Box→slot e `IsolatedBoxLauncher`; integrado ao dashboard (Abrir usa o worker quando falta MULTI_PROFILE), com limpeza/liberação do slot ao excluir, redefinir ou desconectar; IPC de snapshots de sessão implementado (URL, título e rolagem salvos pelo processo principal e restaurados ao reabrir); downloads, permissões web e seletor de arquivos funcionam dentro do worker; captura manual de contexto (Venice com fallback bruto; copiar, compartilhar e salvar .md) funciona no worker; aviso de autenticação Google e abertura externa explícita implementados no worker; a associação de conta por Box já é feita no dashboard (processo principal); o documento gerado no worker pode ser salvo no histórico (nova versão + índice de links) via IPC; regras/decisões de ProjectMemory continuam editáveis apenas na UI principal)
- [ ] Configurar o sufixo de dados antes de criar WebViews. (parcial: `MultboxApplication` + `WebViewDataDirectoryConfigurator` aplicam o sufixo `multbox_worker_N` no início de processos worker, nunca no principal; workers já declarados no manifesto; falta apenas a comprovação prática na validação final)
- [x] Implementar isolamento por perfil para cookies, cache, Local Storage, IndexedDB e Service Workers (comprovação prática pendente).
- [ ] Comprovar que login em uma Box não aparece em outra.
- [x] Implementar limpeza seletiva por Box e geração de perfil.
- [ ] Comprovar que limpar uma Box não afeta as demais.
- [x] Documentar limitações por versão Android/WebView.
**Entrega:** isolamento demonstrado, não apenas presumido.

### Fase 5 — Persistência e Multi-Box
- [x] Persistir metadados e snapshots de navegação.
- [x] Restaurar Boxes e seleção após reiniciar o aplicativo.
- [x] Implementar suspensão e retomada.
- [x] Gerenciar memória e limite de Boxes ativas.
- [x] Alternar entre Boxes pelo dashboard.
- [x] Recuperar URL, título e posição de rolagem após encerramento inesperado.
**Entrega:** múltiplas sessões gerenciáveis.

### Fase 6 — IdentityManager
- [x] Implementar associação de conta por Box.
- [x] Permitir login manual nos sites.
- [ ] Testar “Entrar com Google” quando suportado (validação final).
- [x] Implementar autenticação externa quando exigida, com aviso de que cookies podem não retornar à Box.
- [x] Exibir estado da sessão, com confirmação manual pelo usuário.
- [x] Permitir desconectar e limpar uma sessão.
- [ ] Validar que contas e cookies não se misturam (validação final).
**Entrega:** logins independentes por Box, conforme suporte dos sites.

### Fase 7 — Venice
- [x] Cadastrar Venice no ProviderRegistry.
- [x] Abrir a interface web oficial como URL inicial da Box Venice.
- [x] Implementar probe de DOM com metadados e sem conteúdo privado.
- [x] Implementar extrator sob demanda com heurísticas data-testid/data-message-id/classes.
- [x] Detectar extração incompleta ou papéis ambíguos.
- [x] Usar captura bruta da página como fallback quando a extração estruturada não for confiável.
- [x] Oferecer importação manual de texto/Markdown como alternativa.
- [ ] Inspecionar DOM real e confirmar/ajustar seletores estáveis (pendência de execução no app).
- [ ] Validar navegação, login e persistência (validação final).
**Entrega:** Venice utilizável como primeiro provedor web.

### Fase 8 — ContextEngine
- [x] Definir modelo normalizado de mensagem e validação/ordenação.
- [x] Coletar conteúdo somente após toque em Gerar Contexto.
- [x] Preservar código, links, listas e tabelas quando acessíveis.
- [x] Compor objetivo, instruções, decisões, progresso e pendências.
- [x] Incluir problemas, tentativas e próxima tarefa.
- [x] Marcar lacunas e incertezas.
- [x] Criar pré-visualização.
- [x] Implementar extração estruturada por papel com normalização e validação heurística; quando incompleta, cair para captura bruta.
- [ ] Validar seletores/heurísticas no DOM real da Venice; não declarar a extração como aprovada antes dessa etapa.
**Entrega:** contexto Markdown detalhado e confiável.

### Fase 9 — Importação, exportação e memória de projeto
- [x] Copiar Markdown.
- [x] Exportar e compartilhar arquivo .md.
- [x] Importar arquivo ou texto.
- [x] Pré-visualizar antes de confirmar.
- [x] Associar contexto a projeto e Box.
- [x] Manter versões anteriores.
- [x] Persistir ProjectProfile, regras, decisões, progresso e pendências.
- [x] Indexar referências Markdown por projeto.
- [x] Restaurar memória do projeto a partir de Markdown importado.
**Entrega:** transferência de contexto entre IAs.

### Fase 10 — Segurança e robustez
- [x] Revisar armazenamento e permissões.
- [x] Revisar TLS, navegação e logs.
- [x] Implementar limpeza seletiva explícita.
- [x] Implementar detecção não destrutiva de integridade e recuperação de estado de sessão.
- [x] Exportar cópia diagnóstica do banco e sidecars sob ação explícita, sem apagar o original.
- [x] Implementar restauração explícita de backup ZIP com validação, backup prévio e rollback; reparo automático de corrupção não é oferecido.
- [x] Documentar dados que permanecem no dispositivo.
**Entrega:** versão candidata revisada.

### Fase 11 — Validação integrada e release
- [ ] Testar criação, clonagem e exclusão de Boxes.
- [ ] Testar isolamento cruzado de cookies e armazenamento.
- [ ] Testar múltiplas contas e persistência.
- [ ] Testar suspensão/restauração e pressão de memória.
- [ ] Testar Venice e extração de conversas.
- [ ] Testar Markdown com conversas longas, código e tabelas.
- [ ] Testar importação em outro serviço.
- [ ] Corrigir defeitos.
- [ ] Gerar APK e documentar instalação. (parcial: `docs/INSTALL.md` escrito; APK não gerado, exige Gradle/SDK)
**Entrega:** primeira versão estável do Multbox.

### Fase 12 — Expansões futuras
- [ ] Adicionar novos provedores web.
- [ ] Criar novos extratores específicos.
- [ ] Ampliar controles de privacidade.
- [ ] Estudar VPN/Proxy para privacidade e conectividade.
- [ ] Avaliar roteamento por Box somente se tecnicamente suportado.
- [ ] Avaliar sincronização opcional em etapa própria.
**Entrega:** expansão após estabilização do MVP.

## Critérios de aceite do MVP

- [ ] Criar pelo menos duas Boxes.
- [ ] Abrir Venice em ambas.
- [ ] Fazer logins diferentes quando permitido.
- [ ] Comprovar isolamento de cookies e armazenamento.
- [ ] Fechar e reabrir o app sem perder sessões válidas.
- [ ] Suspender e restaurar sem misturar perfis.
- [ ] Gerar contexto somente por ação do usuário.
- [ ] Exportar e importar Markdown legível.
- [ ] Informar quando a extração não for integral.
- [ ] Não incluir VPN, rotação de IP ou automação de troca de contas no MVP.

## Estrutura de diretórios sugerida

```
app/src/main/java/.../multbox/
  app/
  ui/dashboard/
  ui/boxes/
  ui/browser/
  ui/context/
  ui/settings/
  core/box/
  core/browser/
  core/profile/
  core/identity/
  core/session/
  core/context/
  core/provider/
  core/security/
  data/database/
  data/dao/
  data/repository/
  platform/webview/
  platform/processes/
  platform/permissions/
  providers/venice/
  providers/generic/
docs/
  ARCHITECTURE.md
  ISOLATION_DESIGN.md
  SECURITY_AND_PRIVACY.md
  PROVIDER_VENICE.md
  CONTEXT_FORMAT.md
  TEST_PLAN.md
  DOWNLOADS.md
  PROJECT_MEMORY.md
```

## Regras de execução

- Implementar fases na ordem e respeitar dependências.
- Não declarar isolamento concluído sem comprovação técnica.
- Não antecipar VPN nem novos provedores.
- Não armazenar conversas continuamente.
- Não apagar Boxes, sessões ou contextos sem ação explícita do usuário.
- Preservar o escopo: navegador e perfis, sem Android virtual completo.
- Ao concluir cada fase, registrar arquivos alterados, decisões, limitações e próxima etapa.
- Atualizar este roadmap conforme o desenvolvimento avançar.

## Estado da execução

**Status:** execução do Roadmap iniciada em 2026-11-27.

**Branch:** `main`  
**Commit-base auditado:** `e383964684574315e24d1d5a6d9a9e5c21cf1463`  
**Progresso estimado:** 56% (estimativa de implementação; não representa aprovação de testes).

**Implementado:** Fases 1–6 possuem fundação, BoxManager, BrowserEngine, downloads HTTPS confirmados pelo usuário com destino SAF e cookies do perfil, perfis AndroidX Multi-Profile, persistência, lifecycle e associação de contas. Snapshots agora serializam gravações e exclusões por Box para impedir ressurreição de estado obsoleto. O dashboard agora detecta ausência de MULTI_PROFILE, mostra o provedor/versão e bloqueia Abrir para não compartilhar o perfil Default. O dashboard e a entrada direta da Box bloqueiam a navegação sem MULTI_PROFILE, sem fallback ao perfil Default. A limpeza de perfil respeita a exclusão assíncrona da API, só confirma sucesso quando `deleteProfile()` retorna `true` e recusa ações destrutivas em Boxes ainda ativas. A comprovação prática do isolamento e os fluxos Google permanecem na validação final.

**Implementado:** Fases 7–8 possuem VeniceAdapter, probe DOM, extrator heurístico sob demanda, validador de completude, fallback de captura bruta e ContextEngine Markdown. O extrator preserva turnos repetidos e ainda precisa ser comparado com o DOM real da Venice.

**Implementado:** Fases 9–10 possuem importação/exportação/compartilhamento/versionamento Markdown, ProjectMemory/References, políticas de segurança, inventário de dados, diagnóstico e restauração explícita do banco com rollback.

**AppShell/Settings:** tela de Configurações com tema, painel de privacidade (somente contagens), armazenamento e informações do app; preferências em SharedPreferences (suposição registrada: sem migração do Room).

**SessionExpiry:** aviso não destrutivo, por URL, quando uma conta marcada como conectada cai em página de login do provedor; confirmação manual obrigatória (heurística a validar com a Venice real).

**CookieControls:** preferência de cookies de terceiros (desligada por padrão) nas Configurações, aplicada na criação da WebView, inclusive nos workers.

**ContextWorkspace:** a prévia permite editar o Markdown antes de copiar, exportar, compartilhar ou salvar.

**Fallback multi-processo (parcial):** `WorkerProcessSlot` define o pool finito de workers e `MultboxApplication` aplica `WebView.setDataDirectorySuffix()` apenas em processos worker, antes de qualquer uso de WebView; os 4 workers estão declarados no manifesto e são acionados pelo dashboard quando o provedor WebView não oferece MULTI_PROFILE.

**Pendências de implementação:** validar na fase final todo o fallback multi-processo (nenhum requisito de código independente restante nesse item); completar requisitos de código independentes ainda pendentes. **Pendências da validação final:** prova real de isolamento entre Boxes; inspeção e ajuste do DOM Venice; validação do login Google; revisão final dos fluxos de recuperação.

**Próxima etapa:** concluir os itens de implementação ainda pendentes no Roadmap. A Fase 11 (testes, build e APK) só será executada depois da conclusão de toda a implementação. A Fase 12 permanece expansão futura após estabilização do MVP.

**Restrições de execução:** não executar testes, builds ou validações antecipadamente. O PROMPT MESTRE 3.0 (instrução atual do usuário, hierarquia superior a este README) exige ZIP completo sequencial `MULTBOX_CHECKPOINT_NNN.zip` após cada submódulo; esta restrição antiga foi substituída.
Consulte `CHANGELOG.md` e `RESUME_SESSION.md` para o histórico e o estado de retomada.
