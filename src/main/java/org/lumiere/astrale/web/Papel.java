package org.lumiere.astrale.web;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.svgsupport.BatikSVGDrawer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.lumiere.astrale.Configuracao;
import org.lumiere.astrale.mapa.Corpo;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Revolucao;
import org.lumiere.astrale.mapa.Signo;
import org.lumiere.astrale.mapa.Sinastria;
import org.lumiere.astrale.mapa.Transitos;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * O mapa em PDF, para guardar ou imprimir: a roda em vetor, as tabelas e as leituras. O mesmo para os
 * transitos, a revolucao solar e a sinastria.
 */
@Component
public class Papel {

    private static final byte[] NORMAL = ler("/pdf/DejaVuSans.ttf");
    private static final byte[] NEGRITO = ler("/pdf/DejaVuSans-Bold.ttf");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Ciclos ciclos;
    private final org.lumiere.astrale.desenho.Roda roda;
    private final Leitura leitura;
    private final LeituraDosCiclos leituraDosCiclos;
    private final String endereco;

    public Papel(Ciclos ciclos, org.lumiere.astrale.desenho.Roda roda, Leitura leitura, LeituraDosCiclos leituraDosCiclos,
                 Configuracao config) {
        this.ciclos = ciclos;
        this.roda = roda;
        this.leitura = leitura;
        this.leituraDosCiclos = leituraDosCiclos;
        this.endereco = config.endereco() == null ? "" : config.endereco().replaceFirst("^https?://", "").replaceAll("/+$", "");
    }

    public byte[] mapa(Mapa m) {
        StringBuilder s = cabecalho("Mapa astral", m.pedido().nome(), nascimento(m));
        s.append(roda(roda.svg(m, "r")));
        s.append(resumo(m));
        s.append(posicoes(m, "Posições"));
        s.append(casas(m));
        s.append(aspectos(m));
        s.append(leituras(m));
        return gerar("Mapa astral", s);
    }

    public byte[] transitos(Transitos.Resultado r) {
        ZoneId fuso = r.natal().pedido().local().fuso();
        StringBuilder s = cabecalho("Trânsitos", r.natal().pedido().nome(),
                nascimento(r.natal()) + " · céu de " + DIA_HORA.format(r.momento().atZone(fuso)));
        s.append(roda(ciclos.svg(r, "t")));
        s.append(html(leituraDosCiclos.introducao("transito.introducao")));
        StringBuilder t = new StringBuilder("<h2>O céu do momento</h2><table><tr><th>Corpo</th><th>Signo</th><th class=\"n\">Grau</th>")
                .append(r.natal().casas() != null ? "<th class=\"n\">Casa natal</th>" : "").append("</tr>");
        for (Mapa.Posicao p : r.posicoes()) {
            t.append("<tr><td>").append(esc(p.corpo().nome)).append(p.retrogrado() ? " (R)" : "").append("</td><td>")
                    .append(esc(p.signo().nome)).append("</td><td class=\"n\">").append(p.grau()).append("</td>")
                    .append(r.natal().casas() != null ? "<td class=\"n\">" + p.casa() + "</td>" : "").append("</tr>");
        }
        s.append(t.append("</table>"));
        if (!r.aspectos().isEmpty()) {
            s.append("<h2>Trânsitos em curso</h2>");
            for (Transitos.Transito x : r.aspectos()) {
                s.append(html(leituraDosCiclos.transito(x)));
            }
        }
        if (!r.periodo().isEmpty()) {
            s.append("<h2>Datas exatas, de ").append(DIA.format(r.de())).append(" a ").append(DIA.format(r.ate())).append("</h2>")
                    .append("<table><tr><th>Data</th><th>Trânsito</th></tr>");
            for (Transitos.Evento e : r.periodo()) {
                s.append("<tr><td>").append(DIA.format(e.data())).append("</td><td>").append(esc(e.transito().nome))
                        .append(e.retrogrado() ? " (R)" : "").append(' ').append(esc(e.tipo().nome.toLowerCase(Locale.ROOT)))
                        .append(' ').append(esc(e.natal().nome)).append("</td></tr>");
            }
            s.append("</table>");
        }
        return gerar("Trânsitos", s);
    }

    public byte[] revolucao(Revolucao.Resultado r) {
        Mapa m = r.mapa();
        StringBuilder s = cabecalho("Revolução solar " + r.ano(), m.pedido().nome(),
                DIA_HORA.format(m.momento().local()) + " (" + m.momento().fuso() + ") · " + m.pedido().local().nome());
        s.append(roda(ciclos.svg(r, "v")));
        s.append(html(leituraDosCiclos.introducao("revolucao.introducao")));
        s.append(resumo(m));
        s.append(posicoes(m, "Posições no ano"));
        s.append(casas(m));
        s.append(aspectos(m));
        s.append(leituras(m));
        return gerar("Revolução solar", s);
    }

