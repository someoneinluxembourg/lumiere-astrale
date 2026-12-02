package org.lumiere.astrale.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.lumiere.astrale.Configuracao;
import org.lumiere.astrale.cidades.Cidades;
import org.lumiere.astrale.desenho.Roda;
import org.lumiere.astrale.efemerides.SwissEphemeris;
import org.lumiere.astrale.mapa.Calculador;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Pedido;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * O site. O mapa vem por POST, e nao por endereco com a data na linha: assim a data, a hora e o
 * lugar de ninguem ficam no historico do navegador nem nos registros do servidor.
 */
@Controller
public class SiteController {

    private final Calculador calculador;
    private final Cidades cidades;
    private final Roda roda;
    private final Leitura leitura;
    private final LimiteDePedidos limite;
    private final Configuracao config;
    private final Ciclos ciclos;
    private final LeituraDosCiclos leituraDosCiclos;
    private final Papel papel;

    public SiteController(Calculador calculador, Cidades cidades, Roda roda, Leitura leitura, LimiteDePedidos limite,
                          Configuracao config, Ciclos ciclos, LeituraDosCiclos leituraDosCiclos, Papel papel) {
        this.ciclos = ciclos;
        this.leituraDosCiclos = leituraDosCiclos;
        this.papel = papel;
        this.calculador = calculador;
        this.cidades = cidades;
        this.roda = roda;
        this.leitura = leitura;
        this.limite = limite;
        this.config = config;
    }

    @ModelAttribute("sistemas")
    Pedido.SistemaDeCasas[] sistemas() {
        return Pedido.SistemaDeCasas.values();
    }

    @ModelAttribute("tiposDeAspecto")
    org.lumiere.astrale.mapa.TipoDeAspecto[] tiposDeAspecto() {
        return org.lumiere.astrale.mapa.TipoDeAspecto.values();
    }

    @ModelAttribute("endereco")
    String endereco() {
        return config.endereco() == null ? "" : config.endereco();
    }

    @GetMapping("/")
    String inicio(Model model) {
        model.addAttribute("form", new PedidoForm());
        return "inicio";
    }

    @GetMapping("/mapa")
    String mapaSemPedido() {
        return "redirect:/";
    }

    @PostMapping("/mapa")
    String mapa(@ModelAttribute("form") PedidoForm form, Model model, HttpServletRequest req, HttpServletResponse res) {
        if (!limite.permite("mapa", req.getRemoteAddr(), 30, Duration.ofMinutes(10))) {
            res.setStatus(429);
            model.addAttribute("erro", "Muitos mapas em pouco tempo. Espere alguns minutos e tente de novo.");
            return "inicio";
        }
        try {
            Mapa m = calculador.calcular(form.paraPedido(cidades));
            model.addAttribute("mapa", m);
            model.addAttribute("ap", Apresentacao.de(m));
            model.addAttribute("roda", roda.svg(m, "r"));
            model.addAttribute("simbolos", roda.simbolos());
            model.addAttribute("lua", Roda.lua(m.faseDaLua().angulo()));
            model.addAttribute("pilares", leitura.pilares(m));
            model.addAttribute("itens", leitura.itens(m));
            return "mapa";
        } catch (Calculador.PedidoInvalido e) {
            res.setStatus(422);
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("campo", e.campo);
            return "inicio";
        } catch (SwissEphemeris.ErroDeCalculo e) {
            res.setStatus(422);
            model.addAttribute("erro", "Não deu para calcular este mapa: " + e.getMessage());
            return "inicio";
        }
    }

    // Os outros mapas do mesmo nascimento -----------------------------------------------------

