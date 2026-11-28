# Teste de motor: GeckoView

Experimento opcional para comparar a Venice no WebView do sistema com o GeckoView (Firefox).
Não faz parte do build normal; sem a flag abaixo o app compila igual a antes.

## Como compilar com GeckoView
```
./gradlew :app:assembleDebug -Pmultbox.geckoview=true
```
Propriedades opcionais (linha de comando ou `gradle.properties`):
- `multbox.geckoview.artifact` (padrão `geckoview-arm64-v8a`; use `geckoview-armeabi-v7a` etc. se precisar)
- `multbox.geckoview.version` (padrão `152.+`; fixe uma versão exata do repositório
  https://maven.mozilla.org/maven2/org/mozilla/geckoview/ quando funcionar)

O artefato arm64 só roda em aparelhos arm64 (não em emulador x86).

## Como usar
Configurações > Experimental > "Testar no GeckoView". A tela abre https://venice.ai com um
contexto isolado (`multbox-engine-test`), separado de qualquer Box.

Logs: aba Logs, busque `MultboxGecko`.

## Limites
- A API do GeckoView é chamada por reflexão, então um nome de classe errado só aparece em
  tempo de execução, na própria tela.
- É só um teste de renderização: sem captura de contexto, downloads, permissões nem sessões.
