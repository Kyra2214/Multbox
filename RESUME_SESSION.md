# RESUME_SESSION

## Estado geral
- Repositório: https://github.com/Kyra2214/Multbox
- Branch: main
- Último commit: 810fef4718005d1ea127a1d352ca013ede566061
- Progresso estimado: 37%
- ZIP: não gerar; o usuário determinou trabalho diretamente no GitHub.
- Testes/builds/validações: não executados; ficam para a fase final.

## Implementado
- Fundação Android Kotlin/Compose, Room, BoxManager, CRUD, clonagem segura.
- BrowserEngine, navegação, permissões, tratamento TLS, navegação externa e downloads HTTPS confirmados pelo usuário com destino SAF e cookies do perfil.
- AndroidX WebKit Multi-Profile por Box, identidade estável de perfil e geração, limpeza seletiva respeitando a exclusão assíncrona documentada e o retorno booleano de aceitação.
- Ações destrutivas: excluir, redefinir e desconectar recusam perfil ACTIVE; a redefinição é preparada antes de remover os dados antigos.
- Capability guard no dashboard e no workspace: identifica o provedor WebView, informa pacote/versão e bloqueia abertura quando MULTI_PROFILE não existe, inclusive em rota restaurada, sem cair no perfil Default.
- SessionManager com debounce e serialização por Box de gravações/exclusões de snapshots, seleção persistente, suspensão/retomada e gestão dinâmica de recursos.
- ProviderRegistry, VeniceAdapter e GenericWebAdapter.
- IdentityManager com associação de conta por Box, login manual e detecção ampliada de rotas Google incorporadas (sem bypass).
- Venice DOM probe, extrator heurístico, validação de completude e fallback bruto; mensagens repetidas são preservadas para não truncar turnos legítimos.
- ContextEngine, captura manual sob demanda, prévia e composição Markdown.
- Importação/exportação/compartilhamento/versionamento, ProjectMemory e ProjectReferences.
- DatabaseHealthMonitor, exportação diagnóstica e restauração explícita com rollback.
- Documentação de arquitetura, isolamento, downloads, segurança, contexto, Venice, memória e recuperação.

## Pendências de implementação
1. Fase 4: prova técnica completa de isolamento; fallback multi-processo/sufixo só deve ser implementado se a compatibilidade observada exigir.
2. Fase 6: integração e tratamento do fluxo de autenticação Google conforme restrições dos provedores.
3. Fases 7–8: inspecionar DOM real da Venice e estabilizar seletores/extrator.
4. Rever implementação e documentação das fases anteriores para localizar requisitos de código ainda não atendidos.
5. Não iniciar Fase 11 até que todos os requisitos de implementação estejam completos.
6. Fase 12 é expansão futura, fora do MVP atual.

## Correção desta continuação
- `WebViewProfileDataCleaner` agora só retorna sucesso se `ProfileStore.deleteProfile()` retornar `true`; `false` não permite apagar os metadados da Box como se a limpeza tivesse ocorrido.

## Implementação desta continuação
- Criados WebDownloadRequest e WebDownloadClient; downloads iniciados pela página exigem confirmação e destino escolhido pelo usuário.
- O download usa cookies do perfil da Box, reconsulta cookies em cada redirecionamento HTTPS, limita saltos, bloqueia credenciais embutidas, restringe referer à mesma origem e sanitiza nomes de arquivo.
- Adicionada documentação docs/DOWNLOADS.md e checklist correspondente à Fase 3.

## Correções desta continuação
- `WebViewProfileDataCleaner` só confirma exclusão quando `ProfileStore.deleteProfile()` retorna `true`.
- `DeleteBoxUseCase`, `ResetBoxStorageUseCase` e `DisconnectAccountUseCase` recusam operar sobre Box ativa antes de iniciar limpeza destrutiva.

## Continuação
- `SessionManager` usa mutex por Box para ordenar saves e deletes; a entrada na Box aguarda saves pendentes antes de restaurar URL/rolagem.
- `docs/ARCHITECTURE.md` foi alinhado à estratégia AndroidX Multi-Profile atual, sem afirmar que processos dedicados já existem.
- `GoogleSignInCompatibility` agora reconhece rotas SignIn, OAuth, GSI, ServiceLogin e AccountChooser no host oficial de contas Google; o app apenas avisa e oferece abertura externa explícita.

## Próximo submódulo
- Continuar a implementação do próximo requisito de código independente do Roadmap. Não executar testes, builds ou validações.

## Limitações
- O ambiente remoto de edição não executa Android WebView ou site Venice.
- Isolamento de cookies, Local Storage, IndexedDB, Cache Storage, Service Workers e permissões ainda precisa de comprovação prática na validação final.
- O extrator Venice ainda não foi comparado com o DOM real.
- Isolamento de perfil não garante cotas adicionais em serviços externos.