    private static final java.time.format.DateTimeFormatter DIA_HORA = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @PostMapping("/transitos")
    String transitos(@ModelAttribute("form") CiclosForms.TransitosForm form, Model model, HttpServletRequest req,
                     HttpServletResponse res) {
        return calcular(model, req, res, () -> {
            org.lumiere.astrale.mapa.Transitos.Resultado r = ciclos.transitos(form);
            java.time.ZoneId fuso = r.natal().pedido().local().fuso();
            model.addAttribute("r", r);
            model.addAttribute("ap", Apresentacao.de(r.natal()));
            model.addAttribute("momento", DIA_HORA.format(r.momento().atZone(fuso)));
            model.addAttribute("momentoCampo", java.time.LocalDateTime.ofInstant(r.momento(), fuso)
                    .truncatedTo(java.time.temporal.ChronoUnit.MINUTES).toString());
            model.addAttribute("roda", ciclos.svg(r, "t"));
            model.addAttribute("simbolos", roda.simbolos());
            model.addAttribute("introducao", leituraDosCiclos.introducao("transito.introducao"));
            model.addAttribute("leituras", r.aspectos().stream().map(leituraDosCiclos::transito).toList());
            return "transitos";
        });
    }

    @PostMapping("/revolucao")
    String revolucao(@ModelAttribute("form") CiclosForms.RevolucaoForm form, Model model, HttpServletRequest req,
                     HttpServletResponse res) {
        return calcular(model, req, res, () -> {
            org.lumiere.astrale.mapa.Revolucao.Resultado r = ciclos.revolucao(form);
            Mapa m = r.mapa();
            model.addAttribute("revolucao", r);
            model.addAttribute("sobrelinha", "Revolução solar " + r.ano());
            model.addAttribute("introducao", leituraDosCiclos.introducao("revolucao.introducao"));
            model.addAttribute("mapa", m);
            model.addAttribute("ap", Apresentacao.de(m));
            model.addAttribute("roda", ciclos.svg(r, "r"));
            model.addAttribute("simbolos", roda.simbolos());
            model.addAttribute("lua", Roda.lua(m.faseDaLua().angulo()));
            model.addAttribute("pilares", leitura.pilares(m));
            model.addAttribute("itens", leitura.itens(m));
            return "mapa";
        });
    }

    @PostMapping("/sinastria")
    String sinastria(@ModelAttribute("form") CiclosForms.SinastriaForm form, Model model, HttpServletRequest req,
                     HttpServletResponse res) {
        model.addAttribute("introducao", leituraDosCiclos.introducao("sinastria.introducao"));
        model.addAttribute("r", null);
        if (form.getB().getData() == null || form.getB().getData().isBlank()) {
            return "sinastria";
        }
        if (!limite.permite("mapa", req.getRemoteAddr(), 30, Duration.ofMinutes(10))) {
            res.setStatus(429);
            model.addAttribute("erro", "Muitos mapas em pouco tempo. Espere alguns minutos e tente de novo.");
            return "sinastria";
        }
        try {
            org.lumiere.astrale.mapa.Sinastria.Resultado r = ciclos.sinastria(form);
            String na = CiclosJson.nome(r.a(), "Pessoa 1"), nb = CiclosJson.nome(r.b(), "Pessoa 2");
            model.addAttribute("r", r);
            model.addAttribute("nomeA", na);
            model.addAttribute("nomeB", nb);
            model.addAttribute("roda", ciclos.svg(r, "s"));
            model.addAttribute("simbolos", roda.simbolos());
            model.addAttribute("leituras", r.aspectos().stream().map(c -> leituraDosCiclos.sinastria(c, na, nb)).toList());
            model.addAttribute("casasAB", r.deANasCasasDeB().stream().map(n -> leituraDosCiclos.naCasa(n, na, nb)).toList());
            model.addAttribute("casasBA", r.deBNasCasasDeA().stream().map(n -> leituraDosCiclos.naCasa(n, nb, na)).toList());
            return "sinastria";
        } catch (Calculador.PedidoInvalido | SwissEphemeris.ErroDeCalculo e) {
            res.setStatus(422);
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("r", null);
            return "sinastria";
        }
    }

    @PostMapping("/mapa.pdf")
    ResponseEntity<byte[]> mapaPdf(@ModelAttribute PedidoForm form, HttpServletRequest req) {
        return pdf(req, "mapa-astral.pdf", () -> papel.mapa(calculador.calcular(form.paraPedido(cidades))));
    }

    @PostMapping("/transitos.pdf")
    ResponseEntity<byte[]> transitosPdf(@ModelAttribute CiclosForms.TransitosForm form, HttpServletRequest req) {
        return pdf(req, "transitos.pdf", () -> papel.transitos(ciclos.transitos(form)));
    }

