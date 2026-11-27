# Downloads do navegador

## Fluxo do usuário

1. Um site dispara um download a partir da WebView da Box.
2. O Multbox aceita somente URLs HTTPS com host válido.
3. O app mostra o nome sugerido e o tamanho informado, se disponível.
4. O usuário confirma e escolhe o destino pelo seletor de documentos do Android.
5. O arquivo é transferido para o URI escolhido pelo usuário.

Nenhum download é iniciado silenciosamente pelo app. Cancelar o diálogo ou o seletor interrompe o fluxo.

## Isolamento e autenticação

- O `CookieManager` é obtido do `Profile` associado à WebView da Box, nunca do perfil Default.
- O download usa os cookies válidos para cada URL HTTPS, consultando novamente o gerenciador de cookies a cada redirecionamento.
- Redirecionamentos são seguidos manualmente, limitados a cinco saltos e restritos a HTTPS.
- Cabeçalhos Cookie não são encaminhados cegamente entre hosts. O referer só é enviado inicialmente quando a URL do download é do mesmo host da página e contém apenas a origem.
- URLs com credenciais embutidas são rejeitadas.
- User-Agent fornecido pela WebView é preservado quando disponível.

## Limitações conhecidas

- A transferência usa `HttpURLConnection` com TLS padrão do Android e timeouts de conexão/leitura.
- O app não exibe progresso percentual nesta etapa.
- Se a transferência for interrompida depois de começar a gravar, o documento selecionado pode conter um arquivo parcial. O Multbox não apaga automaticamente o URI escolhido pelo usuário.
- Alguns sites usam fluxos especiais, POST, tokens temporários não representados em cookies ou mecanismos DRM. Esses downloads podem não funcionar e devem falhar de forma visível.
- A implementação deve ser validada em dispositivo real na Fase 11; nenhum teste ou build foi executado durante esta etapa.

## Arquivos principais

- `platform/files/WebDownloadRequest.kt`
- `platform/files/WebDownloadClient.kt`
- `ui/browser/BoxWebViewHost.kt`
- `ui/browser/BoxBrowserScreen.kt`