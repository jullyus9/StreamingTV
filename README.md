# Neon Play 3.0 — interface renovada

Abertura estática imediata com marca Neon Play; login somente no primeiro acesso. Nos acessos seguintes, reconexão automática e entrada direta na página inicial quando autenticado. Login redesenhado, credenciais protegidas pelo Android Keystore quando disponível. Após autenticar, pré-carrega categorias e listas de TV ao vivo, filmes e séries. Navegação: Início, TV ao vivo, Filmes, Séries, Animes, Documentários, Infantil, Minha lista, Buscar e Configurações. Interface azul/preta com foco visual para controle remoto e toque. Player Media3 com buffer e timeouts; retomada de filmes e episódios com posição salva periodicamente.

Animes, Documentários e Infantil são filtrados por palavras-chave nos nomes do provedor; a disponibilidade depende da organização do catálogo do servidor. Minha lista é uma área reservada e ainda não salva favoritos. A estabilidade ao vivo também depende do servidor, da rede, do bitrate e do dispositivo. O buffer precisa de validação em aparelhos e redes reais.

GitHub Actions compila o APK em cada push neste branch. Baixe o artefato Neon-Play-3.0-APK na execução concluída.