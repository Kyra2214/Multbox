# Plano de testes e validação final

Nenhum item abaixo foi executado. Conforme o PROMPT MESTRE 3.0, testes, builds e validações ficam para a Fase 11, depois da implementação integral do Roadmap. Este documento só consolida o que foi transferido para o final; marcar um item como aprovado exige evidência.

## 1. Build e verificação estática
- [ ] Gerar o wrapper do Gradle e compilar `:app` (AGP/Kotlin/KSP conforme `docs/BUILD_SETUP.md`). Esperado: nenhum erro, incluindo o código de workers e IPC, que nunca foi compilado.
- [ ] Conferir o schema Room exportado em `app/schemas/` contra as migrações.
- [ ] Lint do Android e revisão do manifesto (4 activities `IsolatedBoxActivity0..3`, `IsolatedSessionService`, `MultboxApplication`).
- [ ] Revisão de logs: nenhuma senha, token ou cookie registrado.

## 2. Isolamento (Fase 4)
- [ ] Comportamento padrão de armazenamento WebView (item aberto da Fase 4).
- [ ] Cookies: login numa Box não aparece em outra.
- [ ] Local Storage, IndexedDB, Cache Storage e Service Workers separados por Box.
- [ ] Permissões por origem não se misturam entre Boxes.
- [ ] Persistência após encerrar e recriar a WebView.
- [ ] Limpar ou excluir uma Box não afeta as demais.
- [ ] Exclusão assíncrona do `ProfileStore.deleteProfile()`: conferir o efeito observável.

## 3. Fallback multi-processo (sem MULTI_PROFILE)
Requer um aparelho ou imagem sem suporte a MULTI_PROFILE.
- [ ] Cada slot `:multbox_worker_N` roda em processo próprio e o sufixo `multbox_worker_N` é aplicado antes de qualquer WebView (`WebViewDataDirectoryConfigurator.lastResult()` = `Configured`).
- [ ] Verificar os nomes reais dos diretórios do Chromium com sufixo e ajustar `IsolatedSlotDataCleaner` (suposição de busca por nome com profundidade ≤3).
- [ ] Quinta Box recebe "Limite de Boxes isoladas atingido".
- [ ] Excluir Box: slot só volta ao pool depois de apagar os dados; falha de limpeza mantém o slot reservado.
- [ ] Limpeza recusada com o worker em execução.
- [ ] Snapshots: URL, título e rolagem chegam ao banco; payload de slot errado é descartado; restauração da rolagem em páginas dinâmicas.
- [ ] Download no worker: confirmação, destino SAF, cookies da sessão da Box, falha HTTP, cancelamento ao fechar.
- [ ] Permissões no worker: câmera/microfone/localização só para a origem atual; negação; permissão de runtime recusada.
- [ ] Seletor de arquivos no worker: seleção, cancelamento e fechamento com callback pendente.
- [ ] Captura de contexto no worker: Venice estruturado, fallback bruto, copiar/compartilhar/salvar; barra de controles visível com edge-to-edge.
- [ ] Autenticação Google no worker: aviso exibido, abrir externamente, continuar na Box; esquema externo só com gesto; HTTP bloqueado.
- [ ] Histórico via IPC: versão criada com a Box correta, links indexados, payload de slot errado descartado, documento acima do limite recusado, serviço principal morto.
- [ ] Worker encerra o processo ao finalizar e o cookie é gravado antes (`flush`).
- [ ] Comportamento se o provedor passar a oferecer MULTI_PROFILE com Boxes já vinculadas a slots.

## 4. Fase 6 — IdentityManager
- [ ] Testar "Entrar com Google" quando suportado; confirmar aviso e abertura externa quando bloqueado.
- [ ] Contas e cookies não se misturam entre Boxes.

## 5. Fases 7–8 — Venice e ContextEngine
- [ ] Inspecionar o DOM real da Venice e ajustar seletores do probe/extrator.
- [ ] Validar navegação, login e persistência.
- [ ] Extração incompleta detectada e fallback bruto acionado.
- [ ] Markdown com conversas longas, código, listas e tabelas.
- [ ] Importar o Markdown em outro serviço de IA.

## 6. Fase 11 — Critérios de aceite do MVP
- [ ] Criar, clonar e excluir Boxes; duas Boxes abrindo Venice com logins diferentes.
- [ ] Fechar e reabrir o app sem perder sessões válidas; suspender e restaurar sem misturar perfis; pressão de memória.
- [ ] Gerar contexto somente por ação do usuário; exportar e importar Markdown.
- [ ] Recuperação do banco: exportação diagnóstica e restauração com rollback.
- [ ] Corrigir defeitos, repetir os testes afetados, gerar o APK e documentar a instalação.

## Registro de execução
Nenhuma execução registrada.

## Registro da verificação estática leve (2026-11-27)
- Executado após o fim da implementação do escopo MVP: script que confere imports internos e balanceamento de chaves/parênteses nos 116 arquivos `.kt`.
- Resultado: nenhum problema nos arquivos criados/alterados nesta etapa. Os alertas restantes foram falsos positivos do script (colchetes/parênteses dentro de strings JS/regex em `VeniceConversationExtractor`, `RawPageCaptureScript`, `WebDownloadClient`; interface `BoxProfileDataCleaner` não reconhecida pela expressão regular).
- Isto NÃO substitui a compilação: Gradle, SDK Android e rede não estão disponíveis neste ambiente. A compilação (`:app`) continua pendente e exige ambiente com SDK.
