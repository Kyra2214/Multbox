# Ciclo de vida, persistência e política de dados

## Identidade da Box

- Cada Box recebe um UUID imutável, independente do nome exibido.
- O identificador interno do perfil WebView é derivado de forma estável do UUID.
- Renomear uma Box não altera o perfil nem a sessão.
- Clonar uma Box cria novo UUID e novo perfil; copia somente preferências explicitamente clonáveis.
- Cookies, tokens, credenciais e armazenamento de sites nunca são copiados na clonagem padrão.

## Estados

| Estado | Significado | Dados |
|---|---|---|
| Criada | Perfil registrado, ainda sem navegação | Metadados persistidos |
| Ativa | WebView aberta e em uso | Dados mantidos pelo perfil |
| Suspensa | WebView destruída ou liberada para reduzir RAM | Perfil e metadados preservados |
| Arquivada | Não aparece na lista principal, mas permanece armazenada | Perfil preservado |
| Erro | Falha recuperável associada ao perfil | Dados preservados para diagnóstico |

A exclusão é uma ação distinta, exige confirmação explícita e não pode ser confundida com suspender ou arquivar.

## Persistência

### Banco local (Room)
Persistir:
- UUID, nome e ícone da Box.
- Estado lógico e datas de criação/último uso.
- Provedor/site inicial.
- Preferências de navegação.
- Última URL segura para restauração, se o usuário habilitar.
- Associação opcional de conta informada pelo usuário.
- Estado do projeto e referências a contextos salvos.

### Perfil WebView
Deixar o provedor WebView gerenciar:
- Cookies e autenticação do site.
- Local Storage e IndexedDB.
- Cache e dados de aplicações web.
- Service Workers e Cache Storage, conforme suporte do perfil.

Não manipular diretamente arquivos internos do Chromium nem copiar bancos internos do WebView.

### Contextos
- Não monitorar nem persistir conversas continuamente.
- Só coletar conversa após ação explícita em Gerar Contexto.
- Guardar versões Markdown somente quando o usuário salvar/exportar/importar.
- Contextos salvos são independentes da sessão web e não são apagados ao suspender a Box.

## Suspensão e retomada

1. Capturar metadados de navegação permitidos.
2. Parar carregamento se necessário.
3. Desanexar e destruir a instância WebView quando o recurso precisar ser liberado.
4. Manter o perfil WebView persistente.
5. Ao retomar, obter o mesmo perfil pelo identificador estável.
6. Criar nova WebView, associar o perfil antes de qualquer outra operação e restaurar URL/snapshot.
7. A autenticação só será considerada mantida se o próprio provedor preservar a sessão; não prometer validade de login.

## Exclusão

1. Solicitar confirmação explícita.
2. Encerrar/destruir todas as WebViews associadas.
3. Liberar referências Profile mantidas em memória.
4. Solicitar exclusão do perfil pelo ProfileStore quando Multi-Profile estiver disponível.
5. Tratar retorno/erro da API e eventual limpeza assíncrona.
6. Remover metadados Room somente após o fluxo de exclusão ter sido aceito.
7. Não excluir contextos de projeto automaticamente; perguntar ou manter associação conforme escolha do usuário.

Se o fallback por processos for utilizado, aplicar política equivalente ao diretório do perfil e nunca apagar diretórios de outras Boxes.

## Segurança e transparência

- Senhas e tokens não serão coletados pela aplicação.
- Não registrar cookies, cabeçalhos de autenticação ou conteúdo privado em logs.
- Permissões de câmera, microfone, localização e arquivos serão solicitadas por contexto.
- A Box deve exibir claramente qual perfil está ativo.
- Limpeza seletiva deve identificar o nome da Box afetada antes da confirmação.
- Falhas de restauração não podem resultar em substituição silenciosa por perfil Default.

## Estado

Política de ciclo de vida e retenção registrada. Implementação será distribuída nas fases BoxManager, SessionManager, ProfileStorage e SecurityPrivacy. Não houve execução de testes ou build.
