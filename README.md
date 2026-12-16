# Neon Play 1.7

Código-fonte completo do aplicativo Android Neon Play 1.7.

## Código-fonte
- Projeto Android Kotlin: `app/src/main/java/com/neo/player/`
- Recursos e identidade visual: `app/src/main/res/`
- Manifesto Android: `app/src/main/AndroidManifest.xml`
- Configuração de compilação: `app/build.gradle.kts`
- Versão: `VERSION`

## Alterações desta versão
- Exibição do nome do canal no canto superior esquerdo do player por 3 segundos ao abrir ou trocar de canal ao vivo.
- Ajuste do tamanho do botão de configurações.
- Reconexão automática antes de abrir a tela principal; em caso de falha, retorno à tela de conexão.
- Carregamento de capas com concorrência limitada e cache de memória limitado.
- Exibição do título completo de filmes e séries abaixo das capas, sem limite fixo de linhas.
- Preservação do layout e da identidade visual azul e preta da versão 1.6.

## Compilação automática do APK
O GitHub Actions executa os testes unitários e compila o APK de depuração a cada atualização desta branch. Abra a aba **Actions**, selecione **Neon Play 1.7 - Build APK** e baixe o artefato `neon-play-1.7-apk` quando a execução terminar com sucesso.

## Branch de origem
`backup/neon-play-1.6-build-418`
