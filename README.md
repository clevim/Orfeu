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
