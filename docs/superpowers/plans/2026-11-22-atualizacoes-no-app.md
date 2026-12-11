# Atualizações no B.O.A.D.

**Objetivo.** Entregar um atualizador opcional na versão `0.0.2`, usando um repositório público exclusivo para downloads no GitHub. O repositório do código continua com a visibilidade atual.

1. `UpdateRelease` valida os dados da release e o SHA-256 do APK. `GithubUpdateSource` consulta a última release pública e baixa somente o arquivo do canal configurado. Testar comparações de versão, nomes, tamanho e integridade com fixtures locais.
2. `AppUpdateUi` conserva a versão disponível e a última versão anunciada no aparelho. Na tela inicial, avisa uma vez por versão. Configurações conserva a bolinha e oferece a ação mesmo após dispensar o aviso. Busca e download ocorrem fora da thread da interface.
3. `UpdateInstaller` confirma pacote, versão e assinatura antes de abrir o instalador do Android. O download só começa por ação da pessoa. Após cancelar ou recusar a instalação, a versão continua disponível em Configurações.
4. Gerar o piloto assinado para teste, executar os testes unitários e conferir a interface. Documentar como publicar o primeiro APK com atualizador e o APK seguinte com a mesma chave, usando `versionCode` maior.

O canal é `JoseFabioGuimaraes/B.O.A.D-downloads`. Cada release estável tem uma tag como `0.0.3` e um APK chamado `boad-3.apk`, com o código da versão no nome. O app usa o SHA-256 e o tamanho do arquivo retornados pela API do GitHub.
