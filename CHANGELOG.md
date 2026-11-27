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

### 2026-11-27 (fundação Android)
- Criado projeto Android Kotlin/Compose com módulo `:app`, manifest, Activity e navegação Compose.
- Configurados AGP 9.5.0, Gradle de referência 9.6.0, Kotlin 2.4.21, compileSdk 37, targetSdk 36 e minSdk 28.
- Centralizadas versões no catálogo `gradle/libs.versions.toml`.
- Integrada a fábrica de WebView com perfis AndroidX Multi-Profile ao módulo Android.
- Criados tema Compose e painel reutilizável de erro; tratamento global permanece em andamento.
- Documentado o toolchain em `docs/BUILD_SETUP.md`. Wrapper binário ainda pendente; nenhum build ou teste executado.

### 2026-11-27 (BoxManager)
- Finalizado o shell Compose com controlador central de erros e Snackbar global.
- Concluída a Fase 1 da fundação Android.
- Criados `BoxLifecycleState` e `BoxProfile` com ID imutável, metadados, transições de estado e operações de renomeação/uso/erro.
- A Fase 2 segue com RoomDatabase e BoxRepository como próximo submódulo.

### 2026-11-27 (persistência Box)
- Adicionado Room 2.8.5 com KSP 2.3.12, entidade Box, DAO, banco versionado e provider singleton.
- Criado contrato `BoxRepository` e implementação `RoomBoxRepository` com Flow e operações CRUD de metadados.
- Centralizadas versões Room/KSP/Coroutines no catálogo Gradle.
- Ajustada combinação AGP/Kotlin para AGP 9.3.1 + Kotlin 2.4.21, dentro da faixa de compatibilidade documentada pelo Kotlin.
- Criado diretório de exportação de schemas Room; nenhum build/teste foi executado.

### 2026-11-27 (BoxDashboard)
- Criada tela Compose `BoxDashboardScreen` para observar e apresentar Boxes persistidas pelo Room.
- Conectado o shell principal ao `RoomBoxRepository` e ao estado global de erros.
- A tela exibe estado vazio e cartões com nome, estado e site inicial; ações CRUD permanecem no próximo submódulo.

### 2026-11-27 (Box CRUD)
- Implementados casos de uso de criação, renomeação e seleção de Boxes.
- Implementada exclusão com confirmação explícita, limpeza do perfil AndroidX quando disponível e preservação dos metadados quando a limpeza falha.
- Adicionado `BoxWebProfileIdentity` para compartilhar o identificador estável entre criação e exclusão de perfil.
- A seleção atual permanece em memória; persistência será tratada no ciclo de sessão.
- Nenhuma validação, build ou teste foi executado.

### 2026-11-27 (clonagem segura)
- Implementado `CloneBoxUseCase` e ação Clonar no dashboard.
- A clonagem gera novo ID/perfil e copia somente nome derivado, ícone e URL inicial; não copia cookies, logins, tokens ou armazenamento web.
- Fase 2 do BoxManager concluída; próximo bloco do roadmap: BrowserEngine.

### 2026-11-27 (BrowserEngine inicial)
- Integrado Android WebView ao workspace individual da Box usando o perfil AndroidX Multi-Profile.
- Criadas rotas de navegação para abrir uma Box a partir do dashboard.
- Configurados JavaScript e DOM Storage, bloqueio de acesso a arquivos/conteúdo local e mixed content.
- Erros SSL cancelam a navegação; falhas de carregamento e encerramento do renderer são reportadas.
- A WebView é encerrada ao sair do workspace; barra de endereço e controles permanecem no próximo submódulo.
- Não foram executados builds ou testes.

### 2026-11-27 (controles do navegador)
- Criado `BrowserController` com estado de URL, título, carregamento, progresso e histórico.
- Adicionada barra de endereço com normalização HTTP/HTTPS e controles Voltar, Avançar, Atualizar e Parar.
- Ligados os callbacks da WebView ao controlador de navegação.
- O tratamento refinado de estados e falhas continua no próximo submódulo.

