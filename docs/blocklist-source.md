# Lista inicial e limites do filtro DNS

`app/src/main/res/raw/adult_domains.txt` contém a lista pública embutida descrita em `lista-ampliada.md`, que substituiu a seleção inicial de cinco domínios. A lista não é atualizada automaticamente.

O formato do repositório aceita domínios simples e linhas hosts com `0.0.0.0`, `127.0.0.1` ou `::`. A cobertura continua limitada aos domínios presentes na versão embutida.

O serviço captura somente DNS UDP/IPv4 enviado ao endereço DNS virtual `10.111.0.2`. Encaminha consultas permitidas por UDP ao resolvedor Cloudflare `1.1.1.1:53`, usando um socket protegido contra recaptura pela VPN. O resolvedor externo recebe os domínios consultados, mas a mensagem pessoal do usuário não é transmitida. Não há logs de navegação.

DNS privado (DoT), DNS sobre HTTPS (DoH), DNS configurado dentro de navegadores, conexões por IP e DNS por TCP podem contornar ou não funcionar com este filtro mínimo. A VPN não intercepta HTTPS nem classifica páginas dentro de um domínio permitido. As demais conexões seguem pela rede normal; a VPN não é um túnel remoto.

O serviço requer autorização VPN prévia do Android e exibe notificação persistente. Após reboot, o receptor `BOOT_COMPLETED` inicia a VPN se o estado salvo pede proteção; a opção de VPN sempre ativa do Android continua desligada.

Referência de implementação: https://developer.android.com/develop/connectivity/vpn
