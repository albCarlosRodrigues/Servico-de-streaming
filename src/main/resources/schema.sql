CREATE TABLE IF NOT EXISTS conta (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plano VARCHAR(10) NOT NULL CHECK (plano IN ('BASIC','STANDARD','PREMIUM'))
);
CREATE TABLE IF NOT EXISTS usuario (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conta_id BIGINT NOT NULL REFERENCES conta(id) ON DELETE CASCADE,
    nome VARCHAR(100) NOT NULL CHECK (length(trim(nome)) > 0),
    email VARCHAR(254) NOT NULL UNIQUE CHECK (email=lower(trim(email))),
    senha VARCHAR(100) NOT NULL,
    idade INTEGER NOT NULL CHECK (idade BETWEEN 0 AND 130),
    tipo VARCHAR(20) NOT NULL CHECK (tipo IN ('ASSINANTE','NAO_ASSINANTE')),
    permite_adulto BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK (tipo <> 'ASSINANTE' OR idade >= 18),
    CHECK (NOT permite_adulto OR idade BETWEEN 12 AND 17)
);
CREATE UNIQUE INDEX IF NOT EXISTS um_assinante_por_conta ON usuario(conta_id) WHERE tipo='ASSINANTE';
CREATE INDEX IF NOT EXISTS usuarios_da_conta ON usuario(conta_id);
CREATE TABLE IF NOT EXISTS filme (
    id BIGINT PRIMARY KEY,
    titulo VARCHAR(200) NOT NULL UNIQUE,
    genero VARCHAR(50) NOT NULL,
    classificacao INTEGER NOT NULL CHECK (classificacao IN (0,12,16,18)),
    plano_minimo VARCHAR(10) NOT NULL CHECK (plano_minimo IN ('BASIC','STANDARD','PREMIUM')),
    duracao_segundos INTEGER NOT NULL CHECK (duracao_segundos BETWEEN 0 AND 10)
);
CREATE TABLE IF NOT EXISTS historico (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    filme_id BIGINT NOT NULL REFERENCES filme(id),
    assistido_em TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS historico_do_usuario ON historico(usuario_id,assistido_em,id);
