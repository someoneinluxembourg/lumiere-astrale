package org.lumiere.astrale.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lumiere.astrale.cidades.Cidades;
import org.lumiere.astrale.desenho.Roda;
import org.lumiere.astrale.efemerides.SwissEphemeris;
import org.lumiere.astrale.mapa.Calculador;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.textos.Textos;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A API, so' com chave. Os mesmos calculos do site: o mapa em JSON e a roda em SVG.
 *
 * <pre>
 * POST /api/v1/mapa      {"data":"1987-03-14","hora":"14:30","cidadeId":3390760,"casas":"P","textos":true}
 * POST /api/v1/mapa.svg  (o mesmo corpo)
 * POST /api/v1/mapa.pdf  (o mesmo corpo)
 * POST /api/v1/transitos      o nascimento + "momento" (padrao agora), "de" e "ate" (padrao 12 meses)
 * POST /api/v1/revolucao      o nascimento + "ano" (padrao o em vigor) e "onde" {"cidadeId":...}
 * POST /api/v1/sinastria      {"a": {nascimento}, "b": {nascimento}, "textos": true}
 * POST /api/v1/almanaque      {"data":"2026-12-03","cidadeId":2960316} (ou latitude, longitude e fuso): o Sol, as horas
 *                             planetarias, a Lua (fase, signo, mudancas, fora de curso), as fases do mes e os planetas
 *      (cada um tambem em .svg e .pdf)
 * GET  /api/v1/cidades?q=recife
 * </pre>
 */
@RestController
@RequestMapping("/api/v1")
public class ApiController {

    private final Calculador calculador;
    private final Cidades cidades;
    private final Roda roda;
    private final Leitura leitura;
    private final Textos textos;
    private final Ciclos ciclos;
    private final LeituraDosCiclos leituraDosCiclos;
    private final Papel papel;
    private final org.lumiere.astrale.mapa.Almanaque almanaque;

    public ApiController(Calculador calculador, Cidades cidades, Roda roda, Leitura leitura, Textos textos, Ciclos ciclos,
                         LeituraDosCiclos leituraDosCiclos, Papel papel, org.lumiere.astrale.mapa.Almanaque almanaque) {
        this.almanaque = almanaque;
        this.ciclos = ciclos;
        this.leituraDosCiclos = leituraDosCiclos;
        this.papel = papel;
        this.calculador = calculador;
        this.cidades = cidades;
        this.roda = roda;
        this.leitura = leitura;
        this.textos = textos;
    }

    @PostMapping(value = "/mapa", produces = "application/json")
    Map<String, Object> mapa(@RequestBody PedidoForm form) {
        Mapa m = calculador.calcular(form.paraPedido(cidades));
        Map<String, Object> r = MapaJson.de(m, leitura, textos, form.isTextos());
        return r;
    }

    @PostMapping(value = "/mapa.svg", produces = "image/svg+xml")
    String svg(@RequestBody PedidoForm form) {
        return roda.svg(calculador.calcular(form.paraPedido(cidades)), "r");
    }

    @PostMapping(value = "/mapa.pdf", produces = "application/pdf")
    byte[] pdf(@RequestBody PedidoForm form) {
        return papel.mapa(calculador.calcular(form.paraPedido(cidades)));
    }

    @PostMapping(value = "/transitos", produces = "application/json")
    Map<String, Object> transitos(@RequestBody CiclosForms.TransitosForm f) {
        return CiclosJson.transitos(ciclos.transitos(f), leitura, leituraDosCiclos, textos, f.isTextos());
    }

    @PostMapping(value = "/transitos.svg", produces = "image/svg+xml")
    String transitosSvg(@RequestBody CiclosForms.TransitosForm f) {
        return ciclos.svg(ciclos.transitos(f), "t");
    }

    @PostMapping(value = "/transitos.pdf", produces = "application/pdf")
    byte[] transitosPdf(@RequestBody CiclosForms.TransitosForm f) {
        return papel.transitos(ciclos.transitos(f));
    }

    @PostMapping(value = "/revolucao", produces = "application/json")
    Map<String, Object> revolucao(@RequestBody CiclosForms.RevolucaoForm f) {
        return CiclosJson.revolucao(ciclos.revolucao(f), leitura, leituraDosCiclos, textos, f.isTextos());
    }

    @PostMapping(value = "/revolucao.svg", produces = "image/svg+xml")
    String revolucaoSvg(@RequestBody CiclosForms.RevolucaoForm f) {
        return ciclos.svg(ciclos.revolucao(f), "v");
    }

    @PostMapping(value = "/revolucao.pdf", produces = "application/pdf")
    byte[] revolucaoPdf(@RequestBody CiclosForms.RevolucaoForm f) {
        return papel.revolucao(ciclos.revolucao(f));
    }

    @PostMapping(value = "/sinastria", produces = "application/json")
    Map<String, Object> sinastria(@RequestBody CiclosForms.SinastriaForm f) {
        return CiclosJson.sinastria(ciclos.sinastria(f), leitura, leituraDosCiclos, textos, f.isTextos());
    }

    @PostMapping(value = "/sinastria.svg", produces = "image/svg+xml")
    String sinastriaSvg(@RequestBody CiclosForms.SinastriaForm f) {
        return ciclos.svg(ciclos.sinastria(f), "s");
    }

    @PostMapping(value = "/sinastria.pdf", produces = "application/pdf")
    byte[] sinastriaPdf(@RequestBody CiclosForms.SinastriaForm f) {
        return papel.sinastria(ciclos.sinastria(f));
    }

    @PostMapping(value = "/almanaque", produces = "application/json")
    Map<String, Object> almanaque(@RequestBody AlmanaqueForm f) {
        return AlmanaqueJson.de(almanaque.calcular(f.dia(), f.local(cidades), "sideral".equalsIgnoreCase(f.getZodiaco())));
    }

    @GetMapping(value = "/cidades", produces = "application/json")
    List<Map<String, Object>> cidades(@RequestParam("q") String q) {
        return cidades.buscar(q, 10).stream().map(a -> {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("id", a.cidade().id());
            c.put("rotulo", a.rotulo());
            c.put("nome", a.cidade().nome());
            c.put("regiao", a.cidade().regiao());
            c.put("pais", a.cidade().pais());
            c.put("latitude", a.cidade().latitude());
            c.put("longitude", a.cidade().longitude());
            c.put("fuso", a.cidade().fuso());
            return c;
        }).toList();
    }

    @ExceptionHandler(Calculador.PedidoInvalido.class)
    ResponseEntity<Map<String, String>> invalido(Calculador.PedidoInvalido e) {
        return ResponseEntity.unprocessableEntity().body(Map.of("erro", e.getMessage(), "campo", e.campo));
    }

    @ExceptionHandler(SwissEphemeris.ErroDeCalculo.class)
    ResponseEntity<Map<String, String>> calculo(SwissEphemeris.ErroDeCalculo e) {
        return ResponseEntity.unprocessableEntity().body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> ilegivel(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(Map.of("erro", "JSON inválido."));
    }
}
