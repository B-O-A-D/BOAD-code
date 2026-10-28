# Verificação do MVP

Data: 27/10/2026, horário de Brasília. Código verificado: `a36f587`.

## Ambiente e artefato

- Windows, JDK Eclipse Temurin 17, Gradle Wrapper 8.11.1 e Android SDK 36.
- AVD `BA_S23_API36`, serial `emulator-5554`, Android API 36, imagem `sdk_gphone64_x86_64`. O nome do AVD não significa uma imagem Samsung/One UI.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- SHA-256 do APK verificado: `EB31E65819479604EA25D807CFBF8CADB99D38153B21B1CB99CC0E951661E7E9`.

## Build e testes automatizados

Comando executado na raiz:

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot'
.\gradlew.bat test assembleDebug --no-daemon --rerun-tasks
```

Resultado: `BUILD SUCCESSFUL in 1m 20s`, 62 tarefas executadas. Os XMLs em `app/build/test-results/` registram 28 testes debug e 28 release, zero falhas e zero erros. Foram executadas as suítes de regras de desativação, codec DNS, decisão de domínio, ciclo de vida e política da UI. Os testes instrumentados de `ProtectionStateStoreTest` não fazem parte desse comando e não foram executados nesta verificação.

O build emite avisos de APIs Android obsoletas e da versão XML do SDK; eles não impediram a compilação.

**Atenção para testes instrumentados:** `connectedDebugAndroidTest` pode reinstalar o aplicativo e limpar a mensagem e as fotos salvas no AVD. Execute esse comando apenas em um emulador descartável. Para testar o APK mantendo os dados, use `adb install -r` no AVD de uso e confira o estado após a instalação.

## Instalação e abertura

```powershell
& 'C:\Users\fabio\Android\SDK\platform-tools\adb.exe' -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
& 'C:\Users\fabio\Android\SDK\platform-tools\adb.exe' -s emulator-5554 shell am start -n com.ba.protector/.MainActivity
```

Resultado: `Success`; `topResumedActivity` aponta para `com.ba.protector/.MainActivity` e o processo final tinha PID 7652. Não houve entrada de `AndroidRuntime` para `com.ba.protector` durante a verificação. Havia logs antigos de falhas do Bluetooth e do sistema da imagem do emulador; eles não foram atribuídos ao aplicativo.

Após reinstalar, a VPN anterior foi encerrada pelo Android. Ao abrir, o aplicativo mostrou **Proteção inativa** e **Restaurar proteção**, sem apresentar estado ativo falso.

## Fluxos executados no AVD

As ações foram enviadas por `adb shell input`; a hierarquia foi conferida com `uiautomator dump`. Uma captura da tela protegida foi inspecionada visualmente. Não foram detectados cortes no conteúdo dessa tela em 1080 × 2400.

| Caso | Resultado observado |
| --- | --- |
| Configuração inicial | Campo de mensagem e botão **Ativar proteção** presentes; nenhum cadastro manual de domínio exigido. |
| Mensagem local | Texto de teste `Lembre dos seus objetivos` salvo em `SharedPreferences` privado. |
| Consentimento VPN | Diálogo Android `Connection request` exibido e aceito. |
| Ativação | Tela **Proteção ativa**; snapshot `PROTECTED`; túnel VPN disponível nas configurações Android. |
| Pedido de desativação | Snapshot `WAITING`; contador observado em `19:58`; texto informa que a proteção continua ativa. |
| Home e retorno | Snapshot continuou `WAITING`, com o mesmo início monotônico. |
| Back e reabertura da Activity | Estado `WAITING` e início salvo preservados; contador observado em `19:41`. |
| Cancelamento | Snapshot retornou a `PROTECTED`, removendo início de espera. |
| Revogação externa | Em Configurações → VPN → Bloqueador → Disconnect, snapshot passou a `PROTECTION_ERROR`. A tela mostrou **Proteção inativa** e **Restaurar proteção**. |
| Restauração após revogação | A ação **Restaurar proteção** voltou a mostrar **Proteção ativa**. |

## Resolução DNS durante proteção

Com o filtro ativo e durante `WAITING`:

```text
adb shell ping -c 1 -W 2 www.xvideos.com
ping: unknown host www.xvideos.com

adb shell ping -c 1 -W 2 example.com
PING example.com (104.20.23.154)
1 packets transmitted, 1 received, 0% packet loss
```

Isso confirma o comportamento de resolução bloqueada para um subdomínio da fixture e resolução permitida nessa configuração do AVD. Nenhuma página de conteúdo adulto foi aberta.

Após desconectar a VPN, o mesmo domínio bloqueado resolveu para `127.0.0.1` pela rede do ambiente. Esse retorno mostra que a rede externa também altera a resolução desse domínio. O teste, portanto, não comprova acesso real ao site sem o aplicativo nem cobertura de navegadores com DNS próprio. O teste unitário do codec cobre a resposta NXDOMAIN.

## Casos ainda não executados ponta a ponta

- Espera atual de 20 minutos; as transições são verificadas pelos testes JVM.
- Reativação automática no instante agendado com o aplicativo fechado. A escolha de data/hora e a rejeição de horário inválido foram verificadas na UI; as políticas de datas passaram nos testes JVM.
- Reinício completo do AVD durante `WAITING` e verificação do marcador de boot. A política de boot passou nos testes JVM.
- Revogação específica da autorização persistida, além da desconexão feita nas configurações VPN.
- Testes instrumentados do armazenamento.
- Teste no Galaxy S23 físico, incluindo gerenciamento de bateria Samsung.

## Limites atuais e condição de entrega

A lista embutida é o snapshot público descrito em `docs/lista-ampliada.md`. DNS privado/DoT, DoH, DNS TCP, IP direto e outros mecanismos de resolução podem contornar o filtro.

A reativação por data acontece ao abrir/retornar ao aplicativo ou após reboot se a data já venceu. Não há alarme para reativar com o aplicativo fechado enquanto o aparelho permanece ligado. A VPN reinicia automaticamente após `BOOT_COMPLETED` quando o estado salvo exige proteção.

Em 16/11/2026, o APK atualizado passou em `test assembleDebug`. No AVD API 36, a VPN estava ativa antes do reboot; o Android entregou `BOOT_COMPLETED`, iniciou `BlockVpnService` sem abrir a Activity e `vpn_management` mostrou `com.ba.protector` como VPN ativa. A política de boot também passou nos testes JVM para proteção ativa, desativação manual e desativação agendada futura ou vencida. Ainda falta repetir o teste no Galaxy S23 físico.

O APK é um protótipo instalável com núcleo DNS e fluxo visual verificados no emulador. O MVP ainda precisa de validação no aparelho físico e de uma solução para reativar no horário agendado com o aplicativo fechado.
