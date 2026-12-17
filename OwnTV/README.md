# OwnTV — Neon Play Edition

Novo projeto Android TV/TV Box, mantido dentro do repositório `jullyus9/StreamingTV`, em uma pasta independente `OwnTV/` e na branch `owntv-neon-play`.

## Base escolhida

A referência principal de arquitetura e experiência de TV é [OwnTV](https://github.com/ahXN00/OwnTV), com seu projeto compartilhado [OwnTV_Core](https://github.com/ahXN00/OwnTV_Core). O objetivo é preservar a navegação D-pad-first e a estrutura de TV do OwnTV, aplicando a identidade Neon Play.

## Integrações planejadas

- OwnTV: shell Android TV, Compose for TV, navegação por controle remoto e arquitetura de reprodução.
- Neon Play/StreamingTV: fluxo Xtream já existente, identidade visual preta/azul e requisitos de produto definidos anteriormente.
- Referências técnicas adicionais: padrões de catálogo, cache, paginação e integração de fontes compatíveis, sempre respeitando as licenças de cada projeto.

## Requisitos do produto

- Android TV e TV Box como prioridade.
- Xtream Codes e M3U; credenciais armazenadas com segurança.
- TV ao vivo, filmes e séries, conforme conteúdo disponibilizado pelo servidor do usuário.
- Reprodução com Media3/ExoPlayer e mpv/fallback quando a integração estiver validada.
- Catálogo com carregamento progressivo, cache e paginação.
- Controle remoto: foco visível, navegação previsível e retorno consistente.
- Interface Neon Play: fundo escuro, acentos azuis, banners e detalhes cinematográficos.
- Entrega de APK e snapshot integral do código-fonte correspondente a cada compilação.

## Estado de integração — transparência

Este diretório registra o início do novo projeto e seus requisitos. **Ainda não contém a importação do código-fonte do OwnTV nem uma compilação instalável.** A integração real exige trazer e validar o aplicativo OwnTV e seu módulo OwnTV_Core, conferir as dependências/versões e preservar os avisos e obrigações da licença GPL-3.0. Nenhuma combinação com os demais projetos é declarada concluída neste commit.

## Licenças

OwnTV é distribuído sob GPL-3.0. Qualquer distribuição de uma obra derivada deve cumprir essa licença, inclusive disponibilização do código-fonte correspondente. A licença de cada outra dependência ou referência deverá ser verificada antes de incorporar código.
