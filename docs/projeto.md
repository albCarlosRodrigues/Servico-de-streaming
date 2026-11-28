# Arquitetura do serviço

O serviço usa Java 21, Spring Boot, Spring Security, JDBC Template e PostgreSQL. As interfaces HTTP recebem dados validados, os serviços coordenam as regras e transações, e o repositório concentra consultas parametrizadas.

## Domínio

- Conta: agrega o plano contratado e os usuários vinculados.
- Usuário: pertence a uma conta e possui identidade, credenciais, idade e tipo de acesso.
- Plano: determina o catálogo disponível e a cota de compartilhamento.
- Perfil: calculado pela idade, determina as classificações permitidas.
- Filme: contém título, gênero, classificação, plano mínimo e duração simulada.
- Histórico: registra uma reprodução concluída, relacionando usuário, filme e instante.

## Segurança

A identidade das operações vem da sessão autenticada. O cadastro não permite escolher papéis ou perfis arbitrários. Senhas são armazenadas com BCrypt e não são expostas pelas respostas HTTP.

Sessões usam o ID permanente do usuário. A remoção de um usuário impede o acesso por uma sessão antiga, mesmo se o e-mail for cadastrado novamente. Requisições de escrita exigem token CSRF.

## Transações e concorrência

Adição, remoção e migração bloqueiam a linha da conta durante a transação. Isso mantém a validação e o consumo da cota na mesma operação. As chaves estrangeiras garantem os vínculos e a exclusão em cascata dos usuários e históricos de uma conta removida.

A reprodução valida o acesso antes da espera e novamente antes do registro. A espera não mantém uma transação aberta. Interrupção, remoção do usuário ou perda de autorização impedem a gravação do histórico.

O histórico armazena uma linha por conclusão, incluindo repetições, e retorna os registros ordenados pelo instante e pelo ID como desempate.

## Execução e persistência

A aplicação inicia pelo Maven, pelo JAR ou pelo método main na IDE. O PostgreSQL é administrado externamente. A configuração padrão usa a porta 5432, com bancos separados para aplicação e testes. Credenciais são fornecidas por variáveis de ambiente.

O schema define chaves, restrições e índices. O catálogo inicial é carregado de forma idempotente, sem sobrescrever filmes existentes.
