-- Uma linha só: os números que o líder pode ajustar.
create table regras (
    id integer primary key check (id = 1),
    jogos_minimo integer not null,
    ataques_na_raide integer not null,
    doacoes_no_mes integer not null,
    dias_no_cla integer not null,
    dias_sem_atividade integer not null
);
insert into regras values (1, 4000, 5, 100, 15, 5);

-- Decisão do líder sobre uma pessoa no mês, por cima dos requisitos.
create table sorteio_ajuste (
    id uuid primary key,
    mes varchar(7) not null,
    pessoa_id uuid not null references pessoa (id) on delete cascade,
    incluir boolean not null,
    motivo varchar(300) not null,
    unique (mes, pessoa_id)
);

-- Refazer cria outra linha: vale a de maior "ordem", e as anteriores ficam registradas.
create table sorteio (
    id uuid primary key,
    cla_tag varchar(20) not null,
    mes varchar(7) not null,
    ordem integer not null,
    realizado_em timestamptz not null,
    motivo varchar(300),
    unique (cla_tag, mes, ordem)
);

-- O nome fica copiado para o registro não mudar; apagar os dados pessoais o substitui.
create table sorteio_participante (
    id uuid primary key,
    sorteio_id uuid not null references sorteio (id) on delete cascade,
    pessoa_id uuid references pessoa (id) on delete set null,
    nome varchar(100) not null,
    motivo_inclusao varchar(300),
    vencedor boolean not null
);
create index sorteio_participante_sorteio on sorteio_participante (sorteio_id);