### 2026-11-27 (estados e falhas de navegação)
- Ampliado BrowserController com estado tipado de falha, URL, título, progresso e histórico.
- Trataram-se erros de carregamento principal, respostas HTTP 4xx/5xx, erros SSL e encerramento do renderer.
- Certificados inválidos são sempre recusados; nenhuma opção de ignorar SSL foi criada.
- A UI apresenta erro no workspace e no canal global de Snackbar.

### 2026-11-27 (permissões web)
- Implementados pedidos de câmera e microfone com consentimento do usuário e permissões Android runtime.
- Implementado consentimento para geolocalização com permissões aproximada/precisa.
- Implementado seletor de arquivos com confirmação explícita e Activity Result API.
- Pedidos não suportados são negados por padrão; callbacks pendentes são recusados ao encerrar o workspace.
- Nenhum build/teste foi executado.

### 2026-11-27 (navegação externa)
- Criado `ExternalNavigationHandler` para URLs HTTP/HTTPS e esquemas externos permitidos (mailto, tel, sms, geo, market e intent).
- Removidos component/package explícitos de Intent URI e validado fallback HTTP/HTTPS.
- Links externos originados em páginas exigem gesto do usuário e são restritos ao frame principal.
- Adicionado comando manual Abrir externo para entregar a página atual ao navegador do sistema.

### 2026-11-27 (compatibilidade de sites)
- Criado `WebViewCompatibilityConfigurator` com política de JavaScript, DOM Storage, Safe Browsing, mixed content, pop-ups, mídia, zoom e cache.
- Política de cookies aplicada pelo CookieManager do perfil AndroidX, sem usar o CookieManager global Default; cookies de terceiros bloqueados por padrão.
- Atualizado o desenho de isolamento com a política de compatibilidade por perfil.
- Fase 3 concluída; a Fase 4 começa com armazenamento e isolamento real.

### 2026-11-27 (ProfileStorage e isolamento)
- Implementado perfil AndroidX nomeado e estável por Box, com geração persistida para permitir redefinição sem reutilizar o perfil anterior.
- Criada migração Room 1→2 não destrutiva para `profileGeneration`.
- Criado `BoxProfileStorageAccess` para CookieManager, WebStorage e ServiceWorkerController específicos do perfil, além de limpeza de cookies/WebStorage/cache da WebView ativa.
- Criado `WebViewProfileDataCleaner` para exclusão completa do perfil inativo por geração; falhas preservam os metadados.
- Criado leitor de capacidade runtime do provedor WebView. Fallback por processos permanece pendente caso MULTI_PROFILE não esteja disponível.
- Isolamento ainda não foi validado; testes ficam para a fase final.

### 2026-11-27 (limpeza seletiva de perfil)
- Adicionado `ResetBoxStorageUseCase`: exige confirmação, remove o perfil antigo e incrementa a geração para criar uma sessão limpa, preservando nome e configuração da Box.
- Adicionada ação Limpar dados no dashboard, separada da exclusão da Box.
- Registrada a decisão de não usar o perfil Default como fallback caso MULTI_PROFILE esteja ausente.
- Provas práticas de isolamento e compatibilidade de provedores permanecem na validação final.

### 2026-11-27 (SessionManager)
- Criados BoxSessionSnapshot, SessionDao, AppStateDao, SessionRepository e RoomSessionRepository.
- Banco Room atualizado para versão 3 com migração não destrutiva para snapshots e estado da aplicação.
- SessionManager salva URL, título e rolagem com debounce; BrowserWorkspace restaura o snapshot ao reabrir a Box.
- SelectedBoxStore persiste e restaura a Box selecionada entre reinicializações.
- Exclusão e redefinição de dados removem o snapshot associado.
- Suspensão/retomada e gestão de RAM permanecem no próximo submódulo; nenhum build/teste executado.

