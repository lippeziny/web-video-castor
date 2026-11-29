# Castor TV Receiver

Receptor local para vídeos enviados pelo Castor Browser, com builds web para Samsung Tizen TV e LG webOS TV.

## Como parear

1. Conecte celular e TV à mesma rede Wi-Fi.
2. No Castor para Android, abra um vídeo detectado e toque em Transmitir → Receptor Castor.
3. O celular inicia a sessão local e mostra um PIN de **4 dígitos**.
4. No Castor Receiver da TV, toque em **Encontrar celular automaticamente**. O app consulta o IP e a máscara da própria TV, procura o serviço Castor na sub-rede local e preenche o endereço do telefone.
5. Digite o PIN exibido no celular e conecte. O endereço pode ser informado manualmente como alternativa.

A descoberta consulta apenas `/discover` na porta TCP `43821`. Essa rota retorna o identificador do serviço, a versão e o estado ativo; não revela PIN, sessão ou URL de mídia. A sessão e os comandos continuam protegidos pelo PIN. Após seis tentativas incorretas originadas do mesmo IP, novas tentativas desse IP são bloqueadas por 60 segundos.

O telefone não envia a imagem da tela. Ele serve o fluxo de mídia com os cabeçalhos necessários (Referer/Cookies) e entrega os comandos de reprodução ao receptor.

## Compatibilidade e limites

- Samsung Tizen usa a Samsung Network API para obter IP/máscara e AVPlay nativo quando disponível, com fallback para HTML5 Video.
- LG webOS tenta obter IP/máscara pelo Connection Manager e usa HTML5 Video.
- MP4/H.264 e HLS dependem dos codecs e da versão do sistema da TV. O suporte a outros formatos/fluxos depende do player nativo e do firmware.
- DRM não é contornado. Streams protegidos podem impedir extração ou reprodução.
- A descoberta automática funciona dentro da mesma sub-rede IPv4. Redes isoladas, VLANs diferentes, máscara muito ampla ou bloqueio de comunicação entre clientes podem impedir a busca; nesses casos use o endereço manual.
- O pareamento usa Wi-Fi LAN existente. Não depende de internet, Chromecast ou espelhamento. Wi-Fi Direct não é usado como transporte.
- O projeto ainda precisa ser validado em hardware físico. A compatibilidade final depende do modelo/ano, codecs e firmware da TV.

## Pacotes

- `tizen/`: projeto web Tizen para abrir no Tizen Studio e assinar/empacotar como WGT.
- `webos/`: projeto webOS para empacotar como IPK usando `@webos-tools/cli`.
- `shared/`: interface e lógica comum.

## Nota de design

A interface usa controles grandes, foco para D-pad e painéis escuros translúcidos, inspirados no estilo glass do REX Player. O código e recursos do REX Player não são incorporados; o projeto continua independente.
