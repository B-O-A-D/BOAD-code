# Publicar atualizações do B.O.A.D.

A versão 0.0.2 é a primeira que consulta atualizações ao abrir. O aviso aparece uma vez para cada versão detectada. A bolinha em Configurações continua enquanto houver uma versão disponível, mesmo se a pessoa fechar o aviso ou cancelar a instalação.

## Canal público

O app consulta a última release estável de `JoseFabioGuimaraes/B.O.A.D-downloads` pela API pública do GitHub. Esse repositório separado hospeda o APK e as notas da versão. Ele pode conter só um README. O código continua no repositório de desenvolvimento.

Use uma release publicada, com tag no formato `0.0.3` e exatamente um arquivo de atualização com nome no formato `boad-3.apk`. O número no nome é o `versionCode` gravado no APK. A tag corresponde ao `versionName`. A API do GitHub fornece o tamanho e o SHA-256 do arquivo. O app também confere o identificador `com.ba.protector`, o código da versão e a assinatura contra o app instalado.

## Gerar o APK assinado

No PowerShell, com o JDK 17 e Android SDK configurados, compile a versão desejada. Este exemplo gera a versão 0.0.3:

~~~powershell
.\gradlew.bat testDebugUnitTest assembleRelease -PboadVersionCode=3 -PboadVersionName=0.0.3
~~~

Assine o APK de distribuição com a chave própria do B.O.A.D. Guarde o arquivo da chave fora do Git, mantenha uma cópia segura e use a mesma chave nas próximas atualizações. Se ainda precisar criar a chave, execute uma vez com o caminho privado que você escolheu:

~~~powershell
$KeyStore = 'C:\caminho-privado\boad.jks'
keytool -genkeypair -keystore $KeyStore -alias boad -keyalg RSA -keysize 2048 -validity 10000
~~~

Com o `apksigner` das ferramentas do SDK no `PATH`, execute:

~~~powershell
$KeyStore = 'C:\caminho-privado\boad.jks'
apksigner sign --ks $KeyStore --out boad-3.apk app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --verbose boad-3.apk
~~~

O `apksigner` pode pedir a senha no terminal. Publique `boad-3.apk` como anexo da release `0.0.3` do canal público. No primeiro envio, gere a versão 0.0.2 com código 2 e arquivo `boad-2.apk` pelo mesmo procedimento.

Para testar localmente, `assemblePilot` usa a chave de depuração. Pilotos assinados com a mesma chave de teste podem ser atualizados entre si. Uma instalação assinada com a chave de distribuição normalmente exige uma instalação nova para substituir o piloto de depuração. Os dados locais da instalação antiga podem ser perdidos nessa troca.

## Testar no aparelho

1. Instale a 0.0.2 assinada com a chave de distribuição e configure mensagem, fotos e proteção.
2. Publique a 0.0.3 assinada com a mesma chave. Abra o app, toque em **Agora não** e confira a bolinha na engrenagem. A busca ao abrir é limitada a uma tentativa a cada 15 minutos. Use **Buscar atualização** nas Configurações para consultar na hora.
3. No cartão **Atualização do app**, toque em **Atualizar**. Autorize essa origem no Android, caso o sistema peça, e confirme a instalação.
4. Reabra o app. Confira a versão 0.0.3, a ausência da bolinha e a preservação da mensagem, das fotos e das preferências. Se a proteção estava ativa, confira se a VPN foi retomada.
