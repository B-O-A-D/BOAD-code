# Publicar atualizações do B.O.A.D.

A versão 0.0.2 é a primeira que consulta atualizações ao abrir. O aviso aparece uma vez para cada versão detectada. A bolinha em Configurações continua enquanto houver uma versão disponível, mesmo se a pessoa fechar o aviso ou cancelar a instalação.

## Canal público

O app consulta a última release estável de [B-O-A-D/BOAD-code](https://github.com/B-O-A-D/BOAD-code/releases) pela API pública do GitHub. O repositório hospeda o código, o APK e as notas da versão.

Cada release tem exatamente um APK de atualização. Para a tag `0.0.11`, o arquivo é `boad-11.apk`, o `versionCode` é `11` e o `versionName` é `0.0.11`. A tela inicial lê o `versionName` do próprio APK e exibe **Versão 0.0.11**. A API do GitHub fornece o tamanho e o SHA-256 do arquivo. O app confere o identificador `com.ba.protector`, a versão e a assinatura antes da instalação.

## Publicação automática pelo GitHub Actions

1. Use uma chave PKCS#12 de distribuição com alias `boad`. Para criar a primeira chave, rode no PowerShell e guarde o arquivo e a senha em local privado, com backup. Se já existir uma chave de distribuição em uso, reutilize-a.

   ~~~powershell
   $KeyStore = Join-Path $env:USERPROFILE 'boad-release.p12'
   keytool -genkeypair -storetype PKCS12 -keystore $KeyStore -alias boad -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=B.O.A.D.'
   keytool -list -v -keystore $KeyStore -alias boad
   ~~~

2. Configure os valores abaixo em **Settings → Secrets and variables → Actions** de `B-O-A-D/BOAD-code`. O workflow usa o `GITHUB_TOKEN` fornecido pelo Actions para publicar a release nesse mesmo repositório.

   | Onde | Nome | Valor |
   |---|---|---|
   | Secrets | `BOAD_KEYSTORE_BASE64` | Arquivo PKCS#12 codificado em Base64. |
   | Secrets | `BOAD_KEYSTORE_PASSWORD` | Senha da chave PKCS#12. |
   | Variables | `BOAD_SIGNING_CERT_SHA256` | SHA-256 do certificado mostrado pelo `keytool -list -v`, com ou sem dois-pontos. |

   Com o GitHub CLI autenticado, envie o Base64 direto para o segredo sem exibi-lo no terminal.

   ~~~powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes($KeyStore)) | gh secret set BOAD_KEYSTORE_BASE64 --repo B-O-A-D/BOAD-code
   ~~~

3. Depois que o workflow estiver na `main`, crie uma tag numérica com três componentes e envie-a ao GitHub. Envie cada tag de lançamento individualmente.

   ~~~powershell
   git fetch origin
   git tag -a 0.0.11 origin/main -m 'B.O.A.D. 0.0.11'
   git push origin refs/tags/0.0.11
   ~~~

O [workflow](../.github/workflows/publish-update.yml) roda os testes, assina o APK, verifica pacote, versão e certificado, e publica o arquivo na release estável da tag. Cada componente da tag vai de 0 a 999 e o código é `major × 1.000.000 + minor × 1.000 + patch`. Por exemplo, `0.1.0` gera `boad-1000.apk`. A release com o maior código de APK publicado é a que o app oferece como atualização.

Para refazer uma publicação com o workflow atualizado, abra **Actions → Publicar atualização do B.O.A.D. → Run workflow**, selecione `main` e informe a tag que já existe. Se a falha deixou uma release em rascunho, confira o erro e descarte o rascunho incompleto antes de executar novamente. Use um código maior quando quiser distribuir uma atualização aos aparelhos que já instalaram a release mais recente.

## Gerar o APK assinado

Para um build manual, use o PowerShell com o JDK 17 e Android SDK configurados. Este exemplo compila a versão 0.0.11.

~~~powershell
.\gradlew.bat test assembleRelease -PboadVersionCode=11 -PboadVersionName=0.0.11
~~~

Assine o APK com a mesma chave de distribuição configurada no Actions. Com o `apksigner` das ferramentas do SDK no `PATH`, execute os comandos abaixo.

~~~powershell
$KeyStore = 'C:\caminho-privado\boad-release.p12'
apksigner sign --ks $KeyStore --ks-key-alias boad --out boad-11.apk app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --verbose boad-11.apk
~~~

O `apksigner` pode pedir a senha no terminal. Para distribuição, use o APK que o Actions publica na release da tag.

Para testar localmente, `assemblePilot` usa a chave de depuração. Pilotos assinados com a mesma chave de teste podem ser atualizados entre si. Uma instalação assinada com a chave de distribuição normalmente exige uma instalação nova para substituir o piloto de depuração. Os dados locais da instalação antiga podem ser perdidos nessa troca.

## Testar no aparelho

1. Instale a `0.0.11` da release e configure mensagem, fotos e proteção. Confira **Versão 0.0.11** no rodapé da tela inicial.
2. Envie a tag `0.0.12` e aguarde a publicação do APK. Abra o app, toque em **Agora não** e confira a bolinha na engrenagem. A busca ao abrir é limitada a uma tentativa a cada 15 minutos. Use **Buscar atualização** nas Configurações para consultar na hora.
3. No cartão **Atualização do app**, toque em **Atualizar**. Autorize essa origem no Android, caso o sistema peça, e confirme a instalação.
4. Reabra o app. Confira **Versão 0.0.12** no rodapé, a ausência da bolinha e a preservação da mensagem, das fotos e das preferências. Se a proteção estava ativa, confira se a VPN foi retomada.
