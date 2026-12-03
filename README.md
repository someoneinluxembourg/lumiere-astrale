# Lumière Astrale

O mapa astral pelo site e por API, nas cores da Lumière de la Liberté.

- **Cálculo:** Swiss Ephemeris (a biblioteca oficial em C, chamada direto do Java 25 pela API de funções externas), com os arquivos de efemérides de 1800 a 2399.
- **Corpos:** Sol, Lua, os planetas até Plutão, Nodo Norte e Sul (verdadeiros), Lilith (média) e Quíron, além do Ascendente e do Meio do Céu.
- **Casas:** Placidus, Koch, Regiomontanus, Campanus, Porfírio, casas iguais e signos inteiros. Além dos círculos polares, Placidus e Koch caem em Porfírio, com aviso.
- **Zodíaco:** tropical, ou sideral (Lahiri).
- **Cidades:** GeoNames (cidades com mais de mil habitantes, CC BY 4.0), com o fuso IANA. A hora local vira tempo universal com o fuso e o horário de verão daquele dia; a hora que não existiu ou que aconteceu duas vezes no relógio gera aviso.
- **Privacidade:** nenhum mapa e nenhum dado de nascimento fica guardado. O mapa vem por POST, e não com a data no endereço.

## Textos editáveis

Em `/admin` (usuário e senha da configuração) ficam todos os textos do site e das interpretações: os do site, os planetas, signos, casas, aspectos, elementos, fases da Lua e os moldes das frases. Também ficam lá os textos próprios de cada planeta em cada signo e em cada casa; enquanto vazios, a leitura é montada pelos moldes.

O padrão está em `src/main/resources/textos-padrao.txt`. O que se edita fica no banco e vale no lugar do padrão; "Restaurar o padrão" desfaz a edição.

## API

Só com chave, criada em `/admin/chaves`:

```
POST /api/v1/mapa       Authorization: Bearer la_…
{ "data": "1987-03-14", "hora": "14:30", "cidadeId": 3390760, "casas": "P", "zodiaco": "tropical", "textos": true }

POST /api/v1/mapa.svg   (o mesmo corpo; devolve a roda)
POST /api/v1/mapa.pdf   (o mesmo corpo; o mapa em PDF, com as leituras)
GET  /api/v1/cidades?q=recife

POST /api/v1/transitos  o nascimento + "momento" ("2026-12-02T10:00" no fuso do nascimento, ou em UTC com "Z";
                        padrão agora), "de" e "ate" (as datas exatas dos lentos; padrão 12 meses, no máximo 24)
POST /api/v1/revolucao  o nascimento + "ano" (padrão o que está valendo) e "onde": {"cidadeId": …} (padrão o lugar do nascimento)
POST /api/v1/sinastria  { "a": { nascimento }, "b": { nascimento }, "textos": true }
                        cada um também em .svg (a roda; dupla nos trânsitos e na sinastria) e .pdf
POST /api/v1/almanaque  { "data": "2026-12-03", "cidadeId": 2960316 }  (ou latitude, longitude e fuso)
                        o nascer e o pôr do Sol, as 24 horas planetárias, a Lua (fase, iluminação, signo,
                        mudanças de signo e Lua fora de curso), as fases do mês e os planetas do dia
```

No lugar de `cidadeId`, pode ir `latitude`, `longitude` e `fuso` (`America/Recife` ou `-03:00`). Sem a hora, `"semHora": true`.

## Rodar

```
echo "ASTRALE_ADMIN_SENHA=…" > .env
docker compose up -d --build        # escuta em 127.0.0.1:8300
```

Variáveis: `ASTRALE_ADMIN_USUARIO` (padrão `admin`), `ASTRALE_ADMIN_SENHA`, `ASTRALE_ENDERECO` (o endereço público, para o sitemap), `ASTRALE_REPOSITORIO` (onde o código está publicado, para o link do rodapé; sem ele, o link vai para `/codigo-fonte`), `ASTRALE_ESCUTA`, `ASTRALE_MEMORIA` (padrão `768m`), `ASTRALE_COPIAS` (pasta das cópias diárias).

Desenvolvimento: compile a Swiss Ephemeris (`make libswe.so` no repositório oficial) e aponte `ASTRALE_SWISSEPH`, `ASTRALE_EFEMERIDES` e `ASTRALE_GEONAMES`; os testes recebem `-Dastrale.swisseph.biblioteca=… -Dastrale.swisseph.efemerides=…`.

## Cópias

Todo dia às 3h30 (UTC) e a cada subida, os textos editados e as chaves da API vão para `ASTRALE_COPIAS` (na imagem, `/dados/copias`), um arquivo por dia, `astrale-AAAA-MM-DD.db`, guardando os últimos 30. As cidades ficam de fora: voltam do GeoNames. Para restaurar, com o serviço parado:

```
sqlite3 astrale.db "attach 'copias/astrale-AAAA-MM-DD.db' as c;
  insert or replace into texto select * from c.texto;
  insert or replace into chave_de_api select * from c.chave_de_api;"
```

## Licença

GNU Affero General Public License, versão 3 (arquivo `LICENSE`). Quem usa o serviço pela rede baixa o código-fonte em `/codigo-fonte` (o pacote da versão que está rodando), e o rodapé aponta para o repositório quando `ASTRALE_REPOSITORIO` está definido. O daqui: https://github.com/someoneinluxembourg/lumiere-astrale

A Swiss Ephemeris é usada sob a AGPL; as letras (Marcellus, Source Sans 3, Noto Sans Symbols) sob a SIL Open Font License, cujos textos acompanham as fontes.
