# Limitações técnicas do Android WebView

## Escopo

Este documento registra restrições conhecidas que afetam o requisito central do Multbox: cada Box deve manter dados web separados. Ele não declara isolamento comprovado; a comprovação permanece na lista de validação final.

## API AndroidX WebKit Multi-Profile

AndroidX WebKit oferece uma API Multi-Profile desde a versão 1.9.0. Ela permite associar WebViews a perfis nomeados distintos no mesmo processo, desde que o provedor WebView instalado suporte `WebViewFeature.MULTI_PROFILE`. `ProfileStore` cria/recupera e exclui perfis; `WebViewCompat.setProfile()` deve ser chamado antes de qualquer operação na WebView, exceto anexá-la à hierarquia de views. Os perfis expõem CookieManager, WebStorage, permissões de geolocalização e ServiceWorkerController específicos.

O suporte é uma capacidade do provedor WebView e deve ser consultado em runtime. Não presumir suporte somente pela versão Android. A API será a primeira opção do Multbox; a cobertura de IndexedDB, Cache Storage, Service Workers, permissões e persistência precisa ser validada em dispositivos alvo.

## Diretório de dados é por processo

A API oficial `WebView.setDataDirectorySuffix(String)`:
- Está disponível desde Android API 28.
- Define o diretório de dados e cache do WebView para o processo atual.
- Deve ser chamada antes de criar qualquer WebView e antes de chamar outros métodos do pacote `android.webkit`.
- Permite apenas um processo por diretório.
- Exige sufixo distinto para cada processo que utilize WebView.
- Não permite que o mesmo processo alterne o sufixo entre Boxes após inicializar WebView.

Consequência: múltiplas instâncias comuns de WebView no mesmo processo não equivalem a perfis independentes. A primeira opção será a API oficial Multi-Profile. Se o provedor não a suportar, uma Box isolada exigirá processo/diretório próprio ou o recurso de criação de Boxes isoladas deverá ser bloqueado com mensagem clara.

## Processos Android e alocação

O Android pode encerrar processos em segundo plano para recuperar memória. Portanto:
- Estado de navegação e metadados precisam ser persistidos fora da memória do processo.
- A retomada deve recriar o worker e recuperar a Box atribuída.
- Não se pode depender de um processo permanecer vivo enquanto a Box estiver suspensa.
- IPC deve transportar comandos e estado serializável, nunca objetos WebView.
- O processo principal deve evitar inicializar WebView acidentalmente.
- A configuração de sufixo deve acontecer no início do processo worker, antes de qualquer inicialização WebView.

Atributos `android:process` de componentes são definidos no manifesto do aplicativo. A arquitetura deve considerar um conjunto finito de workers declarados e reutilizáveis. O total de Boxes cadastradas pode ser maior que o número de workers ativos; a concorrência será limitada por slots e memória. Reutilizar um worker para outra Box exigirá encerrar completamente o processo anterior e inicializar um processo novo com a atribuição/sufixo da nova Box, sem reaproveitar diretórios de outro perfil.

## Limites e riscos adicionais

- Cookies, Local Storage, IndexedDB, Cache Storage e Service Workers precisam ser tratados como superfícies de dados distintas; não assumir que separar somente cookies é suficiente.
- Cookies de terceiros e políticas SameSite podem afetar fluxos de autenticação.
- Login Google pode recusar WebViews incorporadas ou encaminhar autenticação para navegador externo; o produto não deve contornar essa política.
- Downloads, permissões web, notificações, arquivos e navegação externa exigem mediação do processo principal.
- A versão do Android System WebView instalada no aparelho pode variar independentemente do app.
- Mudanças do provedor podem alterar páginas, autenticação e seletores usados por extratores.
- Limpeza de dados deve ser seletiva e não pode afetar diretórios de outras Boxes.
- Clonar configuração não deve copiar cookies, credenciais ou bancos internos do Chromium.

## Decisões de arquitetura decorrentes

1. Preferir AndroidX WebKit Multi-Profile quando suportado pelo provedor.
2. Consultar `MULTI_PROFILE` em runtime antes de criar uma Box isolada.
3. Associar o perfil à WebView antes de configurar, navegar ou executar JavaScript.
4. Manter fallback por processos isolados como estratégia secundária, não como requisito do caminho principal.
5. No fallback, aplicar sufixo determinístico por processo antes de qualquer inicialização WebView e manter pool finito de workers.
6. Persistir snapshots e metadados no processo principal/Room.
7. Tratar suspensão como liberação da WebView, mantendo dados do perfil no armazenamento.
8. Não prometer isolamento absoluto antes da validação cruzada de todas as APIs de armazenamento.

## Fontes oficiais

- Android Developers — WebView: https://developer.android.com/reference/android/webkit/WebView#setDataDirectorySuffix(java.lang.String)
- Android Developers — disableWebView: https://developer.android.com/reference/android/webkit/WebView#disableWebView()
- AndroidX WebKit — ProcessGlobalConfig: https://developer.android.com/reference/androidx/webkit/ProcessGlobalConfig

## Estado

A configuração do sufixo por processo worker foi implementada (`WebViewDataDirectoryConfigurator`, ver ISOLATION_DESIGN.md); os 4 workers estão declarados no manifesto e integrados ao dashboard. Restrições e decisões arquiteturais documentadas. A prova técnica de isolamento continua pendente (Fase 0/4) e depende de execução em aparelho, na validação final.
