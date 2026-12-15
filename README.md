# Neon Play 3.1 — abertura rápida e carregamento progressivo

A abertura continua usando a imagem estática local. Nos acessos seguintes, o aplicativo autentica automaticamente com as credenciais protegidas pelo Android Keystore e, assim que a autenticação é confirmada, abre a tela inicial sem esperar o carregamento do catálogo completo.

O pré-carregamento foi reduzido: categorias e a primeira categoria de TV ao vivo, filmes e séries são buscadas em paralelo, em segundo plano. As demais categorias e seus conteúdos são carregados somente quando o usuário os acessa. Uma falha no pré-carregamento não impede a entrada na Home.

A tela inicial foi reorganizada com destaque moderno em azul e preto, status de conexão e cartões de acesso rápido. Mantém navegação por controle remoto e toque, login persistente, player Media3 e retomada de reprodução.

Animes, Documentários e Infantil continuam dependendo da organização e dos nomes usados pelo provedor. Minha lista permanece como área reservada, sem persistência de favoritos nesta versão. A estabilidade de reprodução depende também do servidor, rede e dispositivo.

Versão do aplicativo: **3.1** (versionCode 31). O GitHub Actions gera o artefato Neon-Play-3.1-APK em cada push no branch de trabalho.
