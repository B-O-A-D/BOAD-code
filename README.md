**Português** | [English](README.en.md)

# B.O.A.D.

O B.O.A.D. é um app Android para quem quer bloquear sites adultos no próprio celular. Ele combina um filtro de domínios com uma pausa de 20 minutos antes da desativação. Na hora de decidir, o app mostra a mensagem e as fotos que você escolheu para lembrar por que ligou a proteção.

## Como funciona

- **Filtro no aparelho.** O B.O.A.D. usa uma VPN local do Android para filtrar consultas DNS. Ele bloqueia domínios e subdomínios presentes na lista que acompanha o APK. O SafeSearch do Google vem ativado por padrão.
- **Pausa antes de desligar.** Durante a espera, o filtro continua ativo. Ao final, você pode manter a proteção ou desligá-la até uma data escolhida ou até reativá-la manualmente.
- **Retomada automática.** O app tenta religar o filtro após uma reinicialização ou atualização quando a proteção estava ativa e a autorização de VPN continua válida. Ele também respeita as pausas escolhidas por você.

A cobertura depende da lista embutida e das consultas DNS que chegam ao filtro. Apps com DNS próprio ou criptografado podem ficar fora dessa cobertura. [Licença da lista StevenBlack/hosts](app/src/main/assets/licenses/stevenblack.txt)

## Privacidade

**O filtro roda no seu telefone e dispensa um servidor de VPN do B.O.A.D.** A mensagem, as até três fotos escolhidas e as preferências ficam no armazenamento do app. Você usa a proteção sem cadastro e sem enviar seu histórico de navegação ao B.O.A.D.

As consultas DNS permitidas são encaminhadas ao resolvedor da conexão Wi-Fi ou móvel, que recebe os domínios consultados. As demais conexões seguem pela rede normal do aparelho. Para procurar novas versões e baixar o APK, o app consulta o GitHub. A instalação é confirmada por você no Android.

## Instalar no Android

1. Baixe o APK da versão estável mais recente. O app requer Android 6.0 ou superior. [Releases do B.O.A.D.](https://github.com/B-O-A-D/BOAD-code/releases/latest)
2. Abra o APK e confirme a instalação. Se o Android solicitar, permita a instalação pela origem que abriu o arquivo.
3. Abra o B.O.A.D., escreva sua mensagem, selecione fotos se quiser e ative a proteção. Confirme o pedido de VPN do Android.

Para atualizar pelo app, abra a engrenagem e toque em **Buscar atualização**. A versão instalada aparece no rodapé da tela inicial.

## Para desenvolvedores

Forks são bem-vindos. Use **Fork** no GitHub para criar sua cópia, estudar o código ou desenvolver mudanças em uma branch própria. O app usa Kotlin, Android Views em XML e o `VpnService` nativo.

Clone a sua cópia e entre na pasta do projeto.

```text
git clone https://github.com/SEU-USUARIO/BOAD-code.git
cd BOAD-code
```

Tenha Git, JDK 17, Android SDK 36 e `platform-tools`. Configure `JAVA_HOME` e `ANDROID_HOME` e deixe o `adb` no `PATH`. Se precisar informar o SDK pelo projeto, defina `sdk.dir` em um `local.properties` local.

Na raiz do checkout, compile e rode os testes unitários. No Windows, use o comando abaixo.

```powershell
.\gradlew.bat test assembleDebug
```

No Linux ou macOS, execute `bash ./gradlew test assembleDebug`. Com um emulador iniciado ou um aparelho de teste autorizado no `adb`, instale e abra o app com os comandos abaixo.

```text
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ba.protector/.MainActivity
```

Se houver mais de um dispositivo conectado, escolha o alvo com `adb -s SERIAL`. Para atualizar uma instalação existente, os dois APKs precisam usar a mesma assinatura. Use um emulador para testar o APK de depuração se você já usa a versão oficial no celular.

O [teste de retomada da VPN após atualização](tests/android/Test-VpnAfterUpdate.ps1) verifica a reconexão em segundo plano e a navegação durante a instalação.

João 8:36
