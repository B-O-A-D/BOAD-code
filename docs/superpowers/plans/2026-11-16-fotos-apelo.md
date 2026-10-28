# Fotos no apelo Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Adicionar até três fotos privadas à mensagem exibida antes da desativação.

**Architecture:** Um repositório importa imagens da galeria, reduz e salva cópias no armazenamento privado. Um controlador de UI oferece seleção e remoção na configuração inicial e nas configurações, e exibe as cópias na etapa de reflexão.

**Tech Stack:** Kotlin, Android Views, Storage Access Framework, armazenamento privado do app.

**Spec:** `docs/superpowers/specs/2026-11-16-fotos-apelo-design.md`

## Global Constraints

- No máximo três fotos; mensagem obrigatória.
- Fotos somente locais, sem permissão ampla de galeria.
- Importação fora da thread principal.

## Review Focus

- Seleção acima do limite aceita somente os espaços disponíveis.
- Arquivo inválido não aparece como foto salva.
- Remover uma foto libera espaço e elimina sua cópia privada.
- Reinício do app preserva fotos salvas.
- Ausência de fotos mantém a tela de reflexão limpa.

## Tasks

- [x] Testar e implementar a regra de limite de três fotos.
- [x] Implementar importação reduzida e armazenamento privado, com remoção.
- [x] Adicionar seleção e miniaturas na configuração inicial e nas configurações.
- [x] Exibir as fotos na etapa de reflexão e validar no emulador.
