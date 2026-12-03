package org.lumiere.astrale.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lumiere.astrale.copias.Copias;
import org.lumiere.astrale.textos.Textos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

@SpringBootTest
@AutoConfigureMockMvc
class SiteTest {

    static Path banco;

    @BeforeAll
    static void temABiblioteca() {
        assumeTrue(Files.exists(Path.of(lib())), "sem a libswe.so");
    }

    static String lib() {
        return System.getProperty("astrale.swisseph.biblioteca", "/opt/lumiere-astrale/.local/swisseph/libswe.so");
    }

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry r) throws Exception {
        banco = Files.createTempFile("astrale-teste", ".db");
        r.add("spring.datasource.url", () -> "jdbc:sqlite:" + banco);
        r.add("astrale.biblioteca", SiteTest::lib);
        r.add("astrale.efemerides", () -> System.getProperty("astrale.swisseph.efemerides", "/opt/lumiere-astrale/.local/swisseph/ephe"));
        r.add("astrale.geonames", () -> "/nao/existe");
        r.add("astrale.admin.senha", () -> "senha-de-teste");
        r.add("astrale.copias", () -> banco.resolveSibling(banco.getFileName() + "-copias").toString());
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    Textos textos;
    @Autowired
    ChavesDeApi chaves;
    @Autowired
    Copias copias;

    @BeforeEach
    void umaCidade() {
        jdbc.sql("insert or ignore into cidade values (3390760, 'Recife', 'Pernambuco', 'BR', -8.05389, -34.88111, 'America/Recife', 1653461)").update();
        jdbc.sql("insert or ignore into nome_de_cidade values ('recife', 'Recife', 3390760)").update();
    }

    @Test
    void aPaginaInicialEOFormulario() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Faça o seu mapa")))
                // sem repositorio configurado, o rodape aponta para o pacote desta versao
                .andExpect(content().string(containsString("href=\"/codigo-fonte\"")))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")));
    }

    @Test
    void oMapaPeloSite() throws Exception {
        mvc.perform(post("/mapa").param("nome", "Ana").param("data", "1987-03-14").param("hora", "14:30")
                        .param("cidadeId", "3390760"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<svg")))
                .andExpect(content().string(containsString("Sol em Peixes")))
                .andExpect(content().string(containsString("America/Recife (UTC−03:00)")))
                .andExpect(content().string(containsString("noindex")));
    }

    @Test
    void semCidadeVoltaComOErro() throws Exception {
        mvc.perform(post("/mapa").param("data", "1987-03-14").param("hora", "14:30"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(containsString("Escolha a cidade")));
    }

    @Test
    void aBuscaDeCidades() throws Exception {
        mvc.perform(get("/cidades").param("q", "Réci"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3390760))
                .andExpect(jsonPath("$[0].rotulo").value("Recife, Pernambuco, Brasil"));
    }

    @Test
    void aApiPedeChave() throws Exception {
        mvc.perform(post("/api/v1/mapa").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/mapa").header("Authorization", "Bearer la_falsa").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aApiComChave() throws Exception {
        String chave = chaves.criar("Teste");
        mvc.perform(post("/api/v1/mapa").header("Authorization", "Bearer " + chave).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"1987-03-14\",\"hora\":\"14:30\",\"cidadeId\":3390760,\"textos\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corpos[0].chave").value("sol"))
                .andExpect(jsonPath("$.corpos[0].signo.chave").value("peixes"))
                .andExpect(jsonPath("$.corpos[0].glifo").value("☉"))
                .andExpect(jsonPath("$.corpos[0].signo.glifo").value("♓"))
                .andExpect(jsonPath("$.aspectos[0].tipoNome").exists())
                .andExpect(jsonPath("$.momento.deslocamento").value("-03:00"))
                .andExpect(jsonPath("$.casas.cuspides.length()").value(12))
                .andExpect(jsonPath("$.corpos[0].interpretacaoHtml").exists());
        mvc.perform(post("/api/v1/mapa.svg").header("X-Api-Key", chave).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"1987-03-14\",\"latitude\":49.61,\"longitude\":6.13,\"fuso\":\"Europe/Luxembourg\",\"semHora\":true}"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<svg")));
        mvc.perform(post("/api/v1/mapa").header("X-Api-Key", chave).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"1987-03-14\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.campo").value("hora"));
    }

    @Test
    void aChaveRevogadaParaDeValer() throws Exception {
        String chave = chaves.criar("Revogar");
        long id = chaves.todas().stream().filter(c -> c.nome().equals("Revogar")).findFirst().orElseThrow().id();
        chaves.revogar(id);
        mvc.perform(get("/api/v1/cidades").param("q", "rec").header("X-Api-Key", chave)).andExpect(status().isUnauthorized());
    }

    @Test
    void aEdicaoPedeLogin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin").with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Planeta no signo")));
    }

    @Test
    void oTextoEditadoApareceNoSiteERestaurarVolta() throws Exception {
        mvc.perform(post("/admin/textos/site.inicio.subtitulo").with(user("admin").roles("ADMIN")).with(csrf())
                        .param("conteudo", "Um céu **só seu**."))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/")).andExpect(content().string(containsString("Um céu <strong>só seu</strong>.")));
        mvc.perform(post("/admin/textos/site.inicio.subtitulo/restaurar").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/")).andExpect(content().string(not(containsString("só seu"))));
    }

    @Test
    void aCombinacaoEscritaValeNoLugarDaFraseMontada() throws Exception {
        textos.salvar("combinacao.sol.signo.peixes", "Texto próprio do Sol em Peixes.");
        try {
            mvc.perform(post("/mapa").param("data", "1987-03-14").param("hora", "14:30").param("cidadeId", "3390760"))
                    .andExpect(content().string(containsString("Texto próprio do Sol em Peixes.")));
        } finally {
            textos.restaurar("combinacao.sol.signo.peixes");
        }
        // restaurada, volta o rascunho, e nao a frase dos moldes
        mvc.perform(post("/mapa").param("data", "1987-03-14").param("hora", "14:30").param("cidadeId", "3390760"))
                .andExpect(content().string(containsString("Com o Sol em Peixes, a identidade")))
                .andExpect(content().string(containsString("Na casa 8, o Sol mergulha")));
    }

    @Test
    void semCsrfAEdicaoRecusa() throws Exception {
        mvc.perform(post("/admin/textos/site.inicio.subtitulo").with(user("admin").roles("ADMIN")).param("conteudo", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aCopiaLevaOsTextosEAsChaves() throws Exception {
        textos.salvar("site.inicio.titulo", "Titulo da copia");
        chaves.criar("Copia");
        Path copia = copias.copiar();
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + copia);
             var rs = c.createStatement().executeQuery(
                     "select (select count(*) from texto where conteudo = 'Titulo da copia'), (select count(*) from chave_de_api)")) {
            rs.next();
            org.junit.jupiter.api.Assertions.assertEquals(1, rs.getInt(1));
            org.junit.jupiter.api.Assertions.assertTrue(rs.getInt(2) >= 1);
        }
        textos.restaurar("site.inicio.titulo");
    }

    @Test
    void osOutrosMapasDoMesmoNascimento() throws Exception {
        String[][] nasc = {{"data", "1987-03-14"}, {"hora", "14:30"}, {"cidadeId", "3390760"}, {"casas", "R"}, {"nome", "Ana"}};
        var t = post("/transitos").param("momento", "2026-12-02T10:00");
        var r = post("/revolucao").param("ano", "2026");
        var p = post("/mapa.pdf");
        for (String[] x : nasc) {
            t.param(x[0], x[1]);
            r.param(x[0], x[1]);
            p.param(x[0], x[1]);
        }
        mvc.perform(t).andExpect(status().isOk()).andExpect(content().string(containsString("O céu do momento")))
                .andExpect(content().string(containsString("Os grandes trânsitos do período")));
        mvc.perform(r).andExpect(status().isOk()).andExpect(content().string(containsString("Revolução solar 2026")))
                .andExpect(content().string(not(containsString("Mais do seu céu"))));
        mvc.perform(p).andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf"));

        var sem = post("/sinastria");
        var com = post("/sinastria").param("b.data", "1990-05-01").param("b.hora", "08:00").param("b.cidadeId", "3390760")
                .param("b.nome", "Bia");
        for (String[] x : nasc) {
            sem.param("a." + x[0], x[1]);
            com.param("a." + x[0], x[1]);
        }
        mvc.perform(sem).andExpect(status().isOk()).andExpect(content().string(containsString("Com quem você quer comparar?")));
        mvc.perform(com).andExpect(status().isOk()).andExpect(content().string(containsString("Ana e Bia")))
                .andExpect(content().string(containsString("Aspectos entre os dois")));
    }

    @Test
    void oMapaOfereceOsOutros() throws Exception {
        mvc.perform(post("/mapa").param("data", "1987-03-14").param("hora", "14:30").param("cidadeId", "3390760"))
                .andExpect(content().string(containsString("Mais do seu céu")))
                .andExpect(content().string(containsString("action=\"/sinastria\"")));
    }

    @Test
    void oAlmanaquePelaApi() throws Exception {
        String chave = chaves.criar("Almanaque");
        mvc.perform(post("/api/v1/almanaque").header("Authorization", "Bearer " + chave).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"2026-12-03\",\"cidadeId\":3390760}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regenteDoDia.chave").value("jupiter"))
                .andExpect(jsonPath("$.horas.length()").value(24))
                .andExpect(jsonPath("$.sol.nascer").exists())
                .andExpect(jsonPath("$.lua.fase.nome").exists())
                .andExpect(jsonPath("$.fasesDoMes.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(4)));
        mvc.perform(post("/api/v1/almanaque").header("Authorization", "Bearer " + chave).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"2026-12-03\"}"))
                .andExpect(status().isUnprocessableEntity());
    }
}
