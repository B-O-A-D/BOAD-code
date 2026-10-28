# B.O.A.D — estado atual, funcionamento e briefing para redesign

Atualizado em 02/11/2026, a partir do código atual. Este documento descreve um protótipo em desenvolvimento, não um produto totalmente validado.

## 1. Pedido para a IA de design

O fluxo principal e as telas auxiliares do B.O.A.D usam o redesenho claro do Figma: proteção ativa, pausa, mensagem pessoal, escolha da duração, proteção desativada, Configurações, edição de mensagem e seleção de data e horário. Preservar as regras descritas aqui.

Preferência atual: tema claro, cartões brancos, fundo quase branco, verde discreto para proteção ativa e âmbar para proteção inativa. A mensagem pessoal deve ter grande presença no momento da decisão de desativar. Evitar culpabilização ou pressão genérica: a mensagem é escrita pelo próprio usuário.

Entregar propostas de todas as telas, estados de carregamento, erros, diálogos, componentes e navegação. Não acrescentar recursos fictícios como conta, estatísticas, assinatura ou diário como se já existissem. Sugestões novas devem ser identificadas separadamente.

## 2. Produto e público

Aplicativo para uma pessoa que escolhe bloquear sites adultos no próprio Android e deseja uma pausa antes de desativar esse bloqueio. O próprio usuário configura e controla o app.

O diferencial é o fluxo de desativação: pedir, esperar, ler um lembrete pessoal e confirmar explicitamente. O fim da espera nunca desliga a proteção sozinho.

- Plataforma atual: Android.
- Distribuição atual: APK debug para testes, sem Play Store.
- Nome visual e nome do aplicativo instalado: B.O.A.D.
- Sem conta, login ou backend.
- Espera atual: **20 minutos**.

## 3. Funcionalidades existentes

### Bloqueio de sites

- VPN local baseada em `VpnService`.
- Filtro de consultas DNS UDP/IPv4.
- Lista embutida StevenBlack porn-only, com cerca de 76 mil domínios no snapshot integrado.
- Bloqueia domínio exato e seus subdomínios; não usa correspondência por simples substring.
- Responde NXDOMAIN aos domínios bloqueados; encaminha consultas permitidas ao resolvedor 1.1.1.1 por socket protegido da VPN.
- Lista carregada automaticamente, sem cadastro manual de sites.
- Não há atualização automática da lista nesta versão.

### Mensagem pessoal

- Obrigatória na configuração inicial.
- Texto livre de até 2.000 caracteres; vazio não é aceito.
- Pode ser editada em Configurações.
- Salva no aparelho em SharedPreferences privado, sem envio a um servidor do app.
- **Não deve aparecer na tela inicial, durante a contagem nem duplicada na seleção de duração.**
- Aparece em tela dedicada após a espera, antes de continuar com a desativação. Também aparece na confirmação para desligar o SafeSearch com proteção ativa.

### Desativação da proteção

- Pedido inicia espera monotônica de 20 minutos.
- Proteção permanece ativa durante a espera e após o término, até confirmação final.
- Pedido pode ser cancelado.
- Após ler a mensagem, usuário escolhe desativação manual ou até data/hora futura.
- Data ausente, presente ou passada é recusada.
- Pode reativar pelo botão a qualquer momento.

### SafeSearch

- Ligado por padrão, com interruptor em Configurações.
- Implementado por respostas DNS para o VIP de SafeSearch do Google.
- Cobertura atual: google.com, www.google.com, google.com.br, www.google.com.br, google.pt e www.google.pt.
- Com proteção ativa: desligar exige pedido, espera, mensagem e confirmação. Interruptor deve continuar mostrando ligado até confirmação.
- Com proteção inativa: pode ligar/desligar imediatamente, inclusive em estado de erro/ausência de VPN.
- Ligar é sempre imediato.
- Preferência de SafeSearch é separada do bloqueio de domínios adultos.
- Com a VPN desligada, a preferência pode ser alterada, mas o app não aplica o filtro DNS naquele momento.
- Pode ocultar imagens educativas sobre anatomia e saúde; explicar isso na configuração.

## 4. Arquitetura de telas atual

Existe **uma Activity**, `MainActivity`, com layout XML e blocos que mudam de visibilidade. Não há várias Activities de produto, abas ou navegação por rotas. Configurações, edição, calendário e horário são superfícies internas em tela cheia. O consentimento da VPN e a confirmação final do SafeSearch usam diálogos do Android.

### Camada A — tela principal por estado

Cabeçalho comum: B.O.A.D à esquerda e botão de Configurações somente com ícone à direita, com descrição acessível. “Operação local” foi removido visualmente.

