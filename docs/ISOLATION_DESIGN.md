# Desenho de isolamento de perfil

## Descoberta que altera a estratégia

Além de `WebView.setDataDirectorySuffix()`, existe uma API oficial mais diretamente alinhada ao produto: AndroidX WebKit Multi-Profile.

- `WebViewFeature.MULTI_PROFILE` permite consultar em runtime se o WebView instalado suporta perfis múltiplos.
- `ProfileStore.getInstance().getOrCreateProfile(name)` cria ou recupera um perfil nomeado.
- `WebViewCompat.setProfile(webView, profileName)` associa uma WebView ao perfil.
- `Profile` expõe recursos associados ao perfil, incluindo CookieManager, WebStorage, permissões de geolocalização e ServiceWorkerController.
- A API foi adicionada em AndroidX WebKit 1.9.0, mas o suporte efetivo depende do provedor Android System WebView instalado; não basta verificar somente a versão do Android.
- `setProfile` deve ocorrer antes de qualquer outra operação na WebView, exceto anexá-la à hierarquia de views. Não navegar, executar JavaScript ou configurar outras propriedades antes de associar o perfil.

## Estratégia preferencial

1. Consultar `WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)`.
2. Se disponível, manter o processo principal e criar um perfil persistente por Box usando identificador estável, não o nome exibido.
3. Criar/recuperar o perfil por `ProfileStore`.
4. Criar uma WebView nova e associar o perfil imediatamente com `WebViewCompat.setProfile`.
5. Só depois configurar clients, settings e navegação.
6. Obter dados de cookies e armazenamento através dos objetos do Profile quando aplicável.
7. Ao excluir uma Box, destruir todas as WebViews associadas antes de solicitar a exclusão do perfil. A API pode executar parte da limpeza de forma assíncrona; não prometer apagamento físico imediato.

## Fallback

Se o provedor WebView não oferecer MULTI_PROFILE, a aplicação não deve cair silenciosamente para WebViews comuns compartilhando o perfil Default. Deve sinalizar a indisponibilidade e usar uma estratégia de processos separados com `WebView.setDataDirectorySuffix()`, ou desabilitar a criação de novas Boxes isoladas até que o fallback esteja disponível.

O fallback de processos é mais complexo: o sufixo é único por processo, precisa ser definido antes de inicializar `android.webkit`, e exige um pool finito de workers. A implementação desse fallback será feita somente se a compatibilidade observada exigir.

## Política de cookies e compatibilidade

O configurador de compatibilidade usa `WebViewCompat.getProfile(webView).getCookieManager()` para aplicar a política ao perfil da Box, evitando o CookieManager global do perfil Default. Cookies próprios são aceitos; cookies de terceiros ficam bloqueados por padrão. A política pode ser ampliada futuramente por preferência explícita, sem alterar o isolamento entre perfis.

Configurações padrão: JavaScript e DOM Storage habilitados para compatibilidade de aplicações web; acesso a arquivos/conteúdo local bloqueado; mixed content bloqueado; Safe Browsing habilitado; pop-ups automáticos desabilitados; reprodução de mídia exige gesto do usuário.

## Acesso e limpeza por perfil

Operações destrutivas de Box (exclusão, redefinição e desconexão) exigem que o estado persistido não seja `ACTIVE`. A redefinição do novo perfil é preparada antes da limpeza; se a Box ainda estiver ativa, a operação retorna erro antes de apagar o perfil antigo. A exclusão também recusa remover metadados enquanto a Box estiver ativa. O chamador deve fechar a Box e repetir a ação.

`BoxProfileStorageAccess` obtém CookieManager, WebStorage e ServiceWorkerController a partir de `WebViewCompat.getProfile(webView)`, evitando os controladores globais do perfil Default. A limpeza parcial da WebView ativa remove cookies, WebStorage e HTTP cache do perfil associado. A API não oferece um comando direto para apagar Cache Storage de todos os Service Workers; a exclusão completa de um perfil inativo usa `ProfileStore.deleteProfile()`, que agenda a remoção de todos os dados do perfil de forma assíncrona. A limpeza considera o retorno de `ProfileStore.deleteProfile()` como aceite lógico da exclusão; não exige que todos os arquivos desapareçam do disco imediatamente.

Cada Box mantém `profileGeneration`. O nome do perfil deriva do ID imutável e da geração. Uma futura ação de redefinição poderá avançar a geração para abrir um perfil vazio sem reutilizar os dados antigos; a remoção física da geração anterior continuará sujeita às regras de liberação do ProfileStore.

## Comportamento quando Multi-Profile não está disponível

