# Neon Play 3.0 — reconstrução independente

Projeto Android novo, com implementação própria. O código anterior foi usado somente como referência dos requisitos e do comportamento esperado.

## Recursos incluídos nesta base
- Android TV/TV Box e celular; navegação por controle remoto e toque.
- Identidade escura azul/preto.
- Login Xtream Codes e reconexão automática.
- Credenciais guardadas em armazenamento criptografado Android Keystore quando disponível.
- Listagem de categorias/canais/filmes/séries pela API Xtream.
- Player Media3/ExoPlayer com HLS e suporte a HTTP configurado.
- Buffer inicial e buffer de retomada configurados para reduzir rebuffering; timeout de conexão/leitura e redirecionamentos HTTP.
- Salvamento de posição de filmes e episódios e diálogo Continuar / Voltar ao início.

## Redução de interrupções ao vivo
O player usa Media3 com buffer adaptável e tolerância a falhas de carregamento, além de conexão HTTP com timeout e redirecionamento. A estabilidade real também depende do servidor de origem, bitrate, rota de internet, Wi-Fi e capacidade do aparelho. Não existe configuração que elimine interrupções causadas por um servidor instável. O ajuste fino do buffer e do atraso ao vivo deve ser validado em aparelhos e redes reais.

## Limitações desta primeira base 3.0
A seleção de episódios consulta a API de séries, mas a organização de temporadas e metadados ainda precisa de refinamento. Capas, detalhes completos, favoritos, tela de abertura animada e testes de compatibilidade em diversos dispositivos são próximas etapas. O progresso é guardado localmente por conteúdo e usuário do aparelho; sincronização entre dispositivos não está incluída.

## Build
GitHub Actions compila `app-debug.apk` em push neste branch ou manualmente. Abra Actions e baixe o artefato `Neon-Play-3.0-APK` quando a execução terminar com sucesso.

Application ID: `br.com.neonplay` • Version: `3.0` • Min SDK: 23 • JDK: 17 • Gradle: 8.9.