### 2026-11-27 (suspensão e retomada)
- Criados BoxResourceManager (slot ativo inicial = 1) e BoxLifecycleManager.
- A Box passa para ACTIVE ao abrir e SUSPENDED ao sair ou quando o app vai para segundo plano.
- A WebView é destruída ao suspender e recriada ao retornar, reutilizando o mesmo perfil AndroidX e o snapshot salvo.
- Adicionada recuperação de estados ACTIVE obsoletos após reinício do processo.
- Monitoramento de RAM e ajuste dinâmico do limite permanecem pendentes.

### 2026-11-27 (ResourceManager)
- Criado MemoryMonitor para memória total/disponível do sistema e heap do processo.
- Criada BoxResourcePolicy: limite 1 por padrão; permite até 2 Boxes ativas somente com folga de memória e heap.
- BoxResourceManager agora ajusta slots dinamicamente e suspende Boxes excedentes.
- BrowserScreen reage a ON_STOP/ON_START, destrói e recria WebView, restaura snapshot e atualiza limite conforme memória.
- Fase 5 de persistência e Multi-Box concluída.

### 2026-11-27 (IdentityManager)
- Criados AccountAssociation, RoomAccountAssociationRepository e IdentityManager, com associação por Box e provedor.
- Adicionada UI para informar e-mail/apelido, método de autenticação e estado conectado confirmado manualmente.
- Implementado DisconnectAccountUseCase: limpeza do perfil da Box, incremento de geração e remoção da associação.
- Limpeza geral de dados marca associações como desconectadas; exclusão da Box remove as associações persistidas.
- Criado aviso de compatibilidade Google e opção explícita de abertura externa; nenhuma tentativa de contornar bloqueios de WebView.
- Testes reais de Google e isolamento entre contas permanecem na validação final.

### 2026-11-27 (ProviderRegistry e Venice)
- Criados ProviderDefinition, WebProviderAdapter, ProviderRegistry, VeniceAdapter e GenericWebAdapter.
- Adicionada seleção do provedor inicial no diálogo de criação de Box; Venice é o padrão e o navegador genérico também está disponível.
- Persistido providerKey em BoxProfile/BoxEntity com migração Room 4→5.
- Clonagem preserva o provedor; associação de conta e desconexão usam o providerKey da Box.
- Criada documentação docs/PROVIDER_VENICE.md. Extração de conversas permanece em fases futuras.

### 2026-11-27 (Venice DOM probe)
- Criado VeniceDomProbe, com relatório apenas de metadados da estrutura da página, sem retornar texto das conversas, campos de formulário, cookies ou tokens.
- Adicionada ação Inspecionar DOM no workspace Venice para exibir o resultado do probe.
- Os seletores reais de mensagens e agrupamento de conversas não foram presumidos; inspeção em execução permanece pendente para a validação final.

### 2026-11-27 (ContextEngine)
- Criado ContextEngine com modelo NormalizedMessage/ConversationSnapshot, validação, ordenação e composição Markdown.
- Criado RawPageCaptureScript, acionado somente pelo botão Gerar Contexto .MD; converte headings, parágrafos, links, código, listas, tabelas e citações quando acessíveis.
- Captura exclui campos editáveis e controles de formulário; o texto da página não é coletado automaticamente.
- Criado ContextMetadataDialog para objetivo, instruções, decisões, progresso, pendências, problemas, tentativas, próxima tarefa e incertezas.
- Adicionada pré-visualização selecionável com avisos explícitos de captura bruta e papéis não identificados.
- Extração estruturada por papel e seletores Venice permanece pendente até inspeção real do DOM.

### 2026-11-27 (importação e exportação de contexto)
- Criados ContextDocumentEntity/DAO/Repository e migração Room 5→6 para histórico versionado por Box/projeto.
- ContextVersionManager cria novas versões sem sobrescrever documentos anteriores.
- Prévia de contexto agora permite copiar, salvar .md via Document Picker e compartilhar arquivo por FileProvider.
- Adicionada importação de arquivos Markdown/texto e texto colado, sempre com prévia e confirmação antes de salvar.
- Criado histórico por Box para abrir versões anteriores.
- Criadas docs/CONTEXT_FORMAT.md e atualização de SECURITY_AND_PRIVACY.md.

