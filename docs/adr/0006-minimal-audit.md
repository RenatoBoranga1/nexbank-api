# ADR 0006 — Auditoria mínima e pseudônima

- Status: aceito
- Data: 2026-08-20

## Context

Operações financeiras precisam ser rastreáveis, mas copiar payloads, e-mails, senhas ou tokens para a trilha de auditoria aumentaria exposição de dados.

## Decision

Registrar somente ação, UUID do ator autenticado, tipo e UUID do recurso, horário e o sucesso implícito no commit. Operações internas sem identidade usam `system`; falhas que sofrem rollback não geram evento persistido.

## Consequences

A trilha permite correlação operacional sem armazenar credenciais ou e-mail. Investigação de tentativas rejeitadas depende dos logs operacionais e de uma futura política dedicada de eventos de segurança.
