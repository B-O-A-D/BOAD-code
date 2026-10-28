# MVP — bloqueador de sites adultos para Android

## Objetivo

Ajudar uma pessoa a manter o bloqueio de sites adultos no próprio celular. Para desativar a proteção pelo aplicativo, ela lê uma mensagem que escreveu para si, espera 20 minutos e confirma a decisão.

Este documento descreve o produto e a divisão do trabalho. Ainda não há implementação.

## Decisões já tomadas

- Plataforma inicial: Android, com distribuição de APK para um pequeno grupo de testes.
- Linguagem prevista: Kotlin.
- Bloqueio inicial: sites adultos por uma lista pública de domínios, sem exigir cadastro manual de sites.
- Aplicativos adultos não serão bloqueados neste MVP.
- A pessoa escreve uma mensagem pessoal na configuração inicial. Fotos, diário, pontos e sequência ficam para depois.
- A espera para desativar é de 20 minutos.
- Após a espera, a proteção só é desativada mediante confirmação explícita.
- Ao confirmar, a pessoa escolhe entre uma data e hora de reativação automática ou reativação manual.

## Fluxo principal de desativação

| Estado | O que a pessoa vê ou faz | Estado da proteção |
| --- | --- | --- |
| Proteção ativa | Toca em **Pedir desativação**. | Ativa |
| Lembrete | Lê a mensagem pessoal e toca em **Iniciar espera** ou **Voltar**. | Ativa |
| Espera | Vê os 20 minutos restantes; pode cancelar o pedido. | Ativa |
| Espera concluída | Lê novamente a mensagem e escolhe **Manter proteção** ou **Continuar**. | Ativa |
| Escolha da duração | Seleciona **Até uma data e hora** ou **Até eu reativar** e confirma. | Ativa até a confirmação final |
| Proteção desativada | Vê claramente como e quando a proteção voltará. | Desativada |

**Regra central:** o fim do cronômetro nunca desativa a proteção sozinho.

### Casos que o fluxo precisa cobrir

- **Cancelar ou voltar:** a proteção continua ativa. Um novo pedido inicia uma nova espera.
- **Fechar o aplicativo:** o pedido de desativação continua registrado; abrir o app novamente mostra o estado correto. Mesmo que os 20 minutos tenham acabado, ainda é necessária a confirmação final.
- **Reiniciar o celular durante a espera:** a proteção deve continuar ativa. O app recupera o pedido e exige a confirmação final quando a espera terminar.
- **Escolher data e hora:** a data deve estar no futuro; ao chegar nela, a proteção volta automaticamente.
- **Escolher reativação manual:** a tela inicial deve deixar evidente que a proteção está desligada e oferecer **Ativar agora**.
- **Perder a permissão de bloqueio pelo Android:** o app deve mostrar **Proteção inativa** e explicar como restaurá-la. Não deve afirmar que sites estão bloqueados quando não estão.
- **Alterar a hora do celular:** a espera não deve poder ser concluída apenas adiantando o relógio. A solução técnica será definida na implementação.

## UI simples — rascunho das telas

Os textos abaixo são um primeiro rascunho de interface, não o visual final.

### 1. Configuração inicial

```text
Proteja seu tempo

Este aplicativo bloqueia sites adultos conhecidos.

Escreva uma mensagem para ler quando pensar em desligar a proteção:
[ Quero lembrar por que comecei...                         ]

[ Ativar proteção ]
```

### 2. Proteção ativa

```text
Proteção ativa                         ●

Sites adultos da lista estão bloqueados.
Mensagem pessoal: "Quero lembrar por que comecei..."

[ Pedir desativação ]
```

### 3. Início da espera

```text
Antes de decidir

"Quero lembrar por que comecei..."

A proteção continuará ativa durante os próximos 20 minutos.

[ Manter proteção ]       [ Iniciar espera ]
```

### 4. Espera em andamento

```text
Proteção ativa                         ●

Pedido de desativação em andamento
        18:42 restantes

Você pode desistir a qualquer momento.

[ Cancelar pedido ]
```

### 5. Espera concluída

```text
Os 20 minutos terminaram

"Quero lembrar por que comecei..."

A proteção ainda está ativa. Você quer continuar?

[ Manter proteção ]       [ Continuar ]
```

### 6. Duração da desativação

```text
Por quanto tempo deseja desativar?

( ) Até uma data e hora: [ selecionar ]
( ) Até eu reativar manualmente

[ Voltar ]                [ Confirmar desativação ]
```

### 7. Proteção desativada

```text
Proteção desativada                     ○

Volta em: 28/10/2026 às 08:00
ou
Volta quando você tocar em Ativar agora.

[ Ativar agora ]
```

## Divisão das tarefas

| Ordem | Tarefa | Entrega verificável |
| --- | --- | --- |
| 1 | Validar este fluxo e os textos das telas com pessoas do grupo de teste. | Regras de desativação sem ambiguidades. |
| 2 | Criar a estrutura do projeto Android em Kotlin. | APK mínimo que abre no emulador. |
| 3 | Implementar o estado da proteção e a mensagem pessoal salva localmente. | O app mostra o estado e recupera a mensagem após fechar e abrir. |
| 4 | Implementar a espera de 20 minutos e a confirmação final. | Cancelar, fechar ou reiniciar não desativa a proteção. |
| 5 | Implementar as duas formas de desativação e a reativação automática ou manual. | O status mostrado corresponde ao estado real. |
| 6 | Integrar o bloqueio de domínios com uma lista pública e atualizar a lista. | Sites de teste conhecidos são bloqueados automaticamente. |
| 7 | Testar falhas, permissões e reinicialização no emulador e depois no Galaxy S23. | Registro do que funciona, do que falha e dos limites do MVP. |
| 8 | Gerar o APK para o pequeno grupo de teste. | APK instalável e instruções curtas de instalação e feedback. |

## Critérios de aceite do MVP

- A pessoa consegue ativar a proteção sem digitar sites.
- Sites adultos conhecidos da lista de teste são bloqueados enquanto a proteção está ativa.
- A mensagem pessoal aparece antes da espera e novamente ao final dela.
- Nenhum pedido desativa a proteção antes de 20 minutos e da confirmação final.
- A proteção volta na data escolhida ou quando a pessoa a reativa manualmente.
- O aplicativo mostra claramente quando a proteção não está funcionando.
- Os testes no emulador e no S23 documentam as limitações reais do bloqueio.

## Fora do MVP

- Bloqueio de aplicativos.
- Cadastro manual de sites e sugestões compartilhadas entre usuários.
- Fotos, diário, sequência, pontos e conquistas.
- Versão para iPhone e publicação em lojas.

