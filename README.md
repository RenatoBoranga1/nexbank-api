# NexBank API

API bancária modular para cadastro de clientes, abertura de contas e execução consistente de depósitos, saques e transferências.

## Visão executiva

O NexBank é um backend de portfólio focado nos pontos que tornam operações monetárias diferentes de um CRUD comum: precisão decimal, atomicidade, idempotência, concorrência, trilha de auditoria e autorização por menor privilégio.

O projeto foi criado como **modular monolith**. Cada capacidade possui seu próprio pacote e fronteira, mas compartilha uma transação PostgreSQL, evitando complexidade distribuída sem requisito de escala que a justifique.

## Capacidades

- clientes e contas com identificadores UUID gerados em runtime
- depósitos, saques e transferências com `BigDecimal(19,2)`
- saldo não negativo protegido no domínio e por constraint do PostgreSQL
- idempotência por `Idempotency-Key`, advisory lock transacional e fingerprint SHA-256 do comando
- locks pessimistas e ordem estável de aquisição em transferências
- transação única para débito, crédito, registro financeiro e auditoria
- JWT HMAC-SHA256, BCrypt e RBAC `USER`/`ADMIN`
- PostgreSQL/Flyway, OpenAPI, Actuator, logs ECS, Docker e CI
- testes reais de integração e concorrência com Testcontainers

## Arquitetura

```mermaid
flowchart LR
    Client["HTTP client"] --> Security["JWT / RBAC"]
    Security --> Modules["NexBank modular monolith"]
    subgraph Modules
      Auth["auth"]
      Customer["customer"]
      Account["account"]
      Transaction["transaction"]
      Audit["audit"]
    end
    Transaction --> Account
    Account --> Customer
    Transaction --> Audit
    Modules --> JPA["Spring Data JPA"]
    JPA --> PostgreSQL["PostgreSQL 17"]
    Flyway["Flyway"] --> PostgreSQL
```

### Consistência de transferência

```mermaid
sequenceDiagram
    participant C as Client
    participant T as TransactionService
    participant A as Source account
    participant B as Target account
    participant DB as PostgreSQL
    C->>T: transfer + Idempotency-Key
    T->>DB: advisory lock da chave + fingerprint
    T->>DB: lock accounts in UUID order
    T->>A: debit BigDecimal
    T->>B: credit BigDecimal
    T->>DB: save transaction + audit
    DB-->>T: commit atomically
    T-->>C: transaction response
```

Se a mesma chave for repetida, inclusive concorrentemente, o PostgreSQL serializa o acesso à chave. O mesmo comando devolve a resposta original sem novo efeito financeiro; payload diferente retorna `409 Conflict`.

## Stack

- Java 21 e Spring Boot 4.1
- Spring MVC, Validation, Data JPA e Security
- OAuth2 Resource Server / JWT
- PostgreSQL 17 e Flyway
- springdoc-openapi e Swagger UI
- Actuator e logging estruturado ECS
- Maven Wrapper e JaCoCo
- JUnit, MockMvc e Testcontainers
- Docker, Compose e GitHub Actions

## Segurança

| Rotas | Permissão |
| --- | --- |
| `/api/v1/auth/register`, `/api/v1/auth/login` | públicas |
| health/info e OpenAPI/Swagger | públicas |
| `GET /api/v1/**` | `USER` ou `ADMIN` |
| `GET /api/v1/audit/**` | `ADMIN` |
| mutações em `/api/v1/**` | `ADMIN` |

O `JWT_SECRET` não possui valor funcional padrão. Ele deve estar em Base64, representar ao menos 256 bits e é validado no startup. Senhas são codificadas com BCrypt custo 12. O subject do JWT e o ator de auditoria são UUIDs internos, mantendo e-mail, senha e token fora da trilha. O bootstrap opcional de `ADMIN` depende exclusivamente de variáveis externas fornecidas em conjunto.

