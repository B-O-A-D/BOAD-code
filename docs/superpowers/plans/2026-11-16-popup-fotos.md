# Fotos em pop-up Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Exigir a passagem pelas fotos antes da mensagem de desativação.

**Architecture:** Progresso da sequência em uma classe pequena e testável; diálogo Android modal sobre a tela de mensagem; fluxo principal só libera ações após concluir a sequência.

**Tech Stack:** Kotlin, Android Views, Dialog, testes JUnit e emulador Android.

**Spec:** `docs/superpowers/specs/2026-11-16-popup-fotos-design.md`

## Global Constraints

- Até três fotos existentes no armazenamento privado.
- Mensagem e tela de duração permanecem como estão.
- Sem fotos, fluxo direto à mensagem.

## Review Focus

- Uma, duas e três fotos exigem o mesmo número de avanços.
- Retornar ao app no meio da sequência não pula fotos.
- Novo pedido começa pela primeira foto.
- Botão Voltar e toque fora não pulam o pop-up.
- Fotos não podem ser removidas durante o pedido.

## Tasks

- [x] Testar e implementar o progresso sequencial.
- [x] Criar pop-up com foto inteira, contador, avançar e manter proteção.
- [x] Integrar ao fim da pausa e retirar fotos da tela de mensagem.
- [x] Bloquear edição das fotos durante o pedido e validar no emulador.
