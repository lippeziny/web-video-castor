# Castor TV Receiver

Receptor local para vídeos enviados pelo Castor Browser, com builds para Samsung Tizen TV e LG webOS TV.

## Pareamento sem digitar no controle remoto

1. Conecte celular e TV à mesma rede Wi-Fi/sub-rede IPv4.
2. No Castor Android, abra um vídeo detectado e toque em **Transmitir → Receptor Castor**. O celular inicia a sessão local e abre o campo para digitar o PIN.
3. Abra o Castor Receiver na TV. Ele procura o celular automaticamente na rede local.
4. A TV gera um PIN temporário de **4 dígitos** e o exibe em tamanho grande na tela.
5. Digite esse PIN no aplicativo Castor do celular e toque em **Conectar**. A TV não solicita IP, PIN ou qualquer outro código pelo controle remoto.
6. Após a autorização no celular, a TV inicia a reprodução.

A descoberta consulta apenas `/discover` na porta TCP `43821`. A TV registra um identificador aleatório e seu PIN de quatro dígitos em `/register`. O celular valida o PIN localmente; a TV aguarda autorização consultando `/tv-session`. O PIN não é enviado de volta para o telefone e a sessão de mídia só é liberada depois da confirmação no Android. Seis tentativas incorretas bloqueiam novas tentativas por 60 segundos.

Não há campo de IP nem campo de PIN na interface da TV. O único controle de pareamento na televisão é **Procurar celular novamente**, caso a busca inicial falhe.

## Compatibilidade e limites

- Samsung Tizen usa a Samsung Network API para obter IP/máscara e AVPlay nativo quando disponível, com fallback para HTML5 Video.
- LG webOS tenta obter IP/máscara pelo Connection Manager e usa HTML5 Video.
- A descoberta automática funciona dentro da mesma sub-rede IPv4. Redes isoladas, VLANs diferentes, máscara muito ampla ou bloqueio de comunicação entre clientes podem impedir a busca.
- O transporte usa a rede Wi-Fi LAN existente. Não depende de internet, Chromecast ou espelhamento; Wi-Fi Direct não é usado.
- A TV precisa aceitar o codec/contêiner do fluxo. Compatibilidade depende do modelo, ano, codecs e firmware.
- DRM não é contornado. Streams protegidos podem impedir extração ou reprodução.
- Ainda é necessário validar em hardware físico Samsung Tizen e LG webOS.

## Pacotes

- `tizen/`: projeto web Tizen para abrir no Tizen Studio e assinar/empacotar como WGT.
- `webos/`: projeto webOS para empacotar como IPK usando `@webos-tools/cli`.
- `shared/`: interface e lógica comum.
