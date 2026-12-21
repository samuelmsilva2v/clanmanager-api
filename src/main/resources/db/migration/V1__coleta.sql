-- As colunas "dados" guardam a resposta da API do jogo como veio: as telas calculam a partir dela.

create table coleta (
    id uuid primary key,
    cla_tag varchar(20) not null,
    inicio timestamptz not null,
    fim timestamptz not null,
    sucesso boolean not null,
    erros text
);
create index coleta_inicio on coleta (inicio);

create table cla (
    tag varchar(20) primary key,
    atualizado_em timestamptz not null,
    dados text not null
);

create table conta (
    tag varchar(20) primary key,
    cla_tag varchar(20) not null,
    nome varchar(100) not null,
    cargo varchar(20) not null,
    cv integer not null,
    no_cla boolean not null,
    -- Primeira coleta em que a conta apareceu (ou voltou); a API não informa a data real de entrada.
    entrou_em timestamptz not null,
    saiu_em timestamptz
);

-- Uma linha por mudança no perfil. Os "_total" são acumulados da vida da conta: a diferença entre dois
-- retratos dá os Jogos do Clã, as doações e o ouro de um período.
create table retrato (
    id uuid primary key,
    conta_tag varchar(20) not null references conta (tag),
    coletado_em timestamptz not null,
    doacoes_temporada integer not null,
    recebidas_temporada integer not null,
    trofeus integer not null,
    estrelas_guerra integer not null,
    preferencia_guerra varchar(10),
    doacoes_total bigint not null,
    jogos_total bigint not null,
    capital_saqueado_total bigint not null,
    capital_doado_total bigint not null,
    -- Soma das conquistas que só andam quando a pessoa joga: serve para detectar ausência.
    progresso bigint not null
);
create index retrato_conta on retrato (conta_tag, coletado_em);

create table mudanca (
    id uuid primary key,
    cla_tag varchar(20) not null,
    conta_tag varchar(20) not null references conta (tag),
    detectada_em timestamptz not null,
    tipo varchar(20) not null,
    de varchar(100),
    para varchar(100)
);
create index mudanca_detectada on mudanca (detectada_em);

create table guerra (
    id varchar(60) primary key,
    cla_tag varchar(20) not null,
    -- Temporada da CWL (AAAA-MM); nula na guerra normal.
    temporada varchar(10),
    -- Falso nas guerras dos outros clãs do grupo da CWL (usadas na classificação).
    nossa boolean not null,
    estado varchar(20) not null,
    inicio timestamptz not null,
    fim timestamptz not null,
    atualizado_em timestamptz not null,
    dados text not null
);
create index guerra_fim on guerra (fim);

create table grupo_cwl (
    id varchar(60) primary key,
    cla_tag varchar(20) not null,
    temporada varchar(10) not null,
    atualizado_em timestamptz not null,
    dados text not null
);

create table raide (
    id varchar(60) primary key,
    cla_tag varchar(20) not null,
    estado varchar(20) not null,
    inicio timestamptz not null,
    fim timestamptz not null,
    -- A API só lista os participantes da raide mais recente.
    com_membros boolean not null,
    atualizado_em timestamptz not null,
    dados text not null
);
create index raide_fim on raide (fim);
