# Castor Android Browser 3.0

Navegador Android (Java + WebView + Media3/ExoPlayer) com detecção de vídeos, fila de reprodução e bloqueio de anúncios, pop-ups e redirecionamentos.

## Interface (baseada no desenho)

- **Barra superior:** endereço/pesquisa · contador de abas (abre o seletor de abas) · engrenagem (painel *Block ADS*).
- **Barra inferior:** ☰ histórico + fila · 🌐 navegador · ▶ vídeos encontrados no site (com contador).
- **Painel Block ADS:** chaves *Popup*, *Redirect* e *Ads* (todas ligadas por padrão), botão **Force search** (força a busca de vídeos na página), modo desktop e engrenagem de **mais configurações**.
- **Página inicial** com atalhos de serviços (Google, YouTube, Prime Video etc.).
- **Aviso de bloqueio:** mostra o link com **Abrir** / **Ignorar**; some em 3 s (configurável de 0 a 15 s; 0 = fica até escolher).

## Novidades da 3.0

Redesign completo da interface (temas Sistema/Claro/Escuro/AMOLED, 9 cores de destaque, barra inferior flutuante, painéis deslizantes, favoritos, botão flutuante de vídeos e nova tela de configurações com busca). Detalhes em `android/CHANGELOG-3.0.0.md`.

## Novidades da 2.1

- **Cast nativo (sem Google SDK):** descobre TVs **DLNA/UPnP** (SSDP) e **Chromecast** (mDNS + protocolo CASTV2) na rede Wi-Fi. Botão **Cast** em cada vídeo achado, no menu ⋯ e dentro do player; há também **Adicionar por IP** quando a descoberta não funciona. Depois de enviar, abre um controle com play/pause, ±10 s, barra de posição e parar.
- **Proxy local do app:** a TV não manda Referer, cookies nem User-Agent, então o app serve o vídeo para ela (reescrevendo playlists HLS). Ligado por padrão em *Configurações → Transmissão*; um serviço em primeiro plano mantém o app vivo durante a transmissão.
- **Servidor Castor remoto (opcional):** em *Configurações → Transmissão* informe a URL e o token do `castor api-server` (porta 8411 por padrão) que roda num PC/NAS/Docker da mesma rede. As TVs dele aparecem na lista como “via servidor Castor”; para players embutidos o servidor faz a extração, a conversão com ffmpeg e a queima de legendas.
- **Continuar de onde parou:** a posição é salva pelo **endereço da página** (sem fragmento, `www.` e parâmetros de rastreio), então vale mesmo que o link do vídeo mude. Só salva vídeos com mais de 1 min, não ao vivo, e apaga ao chegar no fim. Vale para o player interno e para o cast.
- **Abas salvas:** as abas abertas voltam ao reabrir o app (a aba ativa carrega na hora; as outras só quando você abrir).

## Como compilar no GitHub

1. Copie `android/`, `.github/workflows/build-android-apk.yml` e este arquivo para a raiz do repositório e faça commit.
2. Vá em **Actions → Build Castor Android APK → Run workflow**.
3. Ao terminar, baixe o artefato `castor-android-debug-apk` e instale o `castor-android-debug.apk`.

Requisitos do build: JDK 17, Gradle 8.13, Android SDK 36 (o workflow já configura tudo).

## Como funciona

- **Detecção de vídeo:** intercepta as requisições da WebView e varre a página (tags video/source, links, meta og:video, scripts, iframes do mesmo domínio). Reconhece MP4, HLS (m3u8), DASH (mpd), WebM, MKV, MOV, FLV e áudio.
- **Force search:** varre a página de novo, tenta iniciar os players em mudo para revelar a fonte e lista players embutidos (iframes de outro domínio) para você abrir.
- **Player interno:** ExoPlayer com fila, próximo/anterior, envia Referer da página original e entra em picture-in-picture.
- **Bloqueio:** domínios de anúncios/rastreadores (lista embutida + regras `||dominio^` do EasyList/EasyPrivacy baixadas na primeira abertura e atualizadas a cada 24 h), CSS cosmético, bloqueio de `window.open`/pop-ups, de redirecionamentos sem toque do usuário para outro site e de abertura automática de apps.

## Limitações conhecidas

- Não contorna DRM. Sites como Prime Video/Netflix e vídeos `blob:` sem link direto não podem ser extraídos.
- O servidor Go original do Castor (api/media/scraping) **não** roda dentro do app: ele depende de Chrome e ffmpeg, que não existem no Android. Use a opção de servidor remoto acima.
- Cast: o app envia o link do vídeo (via proxy) e a TV decodifica. Formatos que a TV não suporta (ex.: MKV/HEVC em algumas) não são convertidos no modo nativo; só o servidor remoto converte. O cast não foi testado em hardware real.
- A descoberta de TVs não atravessa VLANs/sub-redes; celular e TV precisam estar na mesma rede.
- Gera APK de depuração (sem assinatura de release).
- O código foi escrito sem compilar neste ambiente: se o build do GitHub acusar erro, envie o log para correção.


## Receptor para TVs Samsung Tizen e LG webOS

O Castor inclui um receptor de TV independente em tv-receiver/.

1. Instale o app Castor Receiver na TV (Samsung Tizen ou LG webOS).
2. Na lista de transmissão do Castor Android, selecione Receptor Castor (Tizen / webOS).
3. Digite na TV o endereço local e o PIN mostrados pelo celular.
4. O celular serve o fluxo pelo proxy local; a TV reproduz o vídeo no player próprio e aceita play/pause/seek enviados pelo celular.

O receptor usa HTML5 Video e depende dos codecs suportados pela geração da TV. O emparelhamento é manual por IP + PIN na mesma rede Wi-Fi; não é espelhamento e não exige internet. Wi-Fi Direct não é usado como transporte universal, pois apps web de Tizen/webOS não têm uma API padrão para descobrir e receber sessões Wi-Fi Direct.

Consulte tv-receiver/README.md para empacotamento e instalação. O workflow Build Castor TV Receivers gera o pacote IPK do webOS e o projeto Tizen pronto para ser assinado no Tizen Studio.
