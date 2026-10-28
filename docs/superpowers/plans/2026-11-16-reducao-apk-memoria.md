# Redução de APK e memória — plano de implementação

> **For agentic workers:** usar `superpowers:executing-plans` para executar cada tarefa e verificar as medições.

**Goal:** reduzir o tamanho do APK e a RAM do B.O.A.D sem retirar recursos nem alterar o fluxo de proteção.

**Architecture:** manter a lista pública embutida, mas representá-la de forma compacta em memória; carregar imagens apenas na tela que as exibe e em resolução adequada; aplicar a redução de código e recursos no build distribuível.

**Tech Stack:** Kotlin, Android Views, Gradle/AGP 8.10.1, R8, ADB.

**Spec:** pedido do usuário nesta conversa, em 16/11/2026.

## Limites e linha de base

- Preservar bloqueio DNS, SafeSearch, fotos, mensagem, cronômetro e reativação.
- APK debug inicial: 1.369.179 bytes.
- Emulador API 36: cerca de 75.078 KB de PSS com tela principal aberta; cerca de 53.856 KB em segundo plano após coleta de memória.
- A lista contém aproximadamente 76,8 mil domínios; a interface inicial mantém seis bitmaps de prévia mesmo com as telas de fotos ocultas.

## Etapas

- [x] Substituir o conjunto de strings da lista por dados e índices compactos; manter a semântica de domínio e subdomínio. Testar lista desordenada, duplicatas e limites de domínio.
- [x] Renderizar prévias só na tela visível e decodificar imagens pequenas para a grade; preservar a foto completa no visualizador. Verificar abertura, remoção e retorno entre telas no emulador.
- [x] Ativar redução de código e recursos para o APK de distribuição e gerar uma variante piloto assinada com chave de depuração para testar no emulador. Comparar os tamanhos.
- [x] Executar testes, montar APK, medir PSS em condições comparáveis e testar VPN, SafeSearch e fluxo de fotos.

## Pontos de revisão

- A lista ainda bloqueia domínios exatos e subdomínios, sem bloquear nomes parecidos.
- A VPN inicia após reboot e após reinstalação, sem ANR durante o carregamento da lista.
- Fotos aparecem na configuração, na pausa e ampliadas em tela cheia.
- O build distribuível continua instalável com assinatura apropriada; o debug continua fácil de testar.

Resultado medido e ressalvas: [otimizacao-apk-memoria.md](../../otimizacao-apk-memoria.md).
