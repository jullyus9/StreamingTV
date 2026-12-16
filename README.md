# NEO PLAYER 1.1.3

Aplicativo Android para TV Box/Smart TV com identidade azul e preta, navegação por controle remoto, player Media3 e conexão M3U/Xtream Codes.

- Identificador Android mantido: `com.neo.player`.
- `versionCode=5`, `versionName=1.1.3`.
- Credenciais Xtream são salvas localmente após conexão bem-sucedida e usadas para tentativa de reconexão automática ao abrir.
- A tela inicial apresenta a marca NEO PLAYER enquanto a conexão automática é tentada.
- GitHub Actions executa testes e gera APK Debug no artefato `neo-player-1.1.3-debug-apk`.

A assinatura Debug gerada pelo runner do GitHub não é uma chave persistente. Para distribuir atualizações assinadas de forma consistente, configure um keystore privado em GitHub Actions Secrets e use uma build Release assinada.
