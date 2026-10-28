# Fotos no apelo de desativação

## Intenção

Permitir que a pessoa escolha até três fotos pessoais para acompanhar sua mensagem na etapa de reflexão antes de desativar a proteção. As fotos são opcionais; a mensagem continua obrigatória.

## Abordagens

- **Referenciar fotos da galeria:** pouco armazenamento, mas as fotos podem desaparecer ou perder acesso.
- **Copiar fotos para o armazenamento privado do app:** mantém a experiência estável e privada; ocupa algum espaço. Escolhida, com cópias reduzidas.

## Experiência

- Na configuração inicial e em Configurações, a pessoa adiciona ou remove fotos. A contagem mostra o limite de três.
- A galeria do Android permite escolher uma ou várias fotos; o app aceita só os espaços restantes.
- Após a pausa, a mensagem aparece primeiro e as fotos aparecem abaixo, antes da decisão. Sem fotos, a tela atual continua igual.
- As fotos permanecem no aparelho, não são enviadas a servidor e são apagadas ao remover o item ou desinstalar o app.

## Restrições

- Importação e redução fora da thread principal para evitar travamentos.
- Arquivos inválidos não entram na lista. Uma falha não desativa a proteção.
- A escolha de fotos não muda as regras de espera, SafeSearch ou VPN.