    public byte[] sinastria(Sinastria.Resultado r) {
        String na = CiclosJson.nome(r.a(), "Pessoa 1"), nb = CiclosJson.nome(r.b(), "Pessoa 2");
        StringBuilder s = cabecalho("Sinastria", na + " e " + nb, na + ": " + nascimento(r.a()) + " · " + nb + ": " + nascimento(r.b()));
        s.append(roda(ciclos.svg(r, "s")));
        s.append("<p class=\"meta\">Dentro, ").append(esc(na)).append("; no anel de fora, ").append(esc(nb)).append(".</p>");
        s.append(html(leituraDosCiclos.introducao("sinastria.introducao")));
        s.append(posicoes(r.a(), "Posições de " + na));
        s.append(posicoes(r.b(), "Posições de " + nb));
        if (!r.aspectos().isEmpty()) {
            s.append("<h2>Aspectos entre os dois</h2>");
            for (Sinastria.Cruzado c : r.aspectos()) {
                s.append(html(leituraDosCiclos.sinastria(c, na, nb)));
            }
        }
        if (!r.deANasCasasDeB().isEmpty()) {
            s.append("<h2>").append(esc(na)).append(" nas casas de ").append(esc(nb)).append("</h2>");
            r.deANasCasasDeB().forEach(n -> s.append(html(leituraDosCiclos.naCasa(n, na, nb))));
        }
        if (!r.deBNasCasasDeA().isEmpty()) {
            s.append("<h2>").append(esc(nb)).append(" nas casas de ").append(esc(na)).append("</h2>");
            r.deBNasCasasDeA().forEach(n -> s.append(html(leituraDosCiclos.naCasa(n, nb, na))));
        }
        return gerar("Sinastria", s);
    }

    // Partes ------------------------------------------------------------------------------------

    private static StringBuilder cabecalho(String titulo, String nome, String linha) {
        StringBuilder s = new StringBuilder("<div class=\"topo\"><p class=\"marca\">Lumière Astrale</p><h1>")
                .append(esc(titulo)).append("</h1>");
        if (nome != null && !nome.isBlank()) {
            s.append("<p class=\"nome\">").append(esc(nome)).append("</p>");
        }
        return s.append("<p class=\"meta\">").append(esc(linha)).append("</p></div>");
    }

    private static String nascimento(Mapa m) {
        String h = m.pedido().hora() != null ? " " + m.pedido().hora().toString().substring(0, 5) : ", sem hora";
        String casas = m.casas() != null ? " · " + m.casas().sistema().nome : "";
        return DIA.format(m.pedido().data()) + h + " · " + m.pedido().local().nome() + " · " + m.pedido().zodiaco().nome + casas;
    }

    private static String roda(String svg) {
        String s = svg.replace("<svg xmlns=\"http://www.w3.org/2000/svg\"",
                        "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\"13cm\" height=\"13cm\"")
                .replace("<use href=", "<use xlink:href=");
        return "<div class=\"roda\">" + s + "</div>";
    }

    private String resumo(Mapa m) {
        StringBuilder s = new StringBuilder("<table class=\"resumo\"><tr>");
        for (Corpo c : new Corpo[] {Corpo.SOL, Corpo.LUA, Corpo.ASCENDENTE}) {
            m.posicao(c).ifPresent(p -> s.append("<td><span class=\"rot\">").append(esc(c.nome)).append("</span><br/><b>")
                    .append(esc(p.signo().nome)).append("</b> ").append(p.grau()).append("</td>"));
        }
        s.append("<td><span class=\"rot\">Fase da Lua</span><br/><b>").append(esc(m.faseDaLua().nome())).append("</b></td></tr></table>");
        Mapa.Distribuicao d = m.distribuicao();
        s.append("<p class=\"meta\">Elementos: ");
        d.elementos().forEach((k, v) -> s.append(esc(nomeDe(k))).append(' ').append(v).append(k == d.elementoDominante() ? " (dominante)" : "").append("; "));
        s.append(" Modalidades: ");
        d.modalidades().forEach((k, v) -> s.append(esc(nomeDe(k))).append(' ').append(v).append(k == d.modalidadeDominante() ? " (dominante)" : "").append("; "));
        return s.append("</p>").toString();
    }

    private static String nomeDe(Enum<?> e) {
        return switch (e.name()) {
            case "FOGO" -> "Fogo";
            case "TERRA" -> "Terra";
            case "AR" -> "Ar";
            case "AGUA" -> "Água";
            case "CARDINAL" -> "Cardinal";
            case "FIXO" -> "Fixo";
            default -> "Mutável";
        };
    }

    private static String posicoes(Mapa m, String titulo) {
        StringBuilder s = new StringBuilder("<h2>").append(esc(titulo)).append("</h2><table><tr><th>Corpo</th><th>Signo</th><th class=\"n\">Grau</th>")
                .append(m.casas() != null ? "<th class=\"n\">Casa</th>" : "").append("</tr>");
        for (Mapa.Posicao p : m.posicoes()) {
            s.append("<tr><td>").append(esc(p.corpo().nome)).append(p.retrogrado() ? " (R)" : "").append("</td><td>")
                    .append(esc(p.signo().nome)).append("</td><td class=\"n\">").append(p.grau()).append("</td>")
                    .append(m.casas() != null ? "<td class=\"n\">" + (p.casa() == null ? "" : p.casa()) + "</td>" : "").append("</tr>");
        }
        return s.append("</table>").toString();
    }