### 2026-11-27 (segurança e robustez)
- WebView bloqueia mixed content, file/content access, file-to-file e universal file access; popups e múltiplas janelas desativados; Safe Browsing habilitado em Android suportado.
- TLS errors são cancelados e navegação externa restringe Intent ACTION_VIEW e esquemas permitidos.
- WebView profile cleanup confirma remoção no ProfileStore e retorna falhas explícitas.
- SessionManager e BoxLifecycleManager isolam falhas de persistência sem cancelar escopos compartilhados.
- Criado DatabaseHealthMonitor com PRAGMA integrity_check; banco corrompido/indisponível não é apagado ou recriado automaticamente.
- Criados docs/DATA_INVENTORY.md e docs/RECOVERY.md; SECURITY_AND_PRIVACY.md atualizado.
- Recuperação/restauração efetiva de banco corrompido continua pendente e registrada.

### 2026-11-27 (diagnóstico do banco)
- Criado DatabaseRecoveryArchive para exportar banco SQLite e sidecars presentes em ZIP.
- A exportação é iniciada pelo usuário na tela de recuperação; o Room é fechado antes da cópia e o banco original não é apagado ou substituído.
- O ZIP é diagnóstico, não reparo. Restauração/reparo de banco corrompido permanece pendente.

### 2026-11-27 (restauração explícita de banco)
- Criado DatabaseRestoreManager: aceita somente entradas ZIP conhecidas, rejeita duplicatas e caminhos inesperados, limita arquivo a 150 MB e valida cabeçalho SQLite.
- O banco atual e sidecars são copiados para backup persistente antes da substituição.
- O candidato é aberto pelo Room e verificado; em falha, os arquivos anteriores são restaurados.
- Adicionada confirmação explícita na tela de recuperação e reinício da Activity após restauração bem-sucedida.
- Não existe reparo automático de banco corrompido; é necessário um backup válido.

### 2026-11-27 (extração Venice)
- Criado VeniceConversationExtractor com descoberta heurística por data-testid, data-message-id e classes de mensagem.
- Criado parser para ConversationSnapshot/NormalizedMessage e ConversationExtractionValidator para detectar ausência de papéis, baixa contagem e mensagens ambíguas.
- Gerar Contexto tenta extração estruturada somente após toque; se incompleta, usa captura Markdown bruta e inclui avisos no documento.
- A extração estruturada não foi validada contra o DOM real da Venice; inspeção em execução permanece pendente.

### 2026-11-27 (ProjectMemory)
- Criados ProjectMemory e ProjectReference, DAO/Repository Room e migração 6→7.
- Context Metadata carrega regras, objetivo, decisões, progresso, pendências, problemas e próxima tarefa do projeto ativo.
- Metadados confirmados são persistidos por projeto; links Markdown são indexados em referências com deduplicação por URL.
- Importação confirmada restaura memória do projeto a partir das seções conhecidas do Markdown.
- Adicionada tela de referências para abrir e remover links associados ao projeto.
- Criado docs/PROJECT_MEMORY.md.

### 2026-11-27 (proteção de capacidade Multi-Profile)
- O dashboard consulta a capacidade real do provedor Android System WebView instalado e apresenta pacote/versão quando MULTI_PROFILE não está disponível.
- A ação Abrir fica desabilitada sem Multi-Profile, impedindo fallback silencioso ao perfil Default compartilhado.
- Atualizada a documentação de isolamento. O fallback multi-processo continua pendente e não foi presumido necessário.
- Nenhum teste, build ou validação foi executado.

### 2026-11-27 (proteção de entrada direta na Box)
- Adicionada segunda barreira no próprio workspace: rotas restauradas ou entradas diretas também verificam MULTI_PROFILE antes de compor o navegador.
- Sem suporte, a Box apresenta diagnóstico do provedor e não instancia WebView no perfil compartilhado.
- Nenhum teste, build ou validação foi executado.

