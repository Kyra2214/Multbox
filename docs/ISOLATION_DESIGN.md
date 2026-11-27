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

O dashboard consulta a capacidade do provedor WebView instalado e apresenta pacote/versão quando `MULTI_PROFILE` não está disponível. A ação Abrir fica desabilitada nesse estado. O app não cria uma WebView no perfil Default como fallback, evitando que duas Boxes compartilhem cookies ou armazenamento por acidente. Atualizar o Android System WebView/provedor e reabrir o app permite reavaliar a capacidade. O fallback multi-processo ainda não foi implementado; ele permanece uma decisão técnica separada e não é ativado sem prova de necessidade.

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
