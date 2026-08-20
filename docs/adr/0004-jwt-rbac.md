# ADR 0004 — JWT e autorização administrativa inicial

- Status: aceito
- Data: 2026-08-14

## Context

A API precisa autenticar chamadas stateless sem embutir credenciais compartilhadas e ainda não possui vínculo seguro entre usuário, cliente e titularidade de conta.

## Decision

Usar BCrypt, JWT HMAC-SHA256 curto, segredo externo obrigatório e papéis `USER`/`ADMIN`. O subject é o UUID interno do usuário. Escritas e auditoria exigem `ADMIN`; `USER` tem leitura até existir vínculo seguro de titularidade.

## Consequences

O primeiro release privilegia menor acesso. Refresh token e operações self-service são adiados porque exigem modelo adicional de sessão e ownership.
