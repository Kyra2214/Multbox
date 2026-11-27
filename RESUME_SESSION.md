# RESUME_SESSION

## Estado geral
- Repositório: https://github.com/Kyra2214/Multbox
- Branch: main
- Último commit: 810fef4718005d1ea127a1d352ca013ede566061
- Progresso estimado: 56%
- ZIP: o PROMPT MESTRE 3.0 (instrução atual) exige ZIP completo sequencial após cada submódulo: MULTBOX_CHECKPOINT_NNN.zip. Último: MULTBOX_CHECKPOINT_017.zip.
- Testes/builds/validações: não executados; ficam para a fase final.

## Implementado
- Fundação Android Kotlin/Compose, Room, BoxManager, CRUD, clonagem segura.
- BrowserEngine, navegação, permissões, tratamento TLS, navegação externa e downloads HTTPS confirmados pelo usuário com destino SAF e cookies do perfil.
- AndroidX WebKit Multi-Profile por Box, identidade estável de perfil e geração, limpeza seletiva respeitando a exclusão assíncrona documentada e o retorno booleano de aceitação.
- Ações destrutivas: excluir, redefinir e desconectar recusam perfil ACTIVE; a redefinição é preparada antes de remover os dados antigos.
- Capability guard no dashboard e no workspace: identifica o provedor WebView, informa pacote/versão e bloqueia abertura quando MULTI_PROFILE não existe, inclusive em rota restaurada, sem cair no perfil Default.
- SessionManager com debounce e serialização por Box de gravações/exclusões de snapshots, seleção persistente, suspensão/retomada e gestão dinâmica de recursos.
- ProviderRegistry, VeniceAdapter e GenericWebAdapter.
- IdentityManager com associação de conta por Box, login manual e detecção ampliada de rotas Google incorporadas (sem bypass).
- Venice DOM probe, extrator heurístico, validação de completude e fallback bruto; mensagens repetidas são preservadas para não truncar turnos legítimos.
- ContextEngine, captura manual sob demanda, prévia e composição Markdown.
- Importação/exportação/compartilhamento/versionamento, ProjectMemory e ProjectReferences.
- DatabaseHealthMonitor, exportação diagnóstica e restauração explícita com rollback.
- Documentação de arquitetura, isolamento, downloads, segurança, contexto, Venice, memória e recuperação.

## Último submódulo: edição de contexto (ContextWorkspace)
- `BoxBrowserScreen`: estados `isEditingContext`/`contextEditDraft`; auditoria do item 4 concluída (sem outro requisito de código independente). Restam a Fase 11 e provas práticas; ver docs/TEST_PLAN.md.

## Submódulo anterior: CookieControls
- `AppPreferences.thirdPartyCookiesEnabled`, seção Cookies em `SettingsScreen`, `BoxWebViewHost(thirdPartyCookiesEnabled)`, extra `EXTRA_THIRD_PARTY_COOKIES` no worker. Validação final: confirmar efeito em login de terceiros.

## Submódulo anterior: SessionExpiry
- `core/identity/SessionExpiryDetector` + diálogo em `BoxBrowserScreen` (param `identityManager`, passado pela `MainActivity`). Heurística por URL; confirmação do usuário; pendência de validação: ajustar com rotas reais da Venice.

## Submódulo anterior: Settings (AppShell) + PreferencesStore + PrivacyDashboard
- `ui/settings/SettingsScreen`, `core/settings/*`, `core/privacy/LocalDataSummary`, `data/repository/RoomLocalDataSummaryReader`, `platform/system/StorageUsageReader` (+`ShareExportCache`); rota `settings` em `MainActivity`; `MultboxTheme(themeMode)`.
- Contagens adicionadas aos DAOs (sem mudança de esquema; versão do banco continua 8).
- Pendência de validação final: compilar; conferir tema aplicado e botão na barra; confirmar que limpar temporários não afeta contextos salvos.

## Submódulo anterior: histórico de contexto via IPC (fallback multi-processo concluído em código)
- Transação `SAVE_CONTEXT` + botão "Salvar no histórico" no worker.

## Submódulo anterior: Google e navegação externa nos workers
- Aviso Google sem bypass; esquemas externos só com gesto. Falta: versionamento/ProjectMemory de contexto via IPC no fallback.

## Submódulo anterior: captura manual de contexto nos workers
- `IsolatedContextCapture` + barra no worker. Falta: versionamento/ProjectMemory via IPC e identidade de conta nos workers.

