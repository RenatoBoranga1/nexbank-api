# ADR 0005 — PostgreSQL e Flyway

- Status: aceito
- Data: 2026-08-20

## Context

As garantias de constraint, locking, transação e idempotência precisam ser verificadas no mesmo mecanismo de persistência usado em runtime.

## Decision

Usar PostgreSQL como fonte de verdade, Flyway para evolução versionada do schema e PostgreSQL efêmero via Testcontainers nos testes de integração. O Hibernate apenas valida o schema.

## Consequences

Testes exercitam migrations e semântica reais do banco. O desenvolvimento requer Docker, e recursos específicos como advisory locks tornam a portabilidade uma decisão explícita em vez de uma promessa não testada.