Refresh token não faz parte do primeiro escopo. Access tokens curtos atendem à demonstração sem introduzir armazenamento, rotação e revogação de sessões antes de existir um requisito de canal digital de longa duração.

## Endpoints

| Método e rota | Descrição |
| --- | --- |
| `POST /api/v1/auth/register` | cria usuário comum |
| `POST /api/v1/auth/login` | emite access token |
| `POST /api/v1/customers` | cria cliente |
| `GET /api/v1/customers[/{id}]` | lista/busca clientes |
| `POST /api/v1/accounts` | abre conta com saldo zero |
| `GET /api/v1/accounts[/{id}]` | lista/busca contas |
| `POST /api/v1/accounts/{id}/deposits` | credita valor |
| `POST /api/v1/accounts/{id}/withdrawals` | debita valor |
| `POST /api/v1/accounts/{id}/transfers` | transfere entre contas |
| `GET /api/v1/transactions` | lista transações |
| `GET /api/v1/audit` | lista auditoria administrativa |

Toda operação monetária exige o header `Idempotency-Key`, de 8 a 128 caracteres. Valores aceitam no máximo duas casas decimais e precisam ser maiores ou iguais a `0.01`.

## Execução com Docker

```bash
cp .env.example .env
```

Preencha no arquivo local ignorado pelo Git:

```dotenv
DB_PASSWORD=<senha-local-forte>
JWT_SECRET=<base64-de-32-bytes-aleatorios>
```

Gere um segredo exclusivo:

```bash
openssl rand -base64 32
```

Suba o stack:

```bash
docker compose up --build
```

- API: `http://localhost:8080`
- Swagger: `http://localhost:8080/swagger-ui.html`
- Health: `http://localhost:8080/actuator/health`

## Configuração

| Variável | Obrigatória | Padrão |
| --- | --- | --- |
| `DB_URL` | não | `jdbc:postgresql://localhost:5432/nexbank` |
| `DB_USERNAME` | não | `nexbank` |
| `DB_PASSWORD` | sim | nenhum |
| `JWT_SECRET` | sim | nenhum |
| `JWT_ISSUER` | não | `nexbank-api` |
| `JWT_ACCESS_TOKEN_TTL` | não | `PT15M` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | não; sempre juntos | vazio |
| `SERVER_PORT` | não | `8080` |

## Testes

```bash
./mvnw clean verify
```

O gate cobre migrations, retries idempotentes concorrentes, conflito de chave, conservação de dinheiro, rollback por saldo insuficiente e conta bloqueada, comandos inválidos, dois saques concorrentes, autenticação, hashing e RBAC. O PostgreSQL dos testes é real e efêmero, iniciado pelo Testcontainers. O build exige pelo menos 80% de linhas e 45% de branches cobertos.

## Decisões e limites

- PostgreSQL é a fonte de verdade; Redis e cache foram omitidos sem evidência de gargalo.
- Locks pessimistas protegem a consistência local e transferências bloqueiam contas em ordem estável.
- A trilha de auditoria registra ação, UUID do ator e entidade, sem copiar payload financeiro, e-mail ou credenciais.
- O modelo inicial não implementa ledger de partidas dobradas, estorno, tarifas, juros ou conciliação externa.
- O papel `USER` possui leitura, mas operações financeiras permanecem administrativas até existir vínculo seguro entre identidade, cliente e conta.
- Kafka, Kubernetes e microsserviços foram adiados; os limites de módulo deixam caminhos claros para evolução quando houver necessidade comprovada.

## Evolução futura

- ledger de dupla entrada e reversões compensatórias
- vínculo de identidade/cliente e autorização por titularidade
- limites transacionais e motor antifraude
- outbox transacional para integração assíncrona
- observabilidade distribuída e SLOs quando houver múltiplos serviços
- SBOM, assinatura de imagem e pipeline de release após autorização de publicação

## Autor

Renato Boranga