### 2026-11-27 (ciclo de vida do WebView)
- BoxWebViewHost agora propaga CancellationException em vez de tratá-la como falha de criação.
- Se a configuração da WebView falhar ou a composição for cancelada durante a inicialização, a instância parcialmente criada é parada e destruída para evitar vazamento de renderer/perfil.
- Nenhum teste, build ou validação foi executado.

### 2026-11-27 (limpeza assíncrona de perfil)
- WebViewProfileDataCleaner passou a respeitar o contrato de ProfileStore.deleteProfile(): o retorno indica aceite lógico da exclusão, enquanto parte dos dados pode ser removida do disco assincronamente.
- Removida a verificação imediata de ausência do nome no inventário, que poderia reportar falha por exigir limpeza física instantânea.

### 2026-11-27 (integridade da extração Venice)
- Removida a deduplicação por papel+texto do extrator: mensagens idênticas podem ser turnos legítimos e não devem desaparecer do contexto.
- Mantido somente o filtro de candidatos aninhados para evitar serializar o mesmo nó estrutural mais de uma vez.
- Corrigido docs/PROVIDER_VENICE.md, que ainda descrevia a extração como não implementada.
- A compatibilidade dos seletores com o DOM real continua pendente; nenhum teste ou build foi executado.

### 2026-11-27 (consistência na exclusão de perfil)
- Corrigido o cleaner para respeitar o booleano retornado por ProfileStore.deleteProfile().
- Se o provedor não aceitar a exclusão, a operação retorna falha e os metadados da Box não são removidos como se a limpeza tivesse sido concluída.
- Atualizada a documentação de isolamento. Nenhum teste, build ou validação foi executado.

### 2026-11-27 (proteção do ciclo de vida em ações destrutivas)
- Exclusão de Box agora recusa operar quando o perfil ainda está ACTIVE.
- Redefinição e desconexão preparam a nova geração antes da limpeza e recusam Boxes ativas, evitando apagar o perfil e falhar depois por estado inválido.
- Documentada a exigência de fechar a Box antes de excluir, redefinir ou desconectar.
- Nenhum teste, build ou validação foi executado.

### 2026-11-27 (downloads HTTPS por Box)
- Implementado listener de downloads no WebViewHost e confirmação explícita antes de iniciar a transferência.
- O usuário escolhe o destino via Storage Access Framework; não há gravação silenciosa em pasta pública.
- Cookies são consultados no Profile da Box para cada URL HTTPS, com redirecionamentos manuais limitados e sem encaminhar Cookie cegamente entre hosts.
- URLs com credenciais embutidas e destinos HTTP são bloqueados; referer fica limitado à mesma origem HTTPS, incluindo porta, e não carrega credenciais da URL.
- Nome sugerido do arquivo é sanitizado para remover separadores e nomes de caminho inválidos.
- Documentado o fluxo e as limitações em docs/DOWNLOADS.md. Sem testes/builds nesta etapa.

### 2026-11-27 (compatibilidade de autenticação Google)
- Ampliada a detecção de rotas Google incorporadas para incluir SignIn, OAuth, GSI, ServiceLogin e AccountChooser no host accounts.google.com.
- Mantido o aviso sem tentativa de contornar restrições do Google e a opção explícita de abrir externamente.
- Atualizadas as notas de segurança e do provedor Venice. Nenhum teste/build foi executado.

### 2026-11-27 (consistência de snapshots de sessão)
- SessionManager agora serializa gravações e exclusões de snapshot por Box usando o mesmo mutex.
- Uma gravação antiga em andamento não pode terminar depois da exclusão e recriar um snapshot obsoleto.
- Atualizada a arquitetura para refletir AndroidX WebKit Multi-Profile no processo principal; o fallback por sufixo/processos continua futuro e condicionado à necessidade comprovada.
- Nenhum teste, build ou validação foi executado.

### 2026-11-27 (ordem de restauração de sessão)
- A entrada na Box aguarda a conclusão do snapshot pendente antes de ler o estado persistido, evitando restaurar URL/rolagem anteriores enquanto o salvamento do fechamento ainda está em andamento.
- Nenhum teste ou build foi executado.
