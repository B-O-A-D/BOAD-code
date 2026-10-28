# Medição de APK e memória — 16/11/2026

## Mudanças

- A lista pública continua embutida, mas seus domínios ficam em um vetor de bytes ordenado e um vetor de índices, no lugar de dezenas de milhares de strings residentes. A leitura continua fora da thread da tela.
- As grades de fotos só carregam miniaturas na tela visível. A visualização em tela cheia usa a foto salva em resolução completa.
- `release` usa R8 e redução de recursos. `pilot` herda essa redução e usa a assinatura de depuração somente para testes; `debug` continua adequado à depuração.

## Medições no emulador API 36

| Cenário | Antes | Depois |
| --- | ---: | ---: |
| APK instalável para teste | 1.369.179 bytes (debug) | 491.804 bytes (pilot), redução de 64% |
| PSS com VPN ativa, tela principal e três fotos salvas | 75.078 KB | 35.085 KB, redução aproximada de 53% |
| Bitmaps de prévia com três fotos salvas | 15.187 KB (seis imagens, mesmo fora da configuração) | 237 KB (três miniaturas na configuração) |

O novo APK `debug` tem 1.371.975 bytes. O `release` reduzido tem 481.572 bytes, mas sai sem assinatura e precisa de uma chave própria antes de ser distribuído. O `pilot` já pode ser instalado para testes; sua assinatura de depuração não deve ser usada como assinatura definitiva.

A lista pública comprimida ocupa 389.801 bytes, quase 80% do APK piloto. Esse é o principal limite para novas reduções de tamanho sem alterar a cobertura do filtro.

PSS é memória proporcional do processo, não consumo fixo garantido. O número varia conforme tela, imagens, coleta de lixo e reinicialização. Logo após uma atualização do APK, houve um pico temporário de 88.560 KB; após reiniciar o processo com a VPN ativa e sem fotos de teste, a leitura foi 30.635 KB. As fotos usadas na comparação tinham conteúdos diferentes, mas ambas as medições tinham três imagens salvas.

## Verificações

- `testDebugUnitTest`, `assembleDebug`, `assemblePilot` e `assembleRelease`: `BUILD SUCCESSFUL` após as últimas alterações.
- Oito testes instrumentados passaram após a mudança na decodificação; eles foram executados antes do último ajuste do índice e do tratamento de foto inválida. Não foram repetidos no AVD principal para evitar nova limpeza dos dados locais.
- APK piloto instalado: VPN ativa; domínio adulto da lista retornou `unknown host`; `example.com` resolveu normalmente; SafeSearch apareceu ligado; três fotos foram importadas, vistas na sequência e uma abriu em tela cheia. As três fotos temporárias foram removidas depois.

## Dados do emulador

O comando Gradle `connectedDebugAndroidTest` reinstalou o app e limpou os dados da instalação usada no AVD principal. A mensagem mostrada numa captura anterior foi restaurada e a VPN foi reativada. As fotos anteriores não estavam mais na pasta privada nem no snapshot examinado; será necessário escolhê-las novamente. A partir daqui, testes instrumentados devem rodar em um AVD descartável, separado do que guarda dados de uso.
