-- Uma pessoa tem várias contas. "Ex-membro" não é gravado: vem de não ter nenhuma conta no clã.
create table pessoa (
    id uuid primary key,
    nome varchar(100) not null,
    -- Só dígitos, com o código do país.
    whatsapp varchar(15),
    ausente_ate date,
    saida_motivo varchar(300),
    aceita_de_volta varchar(10),
    conta_principal varchar(20) references conta (tag)
);

create table observacao (
    id uuid primary key,
    pessoa_id uuid not null references pessoa (id) on delete cascade,
    criada_em timestamptz not null,
    texto varchar(1000) not null
);
create index observacao_pessoa on observacao (pessoa_id, criada_em);

-- Apagar a pessoa solta as contas, que guardam o histórico do jogo.
alter table conta add column pessoa_id uuid references pessoa (id) on delete set null;
create index conta_pessoa on conta (pessoa_id);

-- Conta de fora do clã, vinculada à mão: não tem cargo nem data de entrada.
alter table conta alter column cargo drop not null;
alter table conta alter column entrou_em drop not null;
