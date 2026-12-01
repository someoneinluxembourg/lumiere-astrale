-- O banco guarda so' o que a casa escreve (os textos), as chaves da API e as
-- cidades. Nenhum mapa e nenhum dado de nascimento.

create table if not exists texto (
    chave      text primary key,
    conteudo   text not null,
    alterado_em text not null
);

create table if not exists chave_de_api (
    id          integer primary key autoincrement,
    nome        text not null,
    prefixo     text not null,
    resumo      text not null unique,
    criada_em   text not null,
    revogada_em text,
    usada_em    text,
    usos        integer not null default 0
);

create table if not exists cidade (
    id        integer primary key,
    nome      text not null,
    regiao    text,
    pais      text not null,
    latitude  real not null,
    longitude real not null,
    fuso      text not null,
    populacao integer not null
);

create table if not exists nome_de_cidade (
    chave     text not null,
    exibicao  text not null,
    cidade_id integer not null,
    primary key (chave, cidade_id)
) without rowid;

create index if not exists nome_de_cidade_busca on nome_de_cidade (chave);
