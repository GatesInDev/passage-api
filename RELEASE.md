# Passage API 0.1.0-alpha.1

Primeira pré-release para avaliação do projeto, pareada com passage-web 0.1.0-alpha.1.

## Incluído

- Autenticação e administração de usuários por empresa.
- Gestão de ônibus, motoristas e assentos; consulta de poltronas pelo bilheteiro.
- Rotas, agenda e estados de viagens, validação da frota e conflitos de horários.
- Venda e alteração de passagens, preço derivado da viagem e verificação de ocupação.
- Fluxo assíncrono de documentos fiscais com emissor simulado.
- Isolamento dos operadores, inclusive ADMIN, na empresa autenticada em todos os módulos operacionais.
- Build e testes no CI, com pacote executável publicado como artefato.

## Limitações conhecidas

- A emissão fiscal usa `MockSefazGateway`: não envia documentos à SEFAZ e não produz documentos fiscais com validade real.
- O schema usa Hibernate `ddl-auto=update`; Flyway ainda não tem migrações versionadas. A alpha não fornece atualização ou rollback automático de bancos existentes.
- A primeira empresa e seu ADMIN são provisionados manualmente conforme o README. Não há cadastro público de empresas.
- CUSTOMER mantém consulta ao catálogo de rotas e viagens entre empresas; isso não concede acesso à bilheteria ou aos cadastros de frota.
- Algumas respostas de autenticação/erro ainda usam 403 onde uma futura padronização poderá adotar 401/400.
- A seleção de poltrona não representa reserva temporária. A venda valida ocupação no backend; testes de carga e revisão de concorrência para operação real ficam para a próxima etapa.
- Redis e RabbitMQ estão provisionados, mas a alpha não deve ser interpretada como validação de todos os cenários de recuperação de infraestrutura.

## Instalação e atualização

1. Use os dois repositórios na tag `v0.1.0-alpha.1`.
2. Para avaliação nova, prepare um banco exclusivo e suba a infraestrutura.
3. Defina a chave JWT e execute o JAR. Provisione empresa e ADMIN conforme o README.
4. Inicie o frontend e configure `/api` para a API. Aplique o backend antes do frontend.
5. Para um ambiente existente, faça backup do banco antes da atualização e confira se todos os operadores estão vinculados à empresa correta. ADMIN sem empresa recebe 403 nos módulos operacionais.

Rollback: retorne o par frontend/backend à versão anterior e restaure o backup compatível do banco. Não há migração reversa automática nesta alpha.

## Roteiro de aceite

- Login e navegação entre painel, usuários, ônibus, motoristas, rotas, viagens e passagens.
- Criar ônibus, motorista e assentos com a empresa inferida do login.
- Agendar viagem com frota da empresa; rejeitar horários conflitantes.
- Vender como bilheteiro selecionando uma poltrona; consultar passagem e documento fiscal simulado.
- Repetir a consulta com operador de outra empresa e confirmar ausência dos registros.
- Confirmar que bilheteiro não cria, altera nem exclui assentos.

A suíte automatizada e o empacotamento são verificações distintas de um aceite visual completo ou de um ensaio de carga.

## Validação desta alpha

210 testes aprovados e JAR executável gerado por Maven verify. O JAR foi iniciado em banco novo e validado por HTTP: provisionamento pelo SQL do README, login JWT, criação de ônibus/assento, consulta pelo bilheteiro e bloqueios entre empresas e de escrita.

A tag dispara novamente o CI; os pacotes e SHA256SUMS.txt são publicados pelo workflow somente após sucesso.