| Estado interno | Apresentação atual | Ações |
|---|---|---|
| `SETUP_REQUIRED` | “Uma pausa começa com uma intenção”, explicação, campo de mensagem | Ativar proteção; Configurações |
| Ativando (flags da Activity) | “Ativando proteção…”, aguardar confirmação da VPN | Botão principal desabilitado; cliques repetidos ignorados |
| `PROTECTED` | Escudo verde, título “Sua proteção está ativa”, resumo de filtro adulto e SafeSearch | Pedir desativação; Configurações |
| `WAITING` | “Um tempo para você”, cronômetro circular e proteção ainda ativa | Cancelar pedido; Configurações |
| `READY_TO_DISABLE` | Primeiro, tela inteira com mensagem pessoal; ao continuar, tela de escolha da duração | Manter proteção ou confirmar desativação |
| `DISABLED_MANUAL` | Aviso âmbar, “Proteção desativada” | Ativar agora; Configurações |
| `DISABLED_UNTIL` | Aviso âmbar, data/hora de término da desativação | Ativar agora; Configurações |
| `PROTECTION_ERROR` | Aviso âmbar, “Proteção inativa”, orientação de recuperação | Restaurar proteção; Configurações |

Importante: “desativada por escolha” e “inativa por erro” são situações diferentes e precisam de textos claros.

### Camada B — consentimento de VPN do Android

Diálogo do sistema quando falta autorização. O usuário aceita ou recusa. O app só deve indicar proteção ativa quando existe túnel confirmado. Recusa leva a proteção inativa com orientação.

### Camada C — Configurações

Tela clara com conteúdo rolável e cartões:

1. **Sua mensagem pessoal:** descrição e botão “Editar mensagem”. Não exibir a mensagem como conteúdo da tela principal.
2. **SafeSearch do Google:** interruptor, descrição, estado atual e contagem quando existe pedido pendente.

O botão Concluir retorna ao fluxo principal. Se houver pedido pendente para desligar o SafeSearch, o cartão apresenta a contagem, Cancelar pedido e Ler mensagem e confirmar (habilitado após a espera).

### Camada D — edição da mensagem

Tela aberta a partir de Configurações. Campo preenchido com a mensagem atual, limite de 2.000 caracteres e contador; botões Salvar mensagem e Cancelar. Uma mensagem vazia mantém a tela aberta e mostra borda e aviso vermelhos. Salvar altera apenas a mensagem, preservando modo, VPN e espera.

### Camada E — mensagem antes de desativar a proteção

Implementação atual: tela dedicada com título “Você escreveu isso para este momento”, mensagem em cartão e ações “Manter minha proteção” e “Continuar para desativar”. Continuar apenas abre a escolha da duração; não desliga a VPN. A etapa visual é uma flag da Activity, restaurada durante recriação da tela, mas não faz parte do estado persistido do bloqueio.

### Camada F — duração da desativação

Após a mensagem: opções exclusivas “Até eu ativar novamente” e “Até uma data e hora”. A segunda revela botão de seleção e data escolhida. Confirmar desativação desliga o serviço; Manter proteção cancela o pedido.

### Camadas G e H — data e hora

Primeiro uma tela com calendário e navegação por mês; depois, uma tela com campos de hora e minuto. A escolha precisa formar um instante futuro. Data ou horário inválido mostra erro junto aos botões, sem desligar a proteção. Confirmar o horário retorna à tela de duração, onde a desativação ainda exige confirmação final. Voltar e Cancelar não desativam a VPN.

### Camada I — confirmação do SafeSearch

Após sua espera própria, diálogo “Desativar filtro de buscas?” com a mensagem pessoal e indicação de que o bloqueio adulto continua ativo. Ações Manter filtro e Confirmar desativação. Com proteção inativa essa camada e a espera são dispensadas.

### Camada J — notificação persistente

Notificação de serviço em primeiro plano: “Filtro DNS ativo”, com ação de abrir o app. É uma superfície do Android, não uma tela interna.

## 5. Cronômetro circular

- Implementado em View nativa desenhada no Canvas (`ReflectionTimerView`).
- Arco verde sobre trilho cinza claro.
- Centro: “TEMPO PARA REFLETIR”, tempo em MM:SS e “restantes da pausa”.
- Atualiza uma vez por segundo; arco representa fração restante.
- Durante WAITING o cronômetro ocupa o centro da tela, com o título “Um tempo para você”. A ação de cancelar fica no rodapé.

## 6. Fluxos completos

### Primeira ativação

Configuração → escrever mensagem → Ativar proteção → consentimento Android (se necessário) → Ativando → Proteção ativa ou erro recuperável.

### Desativação

Proteção ativa → Pedir desativação → Contagem → Mensagem pessoal → Continuar → escolher duração → Confirmar desativação → Proteção desativada.

Cancelar durante contagem ou escolher manter proteção retorna ao estado protegido. A VPN continua ativa até a confirmação final.

### Reativação

Desativada → Ativar agora → consentimento se necessário → Ativando → Proteção ativa. Esse fluxo foi percorrido no emulador; ainda precisa de validação ampla no aparelho físico.

### SafeSearch

Configurações → tentar desligar interruptor → se VPN ativa, aguardar e confirmar mensagem → SafeSearch desligado. Se VPN inativa, mudança imediata. Religar sempre imediato.

## 7. Persistência e ciclo de vida