## Submódulo anterior: downloads, permissões e arquivos nos workers
- `IsolatedBoxWebFeatures` (sem IPC; cookies ficam no processo). Falta: captura de contexto/Venice e identidade de conta nos workers.

## Submódulo anterior: docs/TEST_PLAN.md (criado; validações consolidadas, nada executado)

## Submódulo anterior: IPC de snapshots dos workers
- `IsolatedSessionService/Client`, `IsolatedSnapshotValidator`; restauração de URL e rolagem no relançamento.
- Falta: IPC de downloads, permissões, seletor de arquivos, contexto/Venice e identidade nos workers.

## Submódulo anterior: integração do fallback
- `MainActivity`/`BoxDashboardScreen`: Abrir usa `IsolatedBoxLauncher` sem MULTI_PROFILE; `IsolatedSlotDataCleaner` + `WorkerProcessInspector`; `DeleteBoxUseCase` com callback de liberação de slot.
- Suposição registrada: nomes dos diretórios do Chromium com sufixo localizados por nome (profundidade ≤3); conferir na validação final.
- Falta: IPC para downloads, permissões, arquivos, snapshots, contexto/Venice e identidade nos workers.

## Submódulo anterior: workers e alocação
- Criados `IsolatedBoxActivity0..3` (manifesto), `IsolatedBoxLauncher`, `WorkerSlotAllocator`, `SharedPreferencesWorkerSlotStore`; `WebViewCompatibilityConfigurator.configureForIsolatedProcess`.
- Falta: acionar o launcher pelo dashboard/rota da Box quando `multiProfileSupported` for falso (hoje bloqueia), limpeza do diretório do slot ao excluir Box (`release` + `confirmWiped`), IPC para downloads/permissões/snapshots.
- Suposição registrada: vínculo Box→slot permanente, máximo de 4 Boxes no fallback.

## Submódulo anterior (parcial)
- Fase 4, sufixo de dados: criados `WorkerProcessSlot`, `WebViewDataDirectoryConfigurator`, `MultboxApplication` (registrada no manifesto). Aplica o sufixo só em processos worker.
- Falta: declarar workers `android:process` (slots 0–3) com componente hospedeiro de WebView, IPC serializável, alocação Box→slot, reciclagem de processo, integração no dashboard.

## Pendências de implementação
0. Fallback multi-processo concluído em código; próximo: Fase 4 restante (validar comportamento padrão de armazenamento = validação final) e revisão das fases 0–10 em busca de requisitos de código não atendidos (item 4).
1. Fase 4: prova técnica completa de isolamento; fallback multi-processo/sufixo só deve ser implementado se a compatibilidade observada exigir.
2. Fase 6: integração e tratamento do fluxo de autenticação Google conforme restrições dos provedores.
3. Fases 7–8: inspecionar DOM real da Venice e estabilizar seletores/extrator.
4. Rever implementação e documentação das fases anteriores para localizar requisitos de código ainda não atendidos.
5. Não iniciar Fase 11 até que todos os requisitos de implementação estejam completos.
6. Fase 12 é expansão futura, fora do MVP atual.

## Correção desta continuação
- `WebViewProfileDataCleaner` agora só retorna sucesso se `ProfileStore.deleteProfile()` retornar `true`; `false` não permite apagar os metadados da Box como se a limpeza tivesse ocorrido.

## Implementação desta continuação
- Criados WebDownloadRequest e WebDownloadClient; downloads iniciados pela página exigem confirmação e destino escolhido pelo usuário.
- O download usa cookies do perfil da Box, reconsulta cookies em cada redirecionamento HTTPS, limita saltos, bloqueia credenciais embutidas, restringe referer à mesma origem e sanitiza nomes de arquivo.
- Adicionada documentação docs/DOWNLOADS.md e checklist correspondente à Fase 3.

## Correções desta continuação
- `WebViewProfileDataCleaner` só confirma exclusão quando `ProfileStore.deleteProfile()` retorna `true`.
- `DeleteBoxUseCase`, `ResetBoxStorageUseCase` e `DisconnectAccountUseCase` recusam operar sobre Box ativa antes de iniciar limpeza destrutiva.

## Continuação
- `SessionManager` usa mutex por Box para ordenar saves e deletes; a entrada na Box aguarda saves pendentes antes de restaurar URL/rolagem.
- `docs/ARCHITECTURE.md` foi alinhado à estratégia AndroidX Multi-Profile atual, sem afirmar que processos dedicados já existem.
- `GoogleSignInCompatibility` agora reconhece rotas SignIn, OAuth, GSI, ServiceLogin e AccountChooser no host oficial de contas Google; o app apenas avisa e oferece abertura externa explícita.

