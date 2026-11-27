# Arquitetura técnica do Multbox

## Princípios

1. Uma Box representa um perfil persistente de navegação, não uma Activity ou uma aba.
2. Cada perfil tem identidade estável e dados web isolados.
3. UI não acessa diretamente banco, WebView, cookies ou APIs de plataforma.
4. Cada módulo tem contratos explícitos e dependências em uma única direção.
5. Credenciais e tokens nunca são extraídos do site para armazenamento próprio.
6. Coleta de conversa ocorre somente após ação explícita do usuário.
7. Persistência local é a fonte de verdade para metadados, projetos e contextos salvos.
8. O número de Boxes cadastradas não equivale ao número de processos WebView simultâneos.

## Estratégia de modularização

Adotar Gradle multi-module por responsabilidade, evitando um módulo monolítico. A estrutura abaixo é a arquitetura-alvo; os módulos serão criados na Fase 1, na ordem do roadmap.

### Módulos de aplicação e interface
- `:app`: Application, Activity, inicialização, navegação raiz e composição de dependências.
- `:feature:dashboard`: lista e ações das Boxes.
- `:feature:browser`: workspace de navegação.
- `:feature:context`: geração, revisão, importação e exportação Markdown.
- `:feature:settings`: preferências e privacidade.

### Núcleo e domínio
- `:core:model`: modelos puros e identificadores.
- `:core:box`: casos de uso e ciclo de vida das Boxes.
- `:core:session`: estado e restauração de navegação.
- `:core:identity`: estado de associação e login, sem captura de credenciais.
- `:core:provider`: registro e contratos dos provedores.
- `:core:context`: coleta normalizada, análise e composição de contexto.
- `:core:security`: políticas e abstrações de segurança.

### Dados e plataforma
- `:data:database`: Room, DAOs, migrações e repositórios.
- `:platform:webview`: criação e configuração de WebView por processo.
- `:platform:process`: comunicação com processos de navegação e alocação de slots.
- `:platform:permissions`: permissões Android e permissões web.

### Provedores
- `:provider:generic`: comportamento web genérico.
- `:provider:venice`: integração web e extrator específico Venice.

## Regras de dependência

- `:app` pode depender de features e módulos de composição, mas domínio não depende de UI.
- `:feature:*` depende de contratos em `:core:*`, nunca de implementação concreta de banco.
- `:core:*` não depende de Android UI, Activity ou WebView.
- `:data:database` implementa interfaces de repositório definidas no domínio.
- `:platform:webview` implementa contratos de browser e isolamento; não conhece componentes Compose.
- `:provider:venice` depende dos contratos de provedor e extrator, não do banco nem da UI.
- Comunicação entre processos usa DTOs serializáveis e Binder/IPC; nunca compartilhar instâncias WebView entre processos.
- Evitar dependências circulares. Recursos comuns devem ficar em `:core:model` ou em contratos específicos.

## Estrutura de pacotes por módulo

Cada módulo deve separar, quando aplicável:
- `api/`: interfaces públicas e modelos expostos.
- `internal/`: implementação privada.
- `di/`: composição de dependências, somente quando necessária.

Features Compose podem separar:
- `ui/`: componentes e telas.
- `presentation/`: ViewModels e estado de tela.
- `navigation/`: rotas e integração de navegação.

## Decisão de persistência

Room será responsável por metadados de Box, provedores, projetos e versões de contexto. Dados internos do Chromium/WebView permanecerão nos diretórios gerenciados pelo WebView. Não copiar manualmente bancos internos do Chromium. A cópia de perfil, quando suportada, será limitada a configurações explícitas e preferências não sensíveis; cookies e credenciais não serão clonados por padrão.

## Multi-Box e processos

O processo principal não inicializa WebView. Processos dedicados recebem um identificador de perfil/slot antes da primeira chamada ao pacote `android.webkit`, aplicam um sufixo de diretório único e só então criam WebViews. A estratégia concreta de alocação, quantidade de workers e recuperação será definida no documento de isolamento, respeitando limitações do Android.

## Convenções

- Kotlin idiomático; nomes de tipos em PascalCase e membros em camelCase.
- Identificadores de Box gerados localmente e imutáveis.
- Operações de I/O fora da Main thread.
- Coroutines/Flow para operações assíncronas e observação de estado.
- Estados de UI imutáveis e explícitos.
- Erros modelados por resultados tipados; não ocultar falhas de navegação ou armazenamento.
- Logs não podem conter cookies, senhas, tokens ou conteúdo privado de conversa.
- Migrações de banco versionadas; nunca apagar banco automaticamente para contornar migração.
- Dependências e versões centralizadas em catálogo Gradle quando a fundação for criada.

## Sequência de criação

A Fase 1 criará a fundação Gradle e os módulos mínimos necessários. Os módulos de funcionalidades serão adicionados incrementalmente conforme as fases, evitando criar dezenas de módulos vazios sem implementação.

## Estado

Arquitetura proposta e regras de dependência registradas. Nenhum módulo Gradle ou código-fonte foi criado ainda.
