# StreamingTV — projeto Android em desenvolvimento

Aplicativo Android com interface local em WebView. Identidade visual própria inspirada na organização de aplicativos de streaming, sem reutilizar marca ou imagens de terceiros.

## Implementado nesta versão do projeto
- Navegação HOME / FILMES / SÉRIES / KIDS / CANAIS.
- HOME com banners e fileiras demonstrativas.
- Categorias de filmes, séries e conteúdo infantil.
- Tela de configurações com entrada de URL M3U/M3U8 ou dados Xtream Codes.
- Ponte Android nativa para baixar e interpretar playlists M3U.
- Lista de canais carregada a partir da playlist e tentativa de reprodução pelo player HTML5 do Android WebView.
- Preferências de fonte armazenadas localmente no aparelho.
- Suporte a toque e navegação básica por controle remoto.

## Limitações conhecidas
- Catálogo de filmes/séries ainda usa dados demonstrativos; integração de catálogo e detalhes é uma etapa posterior.
- A reprodução depende do formato/codec suportado pelo WebView e pelo aparelho. Alguns fluxos HLS/TS podem exigir um player Android dedicado (Media3/ExoPlayer).
- A lista M3U deve ser de uma fonte que o usuário tenha autorização para acessar.
- O projeto ainda precisa ser compilado e testado em dispositivo real.

## Compilação
Abra a pasta no Android Studio com Android SDK 35 e JDK 17 ou superior. O plugin Android Gradle utilizado é 8.7.3 e o Kotlin 2.0.21.

Build > Build Bundle(s) / APK(s) > Build APK(s).

Application ID: `br.com.streamingtv` • Versão: `1.1` • Min SDK: 23.


## Compilar APK pelo GitHub Actions (sem instalar SDK no celular)
1. Crie um repositório no GitHub.
2. Envie para a raiz do repositório o conteúdo desta pasta (incluindo a pasta `.github`).
3. Abra a aba **Actions** e selecione **Build StreamingTV APK**.
4. Toque em **Run workflow** (ou aguarde a compilação automática após enviar os arquivos).
5. Quando o trabalho terminar com sucesso, abra a execução e baixe o artefato **StreamingTV-debug-apk**.
6. Extraia o ZIP do artefato para obter `app-debug.apk` e instale no Android.

O workflow instala Gradle 8.9 e Android SDK 35 temporariamente no runner do GitHub. Isso não instala essas ferramentas no seu celular. O primeiro build pode levar alguns minutos.


## Neon Play 1.8 — fluxo de inicialização
- Uma única abertura estática (`app/src/main/assets/intro-static.svg`), sem splash duplicada no Android nativo.
- Após a abertura, exibir sempre a tela de conexão; credenciais salvas são pré-preenchidas e só são gravadas após autenticação bem-sucedida.
- Identidade azul/preto, capas moderadamente compactas e nomes completos sem truncamento.
- Fonte Android/HTML canônica: `app/src/main/assets/index.html` e `app/src/main/java/br/com/streamingtv/MainActivity.kt`.