- Estado, mensagem, início da espera, data de reativação e SafeSearch ficam no aparelho.
- Espera usa `elapsedRealtime`, não relógio de parede.
- Fechar/reabrir no mesmo boot mantém o início registrado.
- Marcador de boot detecta reinício; espera pendente ou já liberada pode ser reiniciada por segurança.
- A data e hora escolhidas usam o fuso e relógio do aparelho e são salvas como um instante absoluto. Alterar o relógio manualmente pode antecipar ou adiar a reativação.
- Data vencida reativa ao abrir/retornar ao app ou após um novo boot; não existe alarme para reativar com o app fechado enquanto o aparelho permanece ligado.
- Após `BOOT_COMPLETED` ou atualização do APK, a VPN reinicia automaticamente se a proteção estava ativa ou se uma desativação agendada venceu. A desativação manual e a data futura continuam respeitadas.
- O reinício automático ocorre após o primeiro desbloqueio em aparelhos que protegem o armazenamento com credenciais. Revogação da autorização VPN impede a reconexão automática e gera proteção inativa.
- VPN ausente/revogada deve produzir proteção inativa, sem status ativo falso.
- Não prometer que o app impede desinstalação ou desligamento da VPN pelas configurações Android.

## 8. Limitações reais que o design precisa respeitar

- Não é bloqueio abrangente de todo conteúdo adulto.
- DoH, DoT/DNS privado, DNS TCP, IP direto e mecanismos próprios de navegador podem contornar o filtro atual.
- Imagens e conteúdo em plataformas compartilhadas não são classificados individualmente pelo app.
- SafeSearch depende das consultas passarem pela VPN e dos domínios cobertos.
- Consultas permitidas são enviadas a um resolvedor externo: não dizer que nenhum dado DNS sai do aparelho.
- Não há métricas de sites bloqueados, tempo de uso, sequências ou histórico de navegação implementados.
- Houve ANR durante testes; atualizações da contagem foram simplificadas e gravação de estado passou a usar apply. A ausência definitiva de travamentos ainda não foi demonstrada.
- Builds recentes passaram, mas compilação não equivale a validação completa de cada fluxo visual e de rede.

## 9. O que não existe no escopo atual

Login, contas, nuvem, sincronização, assinatura, painel remoto, parceiro responsável, bloqueio de aplicativos, fotos, diário, pontos, conquistas, sequência, ranking, estatísticas de bloqueios, lista colaborativa e cadastro manual de domínios.

## 10. Estrutura técnica para orientar implementação do redesign

| Arquivo/classe | Papel |
|---|---|
| `MainActivity.kt` | Renderização dos estados, diálogos, configurações, consentimento e ações |
| `activity_main.xml` | Layout principal com painéis condicionais |
| `ReflectionTimerView.kt` | Desenho do relógio circular |
| `ProtectionState.kt` | Enum de modos e snapshot persistido |
| `ProtectionStateStore.kt` | SharedPreferences, mensagem, espera de SafeSearch e boot |
| `DeactivationController.kt` | Transições e regras de desativação |
| `ProtectionUiPolicy.kt` | Estado visível conforme VPN e formatação do tempo |
| `ProtectionLifecyclePolicy.kt` / `BootMarker.kt` | Reativação ao foreground e reinícios |
| `BlockVpnService.kt` | Serviço VPN, túnel e encaminhamento DNS |
| `DomainBlocklistRepository.kt` | Lista e decisão de domínio/subdomínio |
| `DnsPacketCodec.kt` | Pacotes IPv4/UDP/DNS, NXDOMAIN e SafeSearch |
| `themes.xml`, drawables e `strings.xml` | Tema, ícones, cartões, botões e textos |

Stack: Kotlin, Android Views/XML, Activity e AlertDialog nativos, sem Compose ou biblioteca externa de UI. JVM 17, minSdk 23 e compile/target SDK 36. A pasta `B.O.A.D` contém o projeto Android; o bloqueador Windows da pasta pai é independente.

## 11. Prioridades para o redesign

1. Uma hierarquia principal por estado, sem cartões ou mensagens duplicados.
2. Mensagem pessoal presente somente no momento de desativação e no editor de Configurações.
3. Cronômetro como foco da espera, com cancelamento fácil de encontrar.
4. Proteção inativa visualmente diferente de proteção ativa, com ação de recuperação clara.
5. Ativação com feedback imediato e botão indisponível enquanto processa.
6. Configurações com navegação coerente e bom comportamento com teclado e tela pequena.
7. Confirmação de desativação legível, acolhedora e explícita, sem ação destrutiva acidental.
8. Contraste, áreas de toque de pelo menos 48dp, fontes escaláveis, rolagem e descrições para ícones.
9. Textos de produto sem termos técnicos desnecessários.
10. Representar somente estados e dados existentes; identificar propostas futuras como propostas.

## 12. Observação sobre documentação anterior

Documentos anteriores podem mencionar lista pequena, tema escuro ou mensagem na tela principal. Eles registram etapas antigas. Para o redesign, usar este briefing junto ao código atual. Existem recursos antigos ocultos no XML e strings não exibidas; presença no arquivo não significa presença na interface.