    @PostMapping("/revolucao.pdf")
    ResponseEntity<byte[]> revolucaoPdf(@ModelAttribute CiclosForms.RevolucaoForm form, HttpServletRequest req) {
        return pdf(req, "revolucao-solar.pdf", () -> papel.revolucao(ciclos.revolucao(form)));
    }

    @PostMapping("/sinastria.pdf")
    ResponseEntity<byte[]> sinastriaPdf(@ModelAttribute CiclosForms.SinastriaForm form, HttpServletRequest req) {
        return pdf(req, "sinastria.pdf", () -> papel.sinastria(ciclos.sinastria(form)));
    }

    private String calcular(Model model, HttpServletRequest req, HttpServletResponse res, java.util.function.Supplier<String> fazer) {
        if (!limite.permite("mapa", req.getRemoteAddr(), 30, Duration.ofMinutes(10))) {
            res.setStatus(429);
            model.addAttribute("erro", "Muitos mapas em pouco tempo. Espere alguns minutos e tente de novo.");
            return "inicio";
        }
        try {
            return fazer.get();
        } catch (Calculador.PedidoInvalido e) {
            res.setStatus(422);
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("campo", e.campo);
            return "inicio";
        } catch (SwissEphemeris.ErroDeCalculo e) {
            res.setStatus(422);
            model.addAttribute("erro", "Não deu para calcular: " + e.getMessage());
            return "inicio";
        }
    }

    private ResponseEntity<byte[]> pdf(HttpServletRequest req, String nome, java.util.function.Supplier<byte[]> fazer) {
        if (!limite.permite("pdf", req.getRemoteAddr(), 20, Duration.ofMinutes(10))) {
            return ResponseEntity.status(429).build();
        }
        try {
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"")
                    .header(HttpHeaders.CACHE_CONTROL, "no-store").body(fazer.get());
        } catch (Calculador.PedidoInvalido | SwissEphemeris.ErroDeCalculo e) {
            return ResponseEntity.unprocessableEntity().contentType(MediaType.TEXT_PLAIN)
                    .body(e.getMessage().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** A busca de cidades do formulario. */
    @GetMapping(value = "/cidades", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    ResponseEntity<List<Map<String, Object>>> buscarCidades(@RequestParam("q") String q, HttpServletRequest req) {
        if (!limite.permite("cidades", req.getRemoteAddr(), 120, Duration.ofMinutes(1))) {
            return ResponseEntity.status(429).build();
        }
        List<Map<String, Object>> r = cidades.buscar(q, 8).stream()
                .map(a -> Map.<String, Object>of("id", a.cidade().id(), "rotulo", a.rotulo()))
                .toList();
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600").body(r);
    }

    @GetMapping("/sobre")
    String sobre() {
        return "sobre";
    }

    @GetMapping("/api")
    String api() {
        return "api";
    }

    /** O codigo-fonte deste servico, como a AGPL pede a quem o usa pela rede. */
    @GetMapping("/codigo-fonte")
    ResponseEntity<Resource> codigoFonte() {
        Path p = config.codigoFonte() == null ? null : Path.of(config.codigoFonte());
        if (p == null || !Files.isReadable(p)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"lumiere-astrale-fonte.tar.gz\"")
                .contentType(MediaType.parseMediaType("application/gzip"))
                .body(new FileSystemResource(p));
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    @ResponseBody
    String robots() {
        String s = "User-agent: *\nDisallow: /admin\nDisallow: /mapa\nDisallow: /cidades\nDisallow: /api/v1\n"
                + "Disallow: /transitos\nDisallow: /revolucao\nDisallow: /sinastria\n";
        if (config.endereco() != null && !config.endereco().isBlank()) {
            s += "Sitemap: " + config.endereco() + "/sitemap.xml\n";
        }
        return s;
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    @ResponseBody
    String sitemap() {
        String base = config.endereco() == null ? "" : config.endereco();
        StringBuilder s = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (String c : List.of("/", "/sobre")) {
            s.append("  <url><loc>").append(base).append(c).append("</loc></url>\n");
        }
        return s.append("</urlset>\n").toString();
    }
}
