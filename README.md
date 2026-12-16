# Neon Play 2.1

Atualização da branch `neon-play-2.0`, mantendo a identidade Cinema Premium em preto, azul elétrico e ciano.

## Correções desta versão
- Catálogo com filtro de categorias tolerante a variações comuns nos nomes de Filmes, Séries e TV ao vivo.
- Categoria **Todos** para exibir filmes e séries mesmo quando o painel não informa corretamente o grupo.
- Grade de capas dimensionada pela largura real da área de conteúdo, evitando ultrapassar os limites da tela.
- Lista de TV ao vivo com largura controlada, sem alterar a coluna esquerda de categorias.
- Lista de episódios com largura disponível, duas linhas e rolagem vertical para evitar cortes.
- Cache em memória do catálogo para evitar reler e interpretar repetidamente todo o JSON nas telas.
- Melhor compatibilidade com campos alternativos de ID, capa e descrição no retorno de filmes Xtream.
- Credenciais salvas logo após a autenticação e persistência do catálogo de filmes antes da consulta de séries.
- Timeouts de conexão reduzidos para falhas serem identificadas mais rapidamente.

## Compilação
GitHub Actions executa testes unitários e `gradle assembleDebug`; o APK é publicado como artefato da execução.
