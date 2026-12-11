# Lista inicial e limites do filtro DNS

`app/src/main/res/raw/adult_domains.txt` contém a lista pública embutida descrita em `lista-ampliada.md`, que substituiu a seleção inicial de cinco domínios. A lista não é atualizada automaticamente.

O formato do repositório aceita domínios simples e linhas hosts com `0.0.0.0`, `127.0.0.1` ou `::`. A cobertura continua limitada aos domínios presentes na versão embutida.

O serviço captura somente DNS UDP/IPv4 enviado ao endereço DNS virtual `10.111.0.2`. O bloqueio de domínios e o SafeSearch são tratados localmente. As consultas permitidas são encaminhadas em paralelo pelo resolvedor do Android na rede física em uso. No Android 6 a 9, o app consulta diretamente os servidores IPv4 ou IPv6 anunciados pela rede, com sockets protegidos contra recaptura pela VPN. O resolvedor da rede recebe os domínios consultados. A mensagem pessoal fica no aparelho. Não há logs de navegação.

DNS privado (DoT), DNS sobre HTTPS (DoH), DNS configurado dentro de navegadores, conexões por IP e DNS por TCP podem contornar ou não funcionar com este filtro mínimo. A VPN não intercepta HTTPS nem classifica páginas dentro de um domínio permitido. As demais conexões seguem pela rede normal; a VPN não é um túnel remoto.

## VPN sempre ativa

Ative a proteção no B.O.A.D e conceda a autorização de VPN do Android. Depois, pesquise por **VPN** nas Configurações do Android, abra a engrenagem do B.O.A.D e ligue **VPN sempre ativa**. Deixe **Bloquear conexões sem VPN** desligado para que Wi-Fi e dados móveis continuem disponíveis durante uma interrupção. Como a VPN local só encaminha consultas DNS, o bloqueio de conexões sem VPN também pode afetar tráfego comum com o filtro ativo.

As configurações do B.O.A.D. exibem instruções e o status detectado. O Android controla o modo sempre ativo e encerra a conexão se a opção for desligada nas configurações do sistema.

O Android pode iniciar o filtro usando a lista embutida sem abrir o app. O receptor `BOOT_COMPLETED` também pode restaurar a proteção se ela estiver autorizada e o estado salvo pedir a retomada. Uma pausa manual ou com prazo em curso continua valendo. No Android 10 ou superior, o app detecta a VPN sempre ativa e deixa a desconexão a cargo das configurações do sistema. No Android 7 a 9, confira o modo diretamente nas configurações do aparelho.

O botão **Parar** do gerenciador de apps ativos pertence ao Android. O sistema pode encerrar o processo e o filtro fica inativo até a VPN voltar. Para verificar o comportamento no aparelho, comece com apenas dados móveis e alterne para Wi-Fi e de volta com a VPN ativa. Confirme que um domínio permitido abre e um domínio da lista é bloqueado. Pressione **Parar**, confira se a internet continua disponível e observe se a VPN e o bloqueio voltam sem abrir o B.O.A.D. Repita a verificação depois de reiniciar o aparelho. Com a opção de VPN sempre ativa desligada, teste também se a pausa pelo app realmente encerra o túnel.

## Autorização de administrador

No **B.O.A.D.** padrão, a opção aparece no Android 13 ou superior em aparelhos com suporte a apps administradores. Abra **Configurações → Administrador do dispositivo** no app, toque em **Autorizar administrador** e confirme na tela do Android. A autorização é opcional.

O Android de referência oculta **Parar** para administradores ativos no gerenciador de apps em segundo plano. No Galaxy, confira se o botão desaparece e repita o teste de navegação em Wi-Fi e dados móveis. Para desinstalar o app, revogue primeiro a autorização em **Apps de administração do dispositivo** nas configurações do Android.

O APK `adminPilot` continua disponível para quem já usa o **B.O.A.D. Piloto**. Ao trocar do piloto para o padrão, desligue a VPN sempre ativa do piloto antes de ativar a VPN do B.O.A.D. padrão. A autorização de administrador é concedida por app.

Referência de implementação: https://developer.android.com/develop/connectivity/vpn
