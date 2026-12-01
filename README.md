# Passage API

Backend do Passage para gestão de transporte rodoviário, frota, viagens, bilheteria e documentos fiscais simulados.

**Versão: 0.1.0-alpha.1.** Esta alpha é destinada a demonstração e avaliação em ambiente controlado. Utilize com [passage-web da mesma versão](https://github.com/GatesInDev/passage-web/releases/tag/v0.1.0-alpha.1). As limitações e o roteiro de validação estão em [RELEASE.md](RELEASE.md).

## Requisitos

- Java 21.
- Docker Desktop ou Docker Engine com Compose.
- Maven Wrapper incluído no repositório.

Stack: Spring Boot 4.1, Spring Modulith 2.1, Spring Security/JWT, JPA, PostgreSQL 16, Redis 7 e RabbitMQ 3.13.

## Executar localmente

```bash
docker compose up -d
```

O Compose disponibiliza PostgreSQL em `localhost:5433` (`passage_db`, usuário `passage_user`, senha local `passage_password`), Redis em `6379` e RabbitMQ em `5672`. O painel do RabbitMQ está em `http://localhost:15672`, com `guest`/`guest`.

Defina uma chave privada para o token antes de iniciar. Exemplo no PowerShell:

```powershell
$env:API_SECURITY_TOKEN_SECRET = '<YOUR_PRIVATE_RANDOM_SECRET>'
.\mvnw.cmd spring-boot:run
```

Em Linux/macOS:

```bash
export API_SECURITY_TOKEN_SECRET='<YOUR_PRIVATE_RANDOM_SECRET>'
./mvnw spring-boot:run
```

A API atende em `http://localhost:8080/api/v1`. O Swagger está em `http://localhost:8080/swagger-ui/index.html`.

Para executar o pacote da release, suba a infraestrutura e use:

```bash
java -jar api-0.1.0-alpha.1.jar --spring.docker.compose.enabled=false
```

### Primeiro acesso: empresa e administrador

O cadastro de empresas pela API está bloqueado. O primeiro tenant e seu ADMIN precisam ser provisionados no banco depois da primeira inicialização, que cria as tabelas. Não existe uma conta ou senha de demonstração criada automaticamente.

Abra o banco local:

```bash
docker exec -it passage-postgres psql -U passage_user -d passage_db
```

Substitua os valores de demonstração e a senha antes de executar este exemplo **uma única vez em um banco de avaliação**. `pgcrypto` gera o BCrypt compatível com a autenticação. A transação cria empresa e administrador juntos, com o vínculo obrigatório `company_uuid`:

```sql
BEGIN;
CREATE EXTENSION IF NOT EXISTS pgcrypto;
WITH tenant AS (
    INSERT INTO company (
        id, created_at, updated_at, is_active, is_deleted, version,
        corporate_name, document_id, state_registration, state_regulatory_agency
    ) VALUES (
        gen_random_uuid(), now(), now(), true, false, 0,
        'Demo Transport', '11222333000181', 'EXEMPT', 'ANTT'
    ) RETURNING id
)
INSERT INTO users (
    id, created_at, updated_at, is_active, is_deleted, version,
    name, email, password, role, company_uuid
)
SELECT gen_random_uuid(), now(), now(), true, false, 0,
       'Demo Administrator', 'admin@example.com',
       crypt('REPLACE_WITH_PRIVATE_PASSWORD', gen_salt('bf', 12)), 'ADMIN', id
FROM tenant;
COMMIT;
```

Faça login pelo frontend ou em `POST /api/v1/auth/login`, enviando `email` e `password`. Use o `accessToken` retornado em `Authorization: Bearer <token>`. Os demais operadores são cadastrados pela tela de usuários e recebem a empresa do usuário autenticado.

## Configuração

| Variável | Padrão local | Finalidade |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `5433`, `passage_db` | PostgreSQL |
| `DB_USER`, `DB_PASS` | `passage_user`, `passage_password` | Credenciais locais |
| `REDIS_HOST`, `REDIS_PORT` | `localhost`, `6379` | Redis |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | `localhost`, `5672` | RabbitMQ |
| `RABBITMQ_USER`, `RABBITMQ_PASS` | `guest`, `guest` | Credenciais locais |
| `API_SECURITY_TOKEN_SECRET` | fallback de desenvolvimento no código | Definir uma chave própria no ambiente |
| `API_SECURITY_TOKEN_EXPIRATION_HOURS` | `24` | Validade do JWT |
| `SERVER_PORT` | `8080` | Porta HTTP |
| `SPRING_DOCKER_COMPOSE_ENABLED` | configuração padrão do Spring | Use `false` com infraestrutura externa |

O frontend usa `/api/v1` na mesma origem. Em desenvolvimento, seu proxy encaminha para `8080`. Para o build publicado, configure o proxy reverso conforme o README do frontend.

## Módulos e permissões

| Módulo | Funcionalidade |
|---|---|
| `iam` | Login JWT e gestão de usuários da empresa |
| `fleet` | Empresa, ônibus, motoristas e layout dos assentos |
| `route` | Rotas, localidades e operação por empresa |
| `trip` | Agenda, alocação de ônibus/motorista, preço e ciclo da viagem |
| `ticket` | Venda, consulta, alteração e cancelamento de passagens |
| `integration` | Emissão assíncrona, consulta, reenvio e cancelamento fiscal simulados |
| `shared` | Entidades base, exceções e respostas de erro |

| Perfil | Escopo |
|---|---|
| `ADMIN` | Gestão da própria empresa, inclusive usuários, frota, viagens, bilheteria e fiscal |
| `FLEET_MANAGER` | Usuários permitidos e gestão de frota, rotas e viagens da própria empresa; não cria nem promove ADMIN |
| `TICKET_SELLER` | Rotas/viagens da empresa, consulta de assentos, venda e alteração de passagens e consulta/reenvio fiscal |
| `INSPECTOR` | Rotas/viagens da empresa e consulta individual de passagens e documentos fiscais |
| `CUSTOMER` | Catálogo de rotas e viagens de todas as empresas; sem acesso aos cadastros operacionais |

Operadores, inclusive ADMIN, precisam estar vinculados a uma empresa. Empresa enviada no payload não concede acesso a outro tenant. Consultas operacionais filtram a empresa da identidade autenticada. UUIDs de outra empresa retornam 404 ou 403 conforme o endpoint.

`GET /buses/{busId}/seats` e `GET /buses/{busId}/seats/{id}` permitem bilheteiros da empresa do ônibus. Escritas de assentos continuam restritas a ADMIN e FLEET_MANAGER.

Os contratos internos `FleetApi`, `RouteApi`, `TripApi` e `TicketApi` são usados entre módulos. Eles não substituem autorização HTTP: o caso de uso chamador valida a empresa e a operação antes de usar o resultado.

## Endpoints

Prefixo: `/api/v1`. Consulte os DTOs e contratos atuais no Swagger.

| Recurso | Operações |
|---|---|
| `/auth/login` | POST público |
| `/users` | POST, GET; GET/PUT/DELETE por UUID |
| `/companies` | GET; GET/PATCH/DELETE por UUID; POST bloqueado |
| `/buses`, `/drivers` | POST, GET; GET/PUT/DELETE por UUID |
| `/buses/{busId}/seats` | POST, GET; GET/PUT/DELETE por UUID |
| `/routes`, `/trips`, `/tickets` | POST, GET; GET/PUT/DELETE por UUID |
| `/fiscal-documents` | GET; GET por UUID; POST `/{id}/retry` e `/{id}/cancel` |

Exclusões são lógicas. Registros excluídos não retornam nas consultas. O cadastro de ônibus e motoristas usa a empresa autenticada. Assentos pertencem ao ônibus da URL; a capacidade considera os ativos e não excluídos. O preço e o horário da passagem vêm da viagem.

## Testar e empacotar

Execute os testes com um PostgreSQL exclusivo de testes, configurado pelas variáveis `DB_*`, e Redis/RabbitMQ disponíveis. Não execute a suíte contra dados que precise preservar.

```bash
./mvnw -B -ntp -Dspring.docker.compose.enabled=false verify
```

No Windows use `.\mvnw.cmd` com os mesmos argumentos. O pacote fica em `target/api-0.1.0-alpha.1.jar`.

A suíte cobre fronteiras do Spring Modulith, autenticação, perfis, CRUDs, exclusão lógica, isolamento por empresa, agenda de viagens, venda/alteração de passagens e fluxo fiscal simulado. O CI executa `verify` com serviços isolados e disponibiliza o JAR e os relatórios.

## Desenvolvimento

`develop` é a branch principal de desenvolvimento. Crie branches de trabalho a partir dela e envie PRs para `develop`. Tags de release apontam para commits validados; não mova uma tag publicada.

A aplicação é um monólito modular: o pacote raiz de cada módulo contém sua API pública; implementações ficam em `.internal`. Referências entre módulos usam UUIDs e APIs públicas. Preserve as fronteiras verificadas pelo Spring Modulith, os serviços existentes e o isolamento por tenant.

O PR de documentação amplo #41 permanece fora desta alpha: ele antecede alterações recentes de autorização e precisa ser atualizado antes da incorporação.
