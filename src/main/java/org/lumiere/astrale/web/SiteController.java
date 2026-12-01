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

    public SiteController(Calculador calculador, Cidades cidades, Roda roda, Leitura leitura, LimiteDePedidos limite,
                          Configuracao config) {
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
        String s = "User-agent: *\nDisallow: /admin\nDisallow: /mapa\nDisallow: /cidades\nDisallow: /api/v1\n";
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
        for (String c : List.of("/", "/sobre", "/api")) {
            s.append("  <url><loc>").append(base).append(c).append("</loc></url>\n");
        }
        return s.append("</urlset>\n").toString();
    }
}
