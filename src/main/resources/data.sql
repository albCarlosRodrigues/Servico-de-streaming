INSERT INTO filme(id,titulo,genero,classificacao,plano_minimo,duracao_segundos) VALUES
(1,'Aventura no Jardim','Aventura',0,'BASIC',0),
(2,'Viagem ao Espaco','Ficcao',12,'BASIC',0),
(3,'Missao na Cidade','Acao',16,'BASIC',0),
(4,'Noite de Suspense','Suspense',18,'BASIC',0),
(5,'O Reino das Nuvens','Fantasia',0,'STANDARD',0),
(6,'Exploradores do Mar','Aventura',12,'STANDARD',0),
(7,'A Ultima Corrida','Acao',16,'STANDARD',0),
(8,'O Enigma','Suspense',18,'STANDARD',0),
(9,'Amigos da Floresta','Infantil',0,'PREMIUM',0),
(10,'O Portal','Fantasia',12,'PREMIUM',0),
(11,'Horizonte Perdido','Ficcao',16,'PREMIUM',0),
(12,'A Sombra','Terror',18,'PREMIUM',1)
ON CONFLICT (id) DO NOTHING;
