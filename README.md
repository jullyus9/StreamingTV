# Neon Play 2.0.1

Nova versão baseada na branch `neon-play-2.0-backup`, com identidade Cinema Premium em preto, azul elétrico e ciano.

## Mudanças desta versão
- Menu lateral vertical para navegação por controle remoto e toque.
- Identificação visual Neon Play 2.0.1.
- Persistência antecipada do catálogo de filmes antes da consulta de séries.
- Mantidas autenticação Xtream, reprodução Media3, detalhes, temporadas e progresso de reprodução.

## Desempenho
O catálogo de filmes passa a ser salvo antes da consulta de séries, reduzindo a chance de perder a seção de filmes por falha ou demora no endpoint de séries. A velocidade ainda depende da resposta do servidor e precisa ser validada em dispositivos e listas reais.

## Compilação
GitHub Actions executa testes unitários e `gradle assembleDebug`; o APK é publicado como artefato da execução.

## Ajustes de fluidez e catálogo
- Login abre a tela inicial assim que a autenticação é validada; TV, filmes e séries continuam sendo carregados em segundo plano.
- Em acessos seguintes, a tela inicial abre imediatamente com o catálogo salvo localmente enquanto a atualização ocorre.
- Capas menores (até cerca de 400 px no lado maior na decodificação), cache de imagens reduzido e bitmaps RGB_565 para diminuir consumo de memória.
- Capas compactas nas prateleiras e grades, com título completo embaixo e quebra de linha.
- Mantidos foco azul, proporções das imagens, navegação por controle remoto e identidade preta/azul.
