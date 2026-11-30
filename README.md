# B.O.A.D.

O B.O.A.D. é um aplicativo Android para quem quer bloquear sites adultos no próprio celular e ter uma pausa antes de decidir desligar a proteção. Este é o primeiro MVP do projeto, marcado pela tag `0.0.1`.

## Como funciona

- **Filtro de sites.** Uma VPN local intercepta as consultas DNS que passam pelo filtro e bloqueia domínios e subdomínios presentes na lista embutida. O SafeSearch do Google vem ligado por padrão e pode ser ajustado nas configurações.
- **Pausa para decidir.** Ao pedir a desativação, a proteção continua ativa durante 20 minutos. Depois da pausa, o app mostra as fotos escolhidas, se houver, uma por vez, e a mensagem escrita pelo usuário. É possível manter a proteção ou confirmar a desativação até reativá-la manualmente ou até uma data e hora. O app verifica o prazo ao abrir, enquanto estiver em primeiro plano e após a reinicialização do aparelho.
- **Recuperação da proteção.** Uma perda temporária de rede pode interromper consultas DNS enquanto a VPN permanece conectada. O app tenta restaurar o filtro após reiniciar o aparelho, se a proteção estava ativa e a autorização do Android continua válida. Se o Android revogar a autorização, a restauração precisa ser feita pelo usuário.

A mensagem e as até três fotos ficam no aparelho. O app encaminha as consultas DNS permitidas para o resolvedor da rede em uso. A cobertura é limitada à lista embutida e às consultas que passam pelo filtro, que trabalha com DNS UDP sobre IPv4. Navegadores e apps que usam DNS próprio ou criptografado podem ficar fora dessa cobertura. Veja a [origem da lista e os limites do filtro](docs/blocklist-source.md).

## Tecnologias

- Kotlin 2.1.20 com as APIs nativas do Android, telas em XML e Android Views.
- `VpnService` para o filtro DNS local e `SharedPreferences` para as preferências do app.
- JDK 17, Gradle Wrapper 8.11.1 e Android Gradle Plugin 8.10.1.
- Android SDK 36 para compilar. O app requer Android 6.0 ou superior (API 23).

## Compilar e instalar o MVP

Tenha Git, JDK 17, a plataforma Android SDK 36 e as ferramentas do SDK instalados. Configure `JAVA_HOME` para o JDK 17 e `ANDROID_HOME` para a pasta do SDK. Coloque o `adb` (da pasta `platform-tools` do SDK) no `PATH`.

No PowerShell, clone a versão do MVP:

```powershell
git clone --branch 0.0.1 https://github.com/JoseFabioGuimaraes/B.O.A.D.git
cd B.O.A.D
```

Se o `sdk.dir` em `local.properties` apontar para outra máquina, ajuste-o para o SDK local. No Windows, você pode usar barras normais, como em `sdk.dir=C:/Android/Sdk`. Em seguida, execute:

```powershell
.\gradlew.bat testDebugUnitTest assemblePilot
```

No Linux ou macOS, use `bash ./gradlew testDebugUnitTest assemblePilot` para compilar e rodar os testes.

O APK piloto fica em `app/build/outputs/apk/pilot/app-pilot.apk`. Ele é assinado com a chave de teste. Para instalar por cima de uma cópia existente, use um APK com a mesma assinatura.

Com um emulador iniciado ou um celular com a depuração ativada e autorizado pelo `adb`, execute a partir da raiz do projeto:

```powershell
adb devices
adb install -r app/build/outputs/apk/pilot/app-pilot.apk
adb shell am start -n com.ba.protector/.MainActivity
```

Se houver mais de um dispositivo, use `adb -s SERIAL` nos comandos de instalação e abertura, substituindo `SERIAL` pelo identificador exibido em `adb devices`.

## Roteiro rápido de teste

1. Abra o app, escreva uma mensagem de teste, selecione até três fotos e ative a proteção. Confirme o pedido de VPN do Android.
2. Com a proteção ativa, desligue Wi-Fi e dados móveis, tente abrir `example.com` e religue a conexão. Confira se o site abre e se a proteção continua ativa.
3. Peça a desativação. Confira o cronômetro de 20 minutos e confirme que é possível cancelar o pedido. Para testar o fluxo completo, espere até o fim, passe pelas fotos, amplie uma delas e leia a mensagem. Confira que o filtro permanece ativo até a confirmação final.
4. Reative a proteção, reinicie o aparelho e, após desbloqueá-lo, confira se a VPN voltou. Para testar a revogação, desconecte a VPN nas configurações do Android, volte ao app e use **Restaurar proteção**.

A validação no emulador e os casos para repetir no aparelho estão em [Testes do MVP](docs/testes-mvp.md). Use um emulador descartável para os testes instrumentados, pois a reinstalação feita pelo Gradle pode remover os dados locais do app.

## Distribuir atualizações

O [guia de atualizações](docs/atualizacoes.md) explica como assinar e publicar os APKs para que o app ofereça uma nova versão ao usuário.