## Revisão de código por leitura (continua)
- Feita: IPC, workers, alocador, limpeza de slot, manifesto, código novo. Correções registradas no CHANGELOG. Falta ler: BoxBrowserScreen completo, ContextVersionManager/ContextMarkdownParser/ProjectMemoryManager, repositórios Room, DatabaseRestoreManager/RecoveryArchive, ExternalNavigationHandler, IsolatedContextCapture.

## Bloqueio técnico atual
- Todo o código executável do escopo MVP está escrito. Resta a Fase 11 (compilar, testar, APK), bloqueada por falta de Gradle/Android SDK/rede/aparelho neste ambiente. `docs/INSTALL.md` e `docs/TEST_PLAN.md` estão prontos para execução em ambiente adequado.

## Próximo submódulo
- IMPLEMENTAÇÃO DO ESCOPO MVP CONCLUÍDA EM CÓDIGO (Fases 0–10, exceto provas práticas). Próximo: Fase 11 em ambiente com Gradle/Android SDK/aparelho: compilar, corrigir erros de compilação (nunca compilado), executar docs/TEST_PLAN.md, gerar APK. Fase 12 fora do MVP.
- Continuar item 4: auditar lacunas restantes (ContextWorkspace com edição do documento, SecureLogging/PermissionReview documentados vs. código) e implementar o primeiro requisito de código ausente.
- (Histórico anterior abaixo)
- Fase 4: IPC do fallback para snapshots de sessão e captura de contexto (ver "Último submódulo").
- Depois: criar `docs/TEST_PLAN.md` (consta na estrutura sugerida e ainda não existe) consolidando as validações transferidas para a fase final.
- Continuar a implementação do próximo requisito de código independente do Roadmap. Não executar testes, builds ou validações.

## Limitações
- O ambiente remoto de edição não executa Android WebView ou site Venice.
- Isolamento de cookies, Local Storage, IndexedDB, Cache Storage, Service Workers e permissões ainda precisa de comprovação prática na validação final.
- O extrator Venice ainda não foi comparado com o DOM real.
- Isolamento de perfil não garante cotas adicionais em serviços externos.


## Solicitações recentes implementadas em código (2026-11-27)
- Corrigido o modo de entrada do teclado: `adjustResize` declarado na Activity principal e nas quatro Activities worker, para evitar deslocamento instável da janela ao digitar no WebView.
- Navegador principal: botão `Boxes` abre seletor com as Boxes existentes e permite alternar diretamente para outra sem voltar ao dashboard. A Box atual fica identificada e desabilitada no seletor.
- Não foram executados testes, builds ou validações. O ajuste visual do teclado e a troca entre perfis precisam ser confirmados no aparelho na validação final.

- Integração concluída da alternância rápida no fallback multi-processo: botão "Trocar Box" nas Activities worker, listagem e resolução do destino via Binder autenticado por PID/slot/Box; a Activity em primeiro plano inicia o worker correspondente com URL/rolagem restauradas e só encerra a atual após o startActivity retornar sem erro.

## Interface da Box (2026-11-27)
- Interface simplificada nos dois modos: somente “Trocar Box” no topo; sem barra de endereço, botão Ir, voltar/avançar/atualizar/parar ou faixa de ferramentas do navegador. A página selecionada ocupa o restante da tela.
- Barra de navegação do Android permanece visível. URL inicial e snapshots continuam sendo usados internamente para abrir/restaurar a página.
- Alterações de interface ainda aguardam validação prática no aparelho; nenhum teste/build foi executado.


## Correções solicitadas (2026-11-27, envio e tela branca)
- Venice: Enter não submete o prompt; em textarea/contenteditable mantém a quebra de linha e bloqueia o handler de envio por teclado. O envio fica reservado ao botão Enviar.
- Multi-Profile: recuperação automática do renderizador encerrado, com até duas recriações da WebView e restauração de URL/rolagem; teardown protegido contra destruição duplicada.
- Fallback worker: Activity recria a Box até duas vezes após encerramento do renderizador, preservando URL/rolagem.
- Manifesto: MainActivity e quatro workers em orientação retrato exclusivamente. Orientação horizontal não é suportada por decisão explícita do usuário.
- Não foram executados builds, testes ou validações; confirmação prática fica para a instalação do APK.