    private static String casas(Mapa m) {
        if (m.casas() == null) {
            return "";
        }
        StringBuilder s = new StringBuilder("<h2>Casas</h2><table><tr><th>Casa</th><th>Signo</th><th class=\"n\">Grau</th></tr>");
        for (int i = 1; i <= 12; i++) {
            Signo sg = m.casas().signoDaCasa(i);
            s.append("<tr><td>").append(i).append("</td><td>").append(esc(sg.nome)).append("</td><td class=\"n\">")
                    .append(m.casas().grauDaCasa(i)).append("</td></tr>");
        }
        return s.append("</table>").toString();
    }

    private static String aspectos(Mapa m) {
        if (m.aspectos().isEmpty()) {
            return "";
        }
        StringBuilder s = new StringBuilder("<h2>Aspectos</h2><table><tr><th>Aspecto</th><th class=\"n\">Orbe</th></tr>");
        for (Mapa.Aspecto a : m.aspectos()) {
            s.append("<tr><td>").append(esc(a.a().nome + " " + a.tipo().nome.toLowerCase(Locale.ROOT) + " " + a.b().nome))
                    .append("</td><td class=\"n\">").append(a.orbeTexto()).append("</td></tr>");
        }
        return s.append("</table>").toString();
    }

    private String leituras(Mapa m) {
        StringBuilder s = new StringBuilder("<h2>Leituras</h2>");
        for (Leitura.Item i : leitura.itens(m)) {
            s.append("<h3>").append(esc(i.titulo())).append("</h3>").append(html(i.html()));
        }
        return s.toString();
    }

    /** O HTML das leituras (paragrafos, negrito, italico, link) como XHTML. */
    private static String html(String h) {
        return h == null ? "" : h.replace("<br>", "<br/>");
    }

    private byte[] gerar(String titulo, StringBuilder corpo) {
        String xhtml = """
                <!DOCTYPE html>
                <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="utf-8"/><title>%s</title>
                <style>
                @page { size: A4; margin: 16mm 16mm 20mm 16mm; @bottom-center { content: "%s"; font-family: 'DejaVu Sans'; font-size: 7.5pt; color: #8f6f27; } }
                body { font-family: 'DejaVu Sans'; font-size: 9.5pt; color: #2a1f1f; line-height: 1.45; }
                .topo { border-bottom: 1pt solid #d1ae55; margin-bottom: 8pt; padding-bottom: 4pt; }
                .marca { color: #8f6f27; font-size: 8pt; letter-spacing: 1.5pt; text-transform: uppercase; margin: 0; }
                h1 { color: #770c0c; font-size: 18pt; margin: 2pt 0; }
                .nome { font-size: 12pt; font-weight: bold; margin: 0; }
                h2 { color: #770c0c; font-size: 11.5pt; margin: 14pt 0 4pt 0; border-bottom: 0.5pt solid #e8dcc4; page-break-after: avoid; }
                h3 { font-size: 10pt; margin: 8pt 0 2pt 0; page-break-after: avoid; }
                p { margin: 0 0 5pt 0; }
                .meta { color: #6b5f55; font-size: 8.5pt; }
                .roda { text-align: center; margin: 6pt 0; }
                table { width: 100%%; border-collapse: collapse; margin: 2pt 0 6pt 0; }
                th { text-align: left; border-bottom: 0.8pt solid #2a1f1f; padding: 2pt 4pt 2pt 0; font-size: 8.5pt; }
                td { border-bottom: 0.4pt solid #e8dcc4; padding: 2pt 4pt 2pt 0; font-size: 8.5pt; }
                tr { page-break-inside: avoid; }
                .n { text-align: right; }
                table.resumo td { border: 0.5pt solid #e8dcc4; text-align: center; padding: 4pt; width: 25%%; }
                .rot { color: #8f6f27; font-size: 7.5pt; }
                a { color: #770c0c; }
                </style></head><body>%s</body></html>
                """.formatted(esc(titulo), rodape(), corpo);
        try (ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            PdfRendererBuilder b = new PdfRendererBuilder();
            b.useFastMode();
            b.useFont(() -> new ByteArrayInputStream(NORMAL), "DejaVu Sans", 400, FontStyle.NORMAL, true);
            b.useFont(() -> new ByteArrayInputStream(NEGRITO), "DejaVu Sans", 700, FontStyle.NORMAL, true);
            b.useSVGDrawer(new BatikSVGDrawer());
            b.withHtmlContent(xhtml, null);
            b.toStream(saida);
            b.run();
            return saida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String rodape() {
        return "Lumière Astrale" + (endereco.isBlank() ? "" : " · " + endereco) + " · Cálculos: Swiss Ephemeris";
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8");
    }

    private static byte[] ler(String recurso) {
        try (InputStream in = Papel.class.getResourceAsStream(recurso)) {
            if (in == null) {
                throw new IllegalStateException("Fonte ausente: " + recurso);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
