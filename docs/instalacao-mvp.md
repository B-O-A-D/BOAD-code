# Instalação e ciclo de vida do APK

## Compilar e instalar no AVD

No PowerShell, na raiz do projeto, com JDK 17 e Android SDK configurados:

```powershell
.\gradlew.bat test assembleDebug --no-daemon
& 'C:\Users\fabio\Android\SDK\emulator\emulator.exe' -avd BA_S23_API36
& 'C:\Users\fabio\Android\SDK\platform-tools\adb.exe' install -r app/build/outputs/apk/debug/app-debug.apk
& 'C:\Users\fabio\Android\SDK\platform-tools\adb.exe' shell am start -n com.ba.protector/.MainActivity
```

O APK debug fica em `app/build/outputs/apk/debug/app-debug.apk`. O caminho do SDK nos exemplos corresponde à máquina de desenvolvimento; ajuste em outra máquina.

## Comportamento implementado

- Ao abrir ou retornar ao aplicativo, uma data de desativação vencida inicia a reativação. O consentimento Android será solicitado novamente se necessário.
- A data e hora são interpretadas pelo fuso do aparelho no momento da escolha e salvas como um instante absoluto. A reativação por data é conferida enquanto a Activity está em primeiro plano e após reboot. Esta versão não agenda um alarme com o aplicativo fechado enquanto o aparelho permanece ligado.
- A espera usa `elapsedRealtime`, sem depender do relógio de parede. Fechar e reabrir a Activity no mesmo boot preserva o início da espera.
- Um marcador do boot é salvo junto ao estado. Quando o boot muda, uma espera em andamento ou já liberada volta a esperar 20 minutos. Android 7+ usa `BOOT_COUNT`; o fallback tenta `boot_id`. Se nenhum identificador estável estiver acessível, um novo processo reinicia a espera por segurança.
- Após `BOOT_COMPLETED` ou atualização do APK, a VPN volta automaticamente se a proteção estava ativa ou se a data de reativação já venceu. Uma desativação manual ou com data ainda futura continua desligada. Em aparelhos com armazenamento protegido, isso acontece após o primeiro desbloqueio; o usuário não precisa abrir o app.
- A autorização VPN anterior precisa continuar válida. Se ela for revogada ou o serviço falhar, a tela informa proteção inativa e permite restaurar. O aplicativo nunca apresenta proteção ativa sem túnel confirmado.
- Revogar a autorização da VPN registra `PROTECTION_ERROR`. Reabrir o aplicativo com um estado protegido e sem túnel também mostra erro explícito.

## Testes manuais necessários

Validar consentimento, bloqueio DNS, retorno após fechar a Activity, revogação e reboot no AVD. Repetir no Galaxy S23 físico antes de distribuir o APK para o grupo de testes. O emulador não reproduz particularidades do gerenciamento de bateria da Samsung.
