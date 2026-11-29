Projeto web para Samsung Tizen TV.

## Pareamento
O receptor localiza o Castor Android na mesma sub-rede IPv4. A TV gera e mostra um PIN temporário de quatro dígitos em destaque. O usuário digita esse PIN no aplicativo Castor do celular para autorizar a reprodução. A interface da TV não contém campos de IP ou PIN e não exige digitação de códigos no controle remoto.

A descoberta usa a Samsung Network API (`webapis.network.getIp()` e `getSubnetMask()`). O telefone hospeda a ponte local na porta TCP `43821`; a TV registra o identificador e o PIN, e aguarda a autorização do Android.

## Empacotamento
Abra este projeto no Tizen Studio como aplicação Web. O GitHub Actions gera `Castor-Receiver-Samsung-unsigned.wgt` e o projeto completo para Tizen Studio. Para instalação em uma TV Samsung física, assine o pacote com certificado de desenvolvedor compatível com o DUID da TV.
