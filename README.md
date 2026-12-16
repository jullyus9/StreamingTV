# Neon Play 2.0

Nova versão baseada na branch `neon-play-1.9`, com identidade Cinema Premium em preto, azul elétrico e ciano.

## Mudanças desta versão
- Menu lateral vertical para navegação por controle remoto e toque.
- Identificação visual Neon Play 2.0.
- Persistência antecipada do catálogo de filmes antes da consulta de séries.
- Mantidas autenticação Xtream, reprodução Media3, detalhes, temporadas e progresso de reprodução.

## Desempenho
O catálogo de filmes passa a ser salvo antes da consulta de séries, reduzindo a chance de perder a seção de filmes por falha ou demora no endpoint de séries. A velocidade ainda depende da resposta do servidor e precisa ser validada em dispositivos e listas reais.

## Compilação
GitHub Actions executa testes unitários e `gradle assembleDebug`; o APK é publicado como artefato da execução.
