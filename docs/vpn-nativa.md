# Piloto da VPN nativa

O Android mantém o túnel IKEv2 fora do processo do B.O.A.D. O piloto requer Android 13 ou superior com suporte a IPsec. A lista de domínios e o SafeSearch são aplicados no resolvedor do servidor. A mensagem pessoal e as fotos continuam no aparelho.

## Compilar e conectar

Na raiz do projeto, execute `./gradlew testDebugUnitTest assembleDebug -PboadNativeVpn=true`. No Windows, use `./gradlew.bat`. O APK de teste tem o pacote `com.ba.protector.native`. Ao ativar a proteção, informe o servidor IKEv2, o usuário e a senha e confirme a solicitação do Android. O Android guarda o perfil. O B.O.A.D. usa o estado e a validação de internet informados pelo Android para mostrar se a conexão está ativa. A compilação normal, sem `boadNativeVpn`, usa o filtro local.

Mantenha **Bloquear conexões sem VPN** desativado nas configurações do Android. Quando a VPN desconecta, a navegação pode usar a rede normal e o filtro fica indisponível. Enquanto um túnel ainda constar como ativo, um resolvedor deficiente pode causar atrasos ou falhas de DNS. A verificação com o app aberto abandona um túnel que permanece inválido e informa a falha. A configuração do servidor e os testes no Galaxy são indispensáveis para validar a disponibilidade também com o processo encerrado.

Use somente uma VPN no aparelho durante o teste e desligue o DNS privado personalizado para o Android usar os resolvedores do túnel. O modo sempre ativo é opcional. Com ele desligado, a pausa continua disponível pelo fluxo de espera do app. O aplicativo reavalia a reativação ao voltar à tela ou no boot. Com ele ligado, o sistema é quem define se o túnel deve permanecer ativo. No piloto, o SafeSearch é fixo no servidor.

## Servidor de teste

1. Use um servidor Linux alcançável pelo Galaxy em Wi-Fi e dados móveis. Instale strongSwan com `swanctl` e EAP-MSCHAPv2, Unbound e Python 3. Permita UDP 500 e 4500 de entrada para IKEv2 e restrinja o acesso ao resolvedor às redes de clientes da VPN. Use um certificado para o nome do servidor emitido por uma autoridade confiável no Android e credenciais exclusivas por aparelho.
2. Atribua `10.111.0.2/32` e `fd42:7c0d:ba::2/128` a uma interface local persistente do servidor. Coloque `server/ikev2/boad-unbound.conf` entre os arquivos incluídos na configuração do Unbound. Gere outro arquivo incluído com `python3 server/ikev2/blocklist.py app/src/main/res/raw/adult_domains.txt > boad-domains.conf`. Para listas adicionais use os arquivos como argumentos extras. Valide com `unbound-checkconf` antes de iniciar e confirme que o DNS responde via IPv4 e IPv6.
3. Copie `server/ikev2/boad-swanctl.conf.example` para a configuração do `swanctl`, substituindo `@VPN_HOST@` pelo hostname no certificado. Instale a cadeia e a chave privada nos diretórios do `swanctl` e configure as credenciais EAP em arquivo acessível apenas ao administrador. Carregue com `swanctl --load-all`. Os seletores devem anunciar somente as rotas dos dois resolvedores. O tráfego web continua saindo pela rede do telefone.
4. Num gateway dedicado, instale `dig` e copie `dns_health.py` para `/opt/boad/`. Instale `boad-dns-health.service` e `boad-dns-health.timer` no systemd. Ajuste o nome `strongswan.service` se a distribuição usar outro. Ative o timer com `systemctl enable --now boad-dns-health.timer`. A checagem exige que pelo menos um resolvedor responda à marca da lista de bloqueio e a um domínio público. Ela para o IKEv2 quando os dois falham e volta a aceitá-lo quando houver DNS saudável. Durante manutenção, desative o timer antes de parar o IKEv2 manualmente.

## Aceitação no Galaxy

- Execute `testDebugUnitTest` com e sem o piloto e `python3 -B -m unittest discover -s server/ikev2` para as regras do resolvedor.
- Use Wi-Fi e dados móveis, com troca de rede nos dois sentidos. Confira um domínio permitido e um domínio controlado na lista de teste. Inclua uma rede móvel IPv6.
- Encerre o B.O.A.D. em segundo plano e repita a navegação imediatamente. Se a One UI não listar a app, reproduza o encerramento pelo mecanismo `adb shell cmd activity stop-app com.ba.protector.native` num aparelho de teste. Verifique que o túnel continua e o DNS filtrado responde. Reabra a interface e confira o estado sem ativar novamente.
- Interrompa propositalmente o IKEv2 e, separadamente, o resolvedor. Meça quanto tempo sites permitidos levam para voltar em dados móveis. Rejeite o piloto se houver perda prolongada de navegação, regras incorretas ou regressão na troca de rede.

[VPN do Android](https://developer.android.com/develop/connectivity/vpn#always-on) · [Configuração do strongSwan](https://docs.strongswan.org/docs/latest/swanctl/swanctlConf.html) · [Configuração do Unbound](https://unbound.docs.nlnetlabs.nl/en/latest/manpages/unbound.conf.html)
