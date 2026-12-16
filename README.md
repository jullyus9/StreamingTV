# Neon Play 2.3

Aplicativo Android para TV Box, Smart TV e dispositivos móveis, com interface WebView e integração Xtream Codes.

## Alterações da versão 2.3
- Redução da largura visual da área de canais à direita na tela de TV ao vivo, preservando a coluna de categorias à esquerda.
- Exibição progressiva do catálogo: filmes, séries e canais aparecem em lotes de 30 itens, com opção **Carregar mais**.
- Carregamento tardio e assíncrono das capas e logos.
- Nome do canal no canto superior esquerdo do player por três segundos após selecionar um canal ao vivo.
- Episódios de séries apresentados em lotes de 24.
- Mensagens de erro de categoria apresentadas na própria área de conteúdo.

## Recursos preservados
- Login Xtream Codes e reconexão automática.
- Credenciais protegidas pelo Android Keystore.
- Categorias de TV ao vivo, filmes e séries.
- Detalhes de conteúdo, temporadas e episódios.
- Player integrado e navegação por toque/controle remoto.
- Identidade visual azul e preta.

## Compilação
- Application ID: `br.com.streamingtv`
- Versão: `2.3` (versionCode `23`)
- Min SDK: 23 | Compile/Target SDK: 35
- JDK 17 | Android Gradle Plugin 8.7.3 | Kotlin 2.0.21

O GitHub Actions gera o APK Debug ao enviar alterações para a branch `release/neon-play-2.3`. Abra **Actions** e baixe o artefato **Neon-Play-2.3-APK** da execução concluída com sucesso.
