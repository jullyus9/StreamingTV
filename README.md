# Neon Play 1.8

Código-fonte completo do aplicativo Android Neon Play 1.8.

## Código-fonte
- Projeto Android Kotlin: `app/src/main/java/com/neo/player/`
- Recursos e identidade visual: `app/src/main/res/`
- Manifesto Android: `app/src/main/AndroidManifest.xml`
- Configuração de compilação: `app/build.gradle.kts`
- Versão: `VERSION`

## Melhorias desta versão
- Interface inicial renovada com banner mais compacto e prateleiras horizontais de filmes e séries.
- Catálogo de filmes e séries com grade adaptável à largura da TV, aproveitando melhor a tela.
- Painel lateral de categorias mais compacto, liberando mais espaço para o conteúdo.
- Capas redimensionadas antes de entrar na memória, limite de tamanho para downloads e concorrência reduzida.
- Progresso do carregamento atualizado durante a organização dos itens, e não apenas em três etapas fixas.
- Remoção de ordenações completas desnecessárias nas listas Xtream para reduzir o tempo de processamento.
- Validação de endereço de reprodução e tratamento de falhas do player.
- Mantida a identidade azul e preta e a navegação por controle remoto.

## Compilação automática do APK
O GitHub Actions compila o APK de depuração após a atualização da branch. Abra a aba **Actions** e baixe o artefato da execução concluída com sucesso.

## Branch desta versão
`neon-play-1.8`

## Base do projeto
`neon-play-1.7`