O dashboard consulta a capacidade do provedor WebView instalado e apresenta pacote/versão quando `MULTI_PROFILE` não está disponível. Nesse estado, Abrir lança a Box em um worker isolado (até 4 Boxes), conforme as seções do fallback multi-processo abaixo. O app nunca cria uma WebView no perfil Default compartilhado no processo principal, evitando que duas Boxes compartilhem cookies ou armazenamento por acidente. Atualizar o Android System WebView/provedor e reabrir o app permite reavaliar a capacidade.

## Fallback por processo: sufixo de dados (parcial)

Implementado:
- `core/isolation/WorkerProcessSlot`: pool finito (`MAX_SLOTS = 4`). Cada slot tem nome de processo `:multbox_worker_N` e sufixo `multbox_worker_N`, sem compartilhamento entre slots; nomes não canônicos (`01`, `+1`) são rejeitados.
- `platform/webview/WebViewDataDirectoryConfigurator`: chama `WebView.setDataDirectorySuffix()` somente quando o processo atual é um worker declarado. O processo principal não recebe sufixo e continua usando Multi-Profile.
- `MultboxApplication.onCreate()` executa a configuração antes de qualquer componente poder inicializar `android.webkit`. Se o sufixo falhar (`IllegalStateException`/`IllegalArgumentException`), o resultado é `Failed` e `isSafeForWebView()` retorna `false`; o processo não deve criar WebViews.

Workers e alocação (implementados):
- Manifesto: `IsolatedBoxActivity0..3`, cada uma com `android:process=":multbox_worker_N"`, `taskAffinity` próprio e `launchMode="singleTask"`.
- `IsolatedBoxActivity` só cria a WebView se o processo corresponde ao slot esperado e o sufixo foi aplicado (`Configured`); carrega somente HTTPS sem credenciais, cancela erros SSL, não concede permissões web, descarrega cookies no `onPause` e, ao finalizar, encerra o processo para liberar o diretório.
- `WorkerSlotAllocator`: o diretório de dados pertence ao slot, não à Box; portanto o vínculo Box→slot é **permanente** (persistido em SharedPreferences, apenas no processo principal). Com 4 slots, no máximo 4 Boxes usam o fallback; a quinta recebe `PoolExhausted`. Não há reaproveitamento de slot entre Boxes.
- `release(boxId)` marca o slot como sujo; ele só volta ao pool após `confirmWiped(slot)`, evitando que outra Box herde cookies/armazenamento.
- A redefinição de geração do perfil não existe no fallback: depende de apagar o diretório do slot.

Integração (implementada):
- Sem MULTI_PROFILE, o dashboard deixa de bloquear Abrir: usa `IsolatedBoxLauncher` com a URL inicial da Box (ou do provedor). Sem slot livre, mostra "Limite de Boxes isoladas atingido". A rota `box/{id}` (Compose, Multi-Profile) continua bloqueada nesse cenário; o perfil Default nunca é usado.
- `IsolatedSlotDataCleaner` substitui o cleaner Multi-Profile quando a capacidade falta. Redefinir e desconectar apagam os dados do slot mantendo o vínculo; excluir a Box chama `releaseSlot`, que libera o slot só após apagar os dados.
- Os dados são localizados por nome (`<sufixo>` ou `*_<sufixo>`) sob dados/cache/code_cache do app, profundidade máxima 3, sem seguir links simbólicos. Suposição: o layout exato dos diretórios do Chromium varia por versão; a remoção efetiva deve ser conferida na validação final. Se o worker do slot estiver em execução, a limpeza é recusada; se a remoção falhar, o slot permanece reservado.
- Caso limite não tratado: se o provedor passar a oferecer MULTI_PROFILE depois de existirem Boxes vinculadas a slots, os dados antigos do slot não são migrados nem apagados automaticamente.

IPC de snapshots (implementado):
- `IsolatedSessionService` (processo principal, `exported=false`) expõe um Binder com uma transação one-way. O worker (`IsolatedSessionClient`) envia boxId, URL, título e rolagem ao terminar páginas e em `onPause`.
- O serviço mapeia o pid do chamador (`Binder.getCallingPid()`) ao nome do processo e, portanto, ao slot; `IsolatedSnapshotValidator` só aceita o payload se esse slot for o vinculado à Box, a URL for HTTPS sem credenciais (≤4096), o título for truncado (≤512) e a rolagem estiver em faixa válida. O processo principal grava via `SessionManager` (debounce e mutex por Box).
- Ao reabrir, o dashboard lê o snapshot e passa URL e rolagem ao worker, que restaura a rolagem na primeira página carregada.
- Suposições: a rolagem é restaurada após `onPageFinished` (pode divergir em páginas dinâmicas); o `runningAppProcesses` do Android pode omitir o chamador, caso em que o snapshot é descartado.

