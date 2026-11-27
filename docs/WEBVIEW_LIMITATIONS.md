# Limitações técnicas do Android WebView

## Escopo

Este documento registra restrições conhecidas que afetam o requisito central do Multbox: cada Box deve manter dados web separados. Ele não declara isolamento comprovado; a comprovação permanece na lista de validação final.

## Diretório de dados é por processo

A API oficial `WebView.setDataDirectorySuffix(String)`:
- Está disponível desde Android API 28.
- Define o diretório de dados e cache do WebView para o processo atual.
- Deve ser chamada antes de criar qualquer WebView e antes de chamar outros métodos do pacote `android.webkit`.
- Permite apenas um processo por diretório.
- Exige sufixo distinto para cada processo que utilize WebView.
- Não permite que o mesmo processo alterne o sufixo entre Boxes após inicializar WebView.

Consequência: múltiplas instâncias de WebView dentro do mesmo processo não equivalem a perfis independentes. Uma Box isolada precisa de um processo/diretório próprio ou de uma API de perfis oficial que ofereça isolamento equivalente.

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

1. Usar processos WebView isolados, não apenas WebViews múltiplas no processo principal.
2. Definir a identidade da Box antes de iniciar seu worker.
3. Aplicar um sufixo determinístico e exclusivo para a Box atribuída ao worker.
4. Garantir que o processo principal e processos sem navegação não inicializem WebView.
5. Manter um pool finito de workers; número máximo simultâneo será definido depois de considerar consumo de memória.
6. Persistir snapshots e metadados no processo principal/Room.
7. Tratar suspensão como liberação do worker, mantendo os dados do perfil no armazenamento.
8. Não prometer isolamento absoluto antes da validação cruzada de todas as APIs de armazenamento.

## Fontes oficiais

- Android Developers — WebView: https://developer.android.com/reference/android/webkit/WebView#setDataDirectorySuffix(java.lang.String)
- Android Developers — disableWebView: https://developer.android.com/reference/android/webkit/WebView#disableWebView()
- AndroidX WebKit — ProcessGlobalConfig: https://developer.android.com/reference/androidx/webkit/ProcessGlobalConfig

## Estado

Restrições e decisões arquiteturais documentadas. Ainda não há prova de conceito ou código Android. A prova técnica continua pendente na Fase 0 e será implementada antes da fundação funcional, sem executar testes nesta etapa.
