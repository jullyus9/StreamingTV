# Neon Play 3.8 — Redesign Total

Baseado na linha Neon Play 3.7, preservada na branch `backup/neon-play-3.7-before-total-redesign`.

## Navegação e identidade
- Identidade azul e preta mantida e refinada.
- Navegação por telas independentes para TV ao vivo, filmes e séries.
- Categorias em barra lateral fixa, compacta e com foco visível.
- Primeira categoria de cada seção carregada automaticamente.
- Conteúdo das demais categorias carregado sob demanda.
- Listas de canais e catálogo com foco e seleção por controle remoto.
- Tratamento de categorias vazias e falhas de carregamento.

## Reprodução
- Player nativo Media3/ExoPlayer mantido.
- Tentativas alternativas de extensão para filmes e episódios quando a primeira URL falha.
- Maior tolerância de conexão e buffer.
- Mantida retomada de filmes e episódios e troca de canais ao vivo.

## Preservado
- Login Xtream Codes e credenciais salvas de forma segura.
- Cache de catálogo e capas, detalhes de filmes, temporadas e episódios.
- Identificação de pacote: `br.com.neonplay`.

## Versão
- `versionName = 3.8`
- `versionCode = 38`

## Artefatos
O GitHub Actions compila o APK Debug e cria um ZIP do código-fonte exato do commit que foi compilado. Ambos são publicados como artefatos da mesma execução.
