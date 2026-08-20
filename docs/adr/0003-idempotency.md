# ADR 0003 — Idempotência por chave e fingerprint

- Status: aceito
- Data: 2026-08-14

## Context

Clientes HTTP repetem requisições após timeouts e podem reutilizar uma chave por engano. Sem coordenação persistida, retries concorrentes podem duplicar efeitos ou produzir respostas ambíguas.

## Decision

Exigir `Idempotency-Key` em comandos monetários, adquirir um advisory lock transacional PostgreSQL derivado da chave e persistir chave única com SHA-256 do tipo, contas e valor normalizado.

## Consequences

Retries, inclusive concorrentes e direcionados a contas diferentes, são serializados antes da leitura da chave. O mesmo comando devolve a transação original; payload incompatível falha com conflito. A solução vincula essa garantia ao PostgreSQL, uma dependência já assumida pela aplicação.
