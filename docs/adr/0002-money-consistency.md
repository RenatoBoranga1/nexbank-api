# ADR 0002 — Consistência monetária

- Status: aceito
- Data: 2026-08-14

## Context

Saldo financeiro não tolera erro binário de ponto flutuante, arredondamento silencioso, débito parcial ou corrida entre comandos concorrentes.

## Decision

Representar valores com `BigDecimal` e escala 2, proibir arredondamento implícito, validar saldo no domínio e no PostgreSQL, e adquirir locks pessimistas. Transferências bloqueiam UUIDs em ordem estável.

## Consequences

Saques concorrentes não podem produzir saldo negativo e transferências são atômicas. A estratégia prioriza correção; throughput deve ser medido antes de adotar locking otimista ou particionamento.
