# ADR 0001 — Monolito modular

- Status: aceito
- Data: 2026-08-14

## Context

Operações bancárias precisam compartilhar atomicidade e regras consistentes, mas o projeto não possui requisitos de escala ou ownership que justifiquem distribuição prematura.

## Decision

Organizar o backend por capacidades (`auth`, `customer`, `account`, `transaction`, `audit`) no mesmo processo e banco transacional.

## Consequences

Atomicidade financeira permanece local e a operação é simples. Fronteiras de pacote permitem extração futura, mas microsserviços só serão considerados diante de requisitos independentes de escala ou ownership.
