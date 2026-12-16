# Neon Play 1.5

Reformulação visual para TV Box e Smart TV, mantendo a conexão Xtream Codes e o player Media3.

## Interface
- Tela inicial cinematográfica com banner alternando entre até três filmes e três séries retornados pelo servidor.
- Navegação superior: Início, TV ao vivo, Filmes e Séries.
- Categorias laterais exibidas somente dentro das áreas de conteúdo.
- Catálogo com capas, foco visual para controle remoto e tela de detalhes com imagem, metadados, sinopse e ação principal.
- Séries com seleção de temporadas e lista de episódios.
- Retorno da tela de detalhes para a navegação principal.

## Dados e imagens
O aplicativo utiliza os campos de capa, backdrop, sinopse, ano e classificação fornecidos pela API Xtream. Se o provedor não enviar esses campos, a interface informa que a sinopse não foi fornecida e a imagem pode ficar sem preenchimento. Os banners usam os três primeiros filmes e as três primeiras séries retornados pelo catálogo; não há métrica de popularidade no endpoint usado, portanto não se afirma que sejam os mais acessados.

## Build
GitHub Actions executa testes e gera o APK Debug em cada push para main. O artefato fica na aba Actions por 90 dias.
