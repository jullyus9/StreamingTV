# NEO PLAYER 1.1.2
Aplicativo Android priorizando TV Box e Smart TV, interface preta/azul, navegação por controle remoto e reprodução Media3.

## Conexões
- Playlist M3U por URL HTTP/HTTPS.
- Xtream Codes: endereço do servidor (com porta, quando fornecida), usuário e senha.
- O endereço do servidor pode ser ajustado na tela de conexão; as credenciais e o endereço são salvos localmente após autenticação bem-sucedida.
- Compatibilidade com respostas Xtream que utilizam os campos \`user_info\` ou \`user\`.
- Xtream carrega TV ao vivo, filmes e séries; selecionar uma série abre a lista de episódios.
- As credenciais Xtream são armazenadas localmente nas preferências privadas do aplicativo. Use apenas contas e serviços autorizados.

## Recursos
- Android TV/TV Box e touchscreen.
- Navegação por foco e teclas direcionais.
- Categorias TV ao vivo, Filmes, Séries, Animes e Kids (a classificação M3U depende dos metadados).
- Player Media3/ExoPlayer.
- TV ao vivo: DPAD_UP / CHANNEL_UP = canal anterior; DPAD_DOWN / CHANNEL_DOWN = próximo canal.
- Salva progresso local de filmes e episódios para retomar.
- Diagnósticos específicos para servidor não encontrado, timeout, conexão recusada, HTTP e resposta de API inválida.
- GitHub Actions executa testes e compila APK Debug. A versão 1.1.2 valida a autenticação Xtream e tolera falhas isoladas nos endpoints de categorias/conteúdo, exibindo diagnóstico quando nenhuma lista é retornada.

## Compilar
O workflow executa \`gradle testDebugUnitTest\` e \`gradle assembleDebug\`. O APK fica no artefato \`neo-player-debug-apk\`.

## Limitações
Não há EPG, busca, favoritos ou sincronização na nuvem. A retomada é local e depende de URLs estáveis e streams compatíveis com Media3. O app não fornece listas nem conteúdo. O suporte a Xtream depende dos endpoints e formatos disponibilizados pelo servidor.