Downloads, permissões e arquivos no worker (implementado, `IsolatedBoxWebFeatures`):
- Não exigem IPC: tudo ocorre no worker, e os cookies não saem do processo (o download usa o `CookieManager` do processo, que pertence ao diretório do slot; `WebDownloadClient` é reutilizado).
- Download: somente HTTPS sem credenciais, confirmação em diálogo, destino escolhido via SAF (`ACTION_CREATE_DOCUMENT`), referer só da mesma origem.
- Câmera, microfone e localização: concedidos apenas à origem HTTPS exibida, após diálogo e permissão de runtime do Android; qualquer outra origem é negada. A localização não é lembrada pela WebView (`retain = false`).
- Seletor de arquivos: aberto só quando a página o solicita; callback cancelado ao fechar a Box ou ao iniciar outro.
- Limitação: os diálogos são nativos simples (sem o estilo Compose do modo principal).

Captura de contexto no worker (implementado, `IsolatedContextCapture`):
- Só ocorre ao tocar em "Gerar contexto" na barra do worker. Reutiliza o extrator Venice, o validador, a captura bruta e o `ContextEngine`; o Markdown é composto no worker com metadados mínimos (nome da Box) e nada é salvo automaticamente.
- O usuário revê a prévia (truncada a 30.000 caracteres na tela; o texto completo é usado nas ações) e escolhe Copiar, Compartilhar ou Salvar .md (SAF).
- A inspeção do DOM real da Venice continua pendente de validação; o probe de DOM (diagnóstico) não está exposto no worker.

Identidade de conta e autenticação Google no worker (implementado):
- A associação de conta por Box e o estado de sessão (manual) ficam no dashboard, no processo principal, e valem para qualquer modo de isolamento; o worker não os duplica.
- Em rotas Google de login incorporado, o worker mostra o mesmo aviso (`GoogleSignInCompatibility.USER_GUIDANCE`) sem bypass, com "Continuar na Box" ou "Abrir externamente" (a sessão pode não voltar para a Box).
- URLs HTTP e outros esquemas nunca carregam na Box; esquemas permitidos só abrem externamente (`ExternalNavigationHandler`) após gesto direto do usuário.
- Desconectar conta apaga os dados do slot (cleaner de fallback); a Box não pode estar aberta.

Histórico de contexto via IPC (implementado):
- "Salvar no histórico" envia Markdown, URL, título e nome do projeto (nome da Box) ao `IsolatedSessionService` (transação one-way). O serviço valida slot do chamador == slot da Box, URL HTTPS segura e tamanho ≤ 250.000 caracteres (limite seguro do buffer do Binder), grava com `ContextVersionManager.saveImported` e indexa os links com `ProjectMemoryManager.addReferences`, como na importação do processo principal.
- Limitações: documentos maiores só podem ser salvos como arquivo; o envio é one-way, então o worker informa o envio e não a confirmação de gravação; objetivo, regras e decisões de ProjectMemory só são editáveis na UI principal, onde o histórico salvo aparece.

Nenhum requisito de código independente permanece pendente no fallback multi-processo; restam a validação prática e os pontos de suposição listados no TEST_PLAN.

## Limites ainda não comprovados

A documentação do AndroidX afirma que cada Profile mantém seus próprios dados e cita cookies como exemplo; ela fornece interfaces por perfil para armazenamento web e Service Workers. Ainda precisamos comprovar no conjunto de versões de WebView alvo o isolamento de:
- Cookies e sessão de autenticação.
- Local Storage.
- IndexedDB.
- Cache Storage e Service Workers.
- Permissões por origem.
- Persistência após encerrar e recriar a WebView.
- Limpeza de um perfil sem afetar outro.

Não declarar que todos esses itens estão isolados até a validação final.

## Código-fonte de referência

A primeira implementação de referência está em:
`poc/src/main/java/com/kyra2214/multbox/poc/WebViewProfileFactory.kt`

Ela consulta a feature, recupera um perfil estável por Box e associa a WebView antes da navegação. É um componente de prova de conceito, ainda não integrado a um projeto Gradle.

## Fontes oficiais

- WebViewCompat: https://developer.android.com/reference/androidx/webkit/WebViewCompat
- ProfileStore: https://developer.android.com/reference/androidx/webkit/ProfileStore
- Profile: https://developer.android.com/reference/androidx/webkit/Profile
- WebViewFeature: https://developer.android.com/reference/androidx/webkit/WebViewFeature
- AndroidX WebKit release notes: https://developer.android.com/jetpack/androidx/releases/webkit

## Estado

Implementação inicial de referência criada. Integração com Gradle e validação de isolamento permanecem pendentes. Nenhum teste ou build foi executado.
