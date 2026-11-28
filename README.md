# Serviço de Streaming

API REST para gerenciamento de contas, assinantes, usuários compartilhados e catálogo de filmes. O serviço combina planos de acesso, perfis por faixa etária e permissões individuais para controlar a disponibilidade de conteúdo e registrar o histórico de cada usuário.

## Funcionalidades

- Cadastro de assinantes e criação de contas com plano contratado.
- Autenticação por sessão, proteção CSRF e armazenamento de senhas com BCrypt.
- Gerenciamento de usuários compartilhados pelo titular da conta.
- Controle de cotas com validação transacional para requisições simultâneas.
- Catálogo filtrado pelo plano da conta e pelo perfil do usuário autenticado.
- Migração de planos com atualização das permissões de acesso.
- Reprodução simulada e histórico individual com ordenação cronológica e repetições.

A reprodução simula a duração do filme por até 10 segundos e registra sua conclusão. O serviço não transmite arquivos de vídeo.

## Tecnologias

| Tecnologia | Aplicação |
|---|---|
| Java 21 | Linguagem e plataforma de execução |
| Spring Boot | Configuração e execução da aplicação |
| Spring Web | Endpoints REST |
| Spring Security | Autenticação, sessões e proteção CSRF |
| Spring JDBC | Persistência com consultas parametrizadas |
| PostgreSQL 18 | Banco de dados relacional |
| Maven | Gerenciamento de dependências e build |
| JUnit 5 e MockMvc | Testes de integração e das APIs |

## Planos e perfis

| Plano | Usuários compartilhados adicionais | Acesso ao catálogo |
|---|---:|---|
| Basic | 0 | Filmes Basic |
| Standard | 2 | Filmes Basic e Standard |
| Premium | 4 | Todos os planos |

Cada usuário possui um perfil calculado pela idade:

| Perfil | Idade | Classificações disponíveis |
|---|---|---|
| Infantil | Até 11 anos | 0 e 12 anos |
| Adolescente | De 12 a 17 anos | 0, 12 e 16 anos; conteúdo de 18 anos mediante autorização do titular |
| Adulto | A partir de 18 anos | Todas as classificações, respeitando o plano |

Somente o assinante pode adicionar ou remover usuários, alterar o plano e excluir a conta. No upgrade, os usuários compartilhados são mantidos. No downgrade, todos são removidos e a nova cota passa a valer para novos cadastros.

## Organização

O domínio reúne conta, usuário, plano, perfil, filme e histórico. A aplicação está organizada em cinco áreas:

- `domain`: modelos e regras de acesso por plano e perfil.
- `service`: operações de conta, autorização de conteúdo e reprodução.
- `persistence`: acesso ao PostgreSQL com JDBC Template.
- `api`: controladores, validação de entrada e respostas de erro.
- `security`: autenticação, sessões e proteção das requisições.

As operações de gerenciamento usam transações e bloqueio da conta para garantir as cotas sob concorrência. Cada reprodução concluída gera um registro independente no histórico, preservando filmes assistidos mais de uma vez.

## Principais endpoints

| Método | Endpoint | Operação |
|---|---|---|
| POST | `/api/contas` | Criar conta e assinante |
| POST | `/api/sessoes` | Autenticar |
| POST | `/api/sessoes/sair` | Encerrar sessão |
| GET | `/api/csrf` | Obter token CSRF |
| GET | `/api/usuarios/me` | Consultar usuário autenticado |
| POST | `/api/conta/usuarios` | Adicionar usuário compartilhado |
| DELETE | `/api/conta/usuarios/{id}` | Remover usuário compartilhado |
| DELETE | `/api/conta` | Excluir conta e usuários vinculados |
| GET | `/api/conta/cota` | Consultar cota de compartilhamento |
| PUT | `/api/conta/plano` | Alterar plano |
| GET | `/api/filmes` | Listar catálogo disponível |
| POST | `/api/filmes/{id}/assistir` | Simular reprodução de um filme |
| GET | `/api/historico` | Consultar histórico individual |

## Executar

É necessário ter Java 21 e Maven instalados, além do PostgreSQL em execução. Crie os bancos `streaming` e `streaming_test`, com acesso para o usuário `streaming`, e configure a senha na variável de ambiente `DB_PASSWORD`.

```powershell
$env:DB_PASSWORD = 'sua_senha'
mvn spring-boot:run
```

A aplicação fica disponível em `http://127.0.0.1:8080`. Também é possível executar a classe `StreamingApplication` diretamente pela IDE.

A conexão padrão usa `localhost:5432/streaming`. As variáveis `DB_URL`, `DB_USER`, `DB_PASSWORD` e `PORT` permitem ajustar a execução. Para os testes, `TEST_DB_URL` configura a conexão com um banco separado. O Spring Boot cria as tabelas e carrega um catálogo inicial de filmes.

## Testes

```powershell
mvn clean verify
```

A suíte usa PostgreSQL real e cobre autenticação, autorização, cotas, perfis etários, migração de planos, histórico, concorrência e interrupção da reprodução. Os relatórios ficam em `target/surefire-reports`.
