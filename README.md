# Orfeu

App Android para tocar sem complicação: cifras do Cifra Club ou em PDF, afinador de violão,
viola caipira e cavaquinho, e a música do YouTube para tocar junto. Feito para ser fácil
de ler e de mexer para pessoas mais velhas.

- Kotlin + Jetpack Compose, tudo no próprio celular, sem servidor.
- Afinador: microfone com o algoritmo YIN, mão do instrumento animada, voz em português.
- Cifras: leitura da página do Cifra Club (não há API oficial), transposição, rolagem automática
  e diagramas calculados para violão, viola e cavaquinho.
- PDF com o leitor do próprio Android; YouTube pelo player oficial (android-youtube-player).

O APK de teste é gerado pelo GitHub Actions a cada envio para `main`.
A chave `app/orfeu-teste.jks` é só para testes, não para publicar na Play Store.

## Como o app guarda as coisas

- Ajustes (tamanho das letras do app e da cifra, modo claro, alto contraste, voz do afinador,
  nota Lá, velocidade da rolagem) ficam no DataStore do Android.
- O repertório fica em `repertorio.json` e a última música aberta em `ultima.json`, na pasta
  interna do app. A gravação é uma por vez e vai primeiro para um arquivo temporário, para o
  arquivo não estragar se o celular desligar no meio.
- PDFs ficam onde estão no celular: o app guarda só a permissão de leitura para reabrir depois.

## Build

- AGP 8.7.3, Gradle 8.11.1, Kotlin 2.0.21, Compose BOM 2024.12.01, JDK 17, minSdk 26, targetSdk 35.
- `./gradlew testDebugUnitTest assembleDebug` gera `app/build/outputs/apk/debug/app-debug.apk`
  (pacote `app.orfeu.teste`, instala ao lado de uma futura versão da loja).
- No GitHub Actions o `versionCode` é o número da execução, então cada APK novo instala por cima do anterior.

## Créditos

- Ícones próprios em traço técnico (diapasão, caderno, lupa com mira etc.); alguns partiram do Lucide (ISC), https://lucide.dev.
- Desenhos de acordes de violão: chords-db (MIT), Copyright (c) 2016 David Rubert, https://github.com/tombatossals/chords-db.
- Afinador: implementação própria do método de McLeod (MPM), com ideias do Campfire (MPL-2.0), https://github.com/pandulapeter/campfire.
- Leitura do Cifra Club: formato da página nova e da API documentado pelo titan-chordpro-ui (MIT), Copyright (c) 2026 Henry Avila.
- Fontes (SIL Open Font License 1.1, textos em `licenses/`): Literata (TypeTogether / The Literata Project Authors) para títulos
  e nomes de música; Atkinson Hyperlegible Next e Atkinson Hyperlegible Mono (Braille Institute / The Atkinson Hyperlegible
  Project Authors) para a interface, a cifra e os números. Baixadas completas do Google Fonts.

## Versões

- Cada envio para `main` gera o APK de teste na página de versões, como "Orfeu - versão de teste".
- Para lançar uma versão: `git tag v1.0.0 && git push origin v1.0.0`, ou rode o workflow "Lançar versão" no Actions informando o número. O APK `orfeu-1.0.0.apk` aparece na página de versões.
- Assinatura final (opcional): crie os segredos `ORFEU_CHAVE_B64` (o arquivo .jks em base64), `ORFEU_CHAVE_SENHA` e `ORFEU_CHAVE_ALIAS`. Sem eles, a versão sai com a chave de teste.
