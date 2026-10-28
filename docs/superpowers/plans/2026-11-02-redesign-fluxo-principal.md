# Redesign do fluxo principal

## Objetivo

Reproduzir as cinco telas enviadas pelo usuário no app Android existente: proteção ativa, pausa, mensagem pessoal, escolha da duração e proteção desativada. Preservar a lógica de VPN, espera, SafeSearch, armazenamento e autorização do Android.

## Decisões

- Continuar com Kotlin e Views/XML, sem dependências novas.
- Usar um cabeçalho comum e conteúdo por estado. Ações ficam no rodapé; conteúdo central pode rolar em telas pequenas.
- Ao terminar a espera, mostrar a mensagem em tela inteira. `READY_TO_DISABLE` tem duas etapas de UI: mensagem e duração.
- Tela inicial, ativação e erro continuam funcionais, usando o mesmo padrão visual. Configurações ficam para a próxima etapa do redesign.
- O cronômetro segue em 20 segundos para teste; o valor de produção planejado é 20 minutos.

## Tarefas

1. Criar cores, fundos, ícones e tipografia da referência; ajustar o cronômetro circular.
2. Refazer `activity_main.xml` com as telas de estado e o rodapé comum.
3. Adaptar `MainActivity.render` para os painéis, resumo do SafeSearch, mensagem em tela inteira, escolha da duração e aviso da proteção desativada.
4. Compilar e executar testes existentes. Instalar no emulador e conferir as telas principais por captura.

## Critérios de aceite

- O fluxo ativo → pausa → mensagem → duração → desativado segue as imagens e não desativa a VPN antes da confirmação final.
- Cancelar na pausa ou manter proteção nas etapas seguintes preserva o filtro.
- O estado desligado oferece ativação imediata; data futura continua validada.
- As demais telas do MVP ainda permitem configurar mensagem, pedir VPN e recuperar erro.
