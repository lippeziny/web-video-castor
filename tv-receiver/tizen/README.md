Projeto web para Samsung Tizen TV.

## Descoberta automática
O receptor usa a Samsung Network API (`webapis.network.getIp()` e `getSubnetMask()`) para identificar a sub-rede da TV. Ao selecionar **Encontrar celular automaticamente**, verifica a porta TCP `43821` na sub-rede IPv4 e preenche o endereço do Castor encontrado. O pareamento continua protegido por PIN de quatro dígitos.

## Empacotamento
Abra este projeto no Tizen Studio como aplicação Web. O GitHub Actions também gera `Castor-Receiver-Samsung-unsigned.wgt` para teste/assinatura posterior. Para instalação em uma TV Samsung física, assine o pacote com um certificado de desenvolvedor compatível com o DUID da TV; o WGT não assinado não equivale a um pacote de distribuição instalável.
