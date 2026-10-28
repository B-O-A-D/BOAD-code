# Configurações, mensagem, data e horário

## Objetivo

Reproduzir as telas enviadas de Configurações, Editar mensagem, erro de mensagem vazia, Seletor de data e Seletor de horário. Manter VPN, SafeSearch e seleção de desativação com prazo.

## Abordagem

- Continuar com uma Activity e Views/XML. Incluir uma superfície auxiliar em tela cheia sobre o fluxo principal.
- Configurações e editor deixam de ser AlertDialogs. O SafeSearch conserva espera própria e confirmação, com controles adicionais quando há pedido pendente.
- Data e hora passam por duas telas dedicadas. Calendário local navegável e campos numéricos de hora/minuto compõem uma data futura; a proteção segue ligada até a confirmação final na tela de duração.
- O fluxo principal e o armazenamento da mensagem permanecem como estão.

## Tarefas

1. Criar política testável de composição/validação de data e hora; testar datas inválidas, ano bissexto e futuro.
2. Criar layout auxiliar, estados visuais, botões e calendários para as quatro telas.
3. Adaptar MainActivity para navegar entre telas, validar/salvar mensagem, mostrar espera do SafeSearch e selecionar data/hora.
4. Compilar, executar testes e percorrer os caminhos no emulador, inclusive erros e retorno à proteção ativa.

## Critérios

- Editor impede mensagem vazia e aceita até 2.000 caracteres sem mudar o estado da VPN.
- SafeSearch desligado com VPN ativa exige espera e confirmação; sem VPN muda imediatamente.
- Data e hora inválidas ou passadas não são aceitas. A data escolhida aparece na duração e só desativa após confirmação final.
- Voltar e Cancelar não desligam a proteção nem salvam rascunhos de data/hora.
