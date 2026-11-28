# Regras do serviço

## Contas e usuários

Cada conta tem um assinante com pelo menos 18 anos. Usuários compartilhados só podem ser criados pelo titular e ficam vinculados à conta dele. Somente o titular pode adicionar ou remover usuários, mudar o plano e excluir a conta.

Nome, e-mail, senha e idade são validados no cadastro. O e-mail é normalizado e único. Idades devem ser inteiras entre 0 e 130.

## Compartilhamento e planos

| Plano | Convidados adicionais | Catálogo |
|---|---:|---|
| BASIC | 0 | BASIC |
| STANDARD | 2 | BASIC e STANDARD |
| PREMIUM | 4 | Todos os planos |

A adição é rejeitada quando a cota é atingida. Remover um convidado libera uma vaga. Operações simultâneas não podem exceder o limite.

Upgrade mantém convidados e históricos. Downgrade exclui todos os convidados, mesmo que coubessem na nova cota. O assinante e seu histórico são mantidos. Migrar para o mesmo plano retorna conflito sem alterar dados.

## Perfis e conteúdo

| Perfil | Faixa etária | Classificações permitidas |
|---|---|---|
| INFANTIL | 0 a 11 anos | 0 e 12 |
| ADOLESCENTE | 12 a 17 anos | 0, 12 e 16; 18 mediante autorização do assinante |
| ADULTO | 18 anos ou mais | Todas, respeitando o plano |

A autorização adulta é exclusiva de adolescentes e é definida pelo titular no cadastro. A listagem considera o perfil do usuário autenticado e o plano vigente da conta.

No catálogo Premium cada item retorna somente o título. Nos demais planos, retorna título e plano mínimo.

## Reprodução e histórico

Cada filme possui título, gênero, classificação, plano mínimo e duração simulada entre 0 e 10 segundos. A reprodução só conclui após a espera e se o acesso continuar permitido.

Cada conclusão gera um novo registro no histórico individual. Repetições são preservadas, e os resultados seguem a ordem de conclusão. Nenhum usuário pode consultar o histórico de outro.

## Verificação

Os testes de integração usam PostgreSQL e verificam autenticação, autorização, limites de idade, cotas, migração, histórico, CSRF, concorrência e interrupção da reprodução. Execute `mvn clean verify` com o banco de testes configurado.
