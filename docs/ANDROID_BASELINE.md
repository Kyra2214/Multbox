# Android baseline e dispositivos-alvo

## Decisão inicial

| Parâmetro | Decisão | Justificativa |
|---|---|---|
| minSdk | 28 (Android 9) | Disponibiliza `WebView.setDataDirectorySuffix()`, API necessária para separar diretórios de dados por processo. |
| compileSdk | 37 | Alinha a compilação à plataforma Android 16 disponível no ciclo atual. |
| targetSdk | 36 | Atende ao requisito publicado pelo Google Play para novos apps e atualizações a partir de 31/08/2026. |
| Linguagem | Kotlin | Diretriz do roadmap. |
| UI | Jetpack Compose | Diretriz do roadmap. |
| Dispositivos | Telefones e tablets Android, orientação retrato e paisagem | Escopo inicial de navegação móvel. |
| ABI prioritária | arm64-v8a | Prioridade de distribuição para aparelhos Android atuais. Não excluir outras ABIs sem necessidade. |
| Memória | Projetar para aparelhos de entrada e intermediários; limitar Boxes ativas conforme RAM disponível | Cada processo WebView adiciona consumo relevante. Não impor corte rígido de hardware antes de medir. |

## Consequência para o isolamento

A API `WebView.setDataDirectorySuffix(String)` existe desde API 28. O sufixo é aplicado ao processo inteiro, precisa ser definido antes de qualquer inicialização do pacote `android.webkit`, e cada diretório só pode ser utilizado por um processo. Portanto, uma Box isolada não será obtida criando apenas outra instância de WebView no mesmo processo.

A arquitetura deverá usar processos WebView distintos, cada um inicializado com sufixo próprio, ou uma alternativa oficial de perfis que ofereça isolamento equivalente e compatível. A quantidade de processos simultâneos será limitada por memória e pela estratégia de execução; o produto poderá manter muitas Boxes cadastradas, mas não prometer que todas ficarão ativas simultaneamente.

## Política de SDK

- Manter `compileSdk = 37` e `targetSdk = 36` como baseline inicial.
- Atualizar targetSdk conforme os requisitos de distribuição e compatibilidade evoluírem.
- Não confundir targetSdk com minSdk: targetSdk define o comportamento/política de plataforma; minSdk define a versão Android mínima instalada.
- A decisão de minSdk 28 é uma decisão de produto para habilitar a API de diretório WebView por processo. Se uma estratégia futura suportar isolamento robusto em versões anteriores, a compatibilidade poderá ser reavaliada.

## Fontes oficiais consultadas

- Android Developers, `WebView.setDataDirectorySuffix`: https://developer.android.com/reference/android/webkit/WebView#setDataDirectorySuffix(java.lang.String)
- AndroidX WebKit, `ProcessGlobalConfig.setDataDirectorySuffix`: https://developer.android.com/reference/androidx/webkit/ProcessGlobalConfig
- Google Play, requisito de target API: https://developer.android.com/google/play/requirements/target-sdk

## Estado

Decisão de baseline registrada. Ainda não foi criada configuração Gradle nem código Android. Nenhuma compilação ou validação foi executada.
