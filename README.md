# Neon Play 3.6

Versão baseada na linha Neon Play 3.5 Premium Navigation, incorporando validação de conexão Xtream e melhorias de desempenho do catálogo.

## Melhorias desta versão
- Grade de filmes e séries virtualizada com GridView: somente os itens visíveis/próximos são instanciados.
- Lista de TV ao vivo virtualizada com ListView.
- Carregamento de capas em fila separada das requisições de catálogo.
- Cache de capas limitado por LruCache e descarte sob pressão de memória.
- Limite de tamanho de resposta HTTP para evitar respostas excessivas.
- Validação e normalização do endereço do servidor.
- Diagnóstico mais claro para erros HTTP, respostas vazias e respostas HTML no lugar da API Xtream.
- Títulos completos nas capas, com quebra de linha.

## Identificação
- applicationId: br.com.neonplay
- versionName: 3.6
- versionCode: 36

## Compilação e entregas
O workflow GitHub Actions compila o APK Debug e publica também um ZIP com o código-fonte exato do mesmo commit.
