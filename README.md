# NEO PLAYER 1.0.0

Aplicativo Android priorizando TV Box e Smart TV, com interface preta/azul, navegação por controle remoto, playlist M3U e reprodução Media3.

- Android TV/TV Box e touchscreen.
- Navegação por foco e teclas direcionais.
- Carregamento de playlist M3U por URL HTTP/HTTPS.
- Categorias TV ao vivo, Filmes, Séries, Animes e Kids, inferidas do nome e group-title.
- Player Media3/ExoPlayer.
- TV ao vivo: DPAD_UP / CHANNEL_UP = canal anterior; DPAD_DOWN / CHANNEL_DOWN = próximo canal.
- Salva progresso local de filmes e episódios para retomar.
- GitHub Actions executa testes e gera APK Debug.

## Compilar
O workflow executa testes unitários e assembleDebug. O APK fica no artefato neo-player-debug-apk da execução.

## Limitações
A classificação depende dos metadados M3U. Não há Xtream Codes, EPG, busca, favoritos, sincronização na nuvem ou listas de conteúdo. A retomada depende de URLs estáveis e streams compatíveis com Media3. O app não fornece listas nem conteúdo.