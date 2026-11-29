# Castor TV Receiver

Receptor local para vídeos enviados pelo Castor Browser, com builds web para Samsung Tizen TV e LG webOS TV.

## Como parear

1. Instale e abra o Castor Receiver na TV.
2. No Castor para Android, abra um vídeo detectado e toque em Transmitir → Receptor Castor (Tizen / webOS).
3. O celular exibirá um endereço local e um PIN de seis dígitos.
4. Digite o endereço e o PIN na TV. Mantenha os aparelhos na mesma rede Wi-Fi.
5. A TV recebe o endereço de mídia do proxy local do celular e reproduz o fluxo diretamente.

O telefone não envia a imagem da tela. Ele serve o fluxo de mídia com os cabeçalhos necessários (Referer/Cookies) e entrega os comandos de reprodução ao receptor.

## Compatibilidade e limites

- Samsung Tizen usa AVPlay nativo quando disponível, com fallback para HTML5 Video; LG webOS usa HTML5 Video. Ambos têm controles por teclado/controle remoto.
- MP4/H.264 e HLS dependem dos codecs e da versão do sistema da TV. No Tizen, AVPlay amplia o suporte a fluxos adaptativos compatíveis, incluindo HLS/DASH.
- HEVC, MKV, DASH e formatos não suportados nativamente não são garantidos; a transcodificação pode ser adicionada via servidor Castor remoto.
- DRM não é contornado. Streams protegidos podem impedir extração ou reprodução.
- O pareamento usa IP + PIN na rede local. Não depende de internet, Chromecast ou espelhamento.
- Esta implementação usa Wi-Fi LAN existente. Wi-Fi Direct não é ativado automaticamente: apps web de Tizen/webOS não têm API padrão para descobrir e receber sessões Wi-Fi Direct.
- O projeto ainda precisa ser validado em hardware físico. A compatibilidade final depende do modelo/ano, codecs e firmware da TV.

## Pacotes

- `tizen/`: projeto web Tizen para abrir no Tizen Studio e assinar/empacotar como WGT.
- `webos/`: projeto webOS para empacotar como IPK usando `@webos-tools/cli`.
- `shared/`: interface e lógica comum.

## Nota de design

A interface usa controles grandes, foco para D-pad e painéis escuros translúcidos, inspirados no estilo glass do REX Player. O código e recursos do REX Player não são incorporados; o projeto continua independente.
