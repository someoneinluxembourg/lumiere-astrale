package org.lumiere.astrale.desenho;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.lumiere.astrale.mapa.Angulos;
import org.lumiere.astrale.mapa.Corpo;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Signo;
import org.lumiere.astrale.mapa.TipoDeAspecto;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * A roda do mapa em SVG, nas cores da casa: a faixa do zodiaco no veludo vinho com os signos em
 * ouro, as casas em traco fino, os planetas em tinta e, no centro, os aspectos.
 *
 * O Ascendente fica a' esquerda, como se le' um mapa: as casas 1 a 6 abaixo do horizonte, o Meio
 * do Ceu no alto. Sem a hora, 0 de Aries fica a' esquerda e nao ha' casas.
 */
@Component
public class Roda {

    private static final double C = 500;
    private static final double R_FORA = 492, R_ZOD = 412, R_PLANETA = 364, R_GRAU = 314, R_CASA_NUM = 272,
            R_ASPECTOS = 252;
    private static final double SEPARACAO = 8.2;

    private static final String VINHO = "#770c0c", VELUDO = "#3b0606", VELUDO_CLARO = "#5a0b0b", OURO = "#d1ae55",
            OURO_ESCURO = "#8f6f27", OURO_MEDIO = "#b8923a", TINTA = "#2a1f1f", PAPEL = "#fffdf8", LINHA = "#d9ccb4";
    private static final String LETRA = "'Source Sans 3 Variable','Source Sans 3',system-ui,-apple-system,'Segoe UI',sans-serif";

    private final Glifos glifos;

    public Roda(Glifos glifos) {
        this.glifos = glifos;
    }

    /** Uma linha de aspecto no centro da roda: de uma longitude a outra. */
    public record LinhaDeAspecto(double de, double ate, TipoDeAspecto tipo, double orbe, String dica) {
    }

    /** {@code id} prefixa os identificadores internos, para duas rodas na mesma pagina. */
    public String svg(Mapa m, String id) {
        List<LinhaDeAspecto> linhas = new ArrayList<>();
        for (Mapa.Aspecto a : m.aspectos()) {
            Mapa.Posicao pa = m.posicao(a.a()).orElseThrow(), pb = m.posicao(a.b()).orElseThrow();
            linhas.add(new LinhaDeAspecto(pa.longitude(), pb.longitude(), a.tipo(), a.orbe(),
                    a.a().nome + " " + a.tipo().nome.toLowerCase(Locale.ROOT) + " " + a.b().nome + " (orbe " + a.orbeTexto() + ")"));
        }
        return desenhar(m, null, linhas, id, "Mapa astral");
    }

    /**
     * A roda dupla: o mapa de dentro (o natal) e, num anel por fora, os corpos de outro momento (transitos)
     * ou de outra pessoa (sinastria). As linhas do centro sao os aspectos entre os dois.
     */
    public String svgDuplo(Mapa interno, List<Mapa.Posicao> externos, List<LinhaDeAspecto> linhas, String id, String titulo) {
        return desenhar(interno, externos, linhas, id, titulo);
    }

    private static final double R_SEPARA = 348, R_EXTERNO = 388, R_EXTERNO_GRAU = 361;

    private String desenhar(Mapa m, List<Mapa.Posicao> externos, List<LinhaDeAspecto> linhas, String id, String titulo) {
        boolean duplo = externos != null;
        final double R_PLANETA = duplo ? 306 : Roda.R_PLANETA, R_GRAU = duplo ? 262 : Roda.R_GRAU,
                R_CASA_NUM = duplo ? 226 : Roda.R_CASA_NUM, R_ASPECTOS = duplo ? 208 : Roda.R_ASPECTOS;
        final double R_DENTRO = duplo ? R_SEPARA : R_ZOD, TAM = duplo ? 34 : 40;
        double asc = m.casas() != null ? m.casas().ascendente() : 0;
        StringBuilder s = new StringBuilder(24_000);
        Set<Integer> usados = new LinkedHashSet<>();

        s.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 1000 1000\" role=\"img\" class=\"roda\"");
        s.append(" aria-labelledby=\"").append(id).append("-t\">");
        s.append("<title id=\"").append(id).append("-t\">").append(esc(titulo)).append("</title>");

        // a faixa do zodiaco
        s.append("<defs><radialGradient id=\"").append(id).append("-v\" cx=\"50%\" cy=\"50%\" r=\"50%\">")
                .append("<stop offset=\"82%\" stop-color=\"").append(VELUDO_CLARO).append("\"/>")
                .append("<stop offset=\"100%\" stop-color=\"").append(VELUDO).append("\"/></radialGradient></defs>");
        s.append(circulo(R_FORA, "url(#" + id + "-v)", OURO, 1.5));
        s.append(circulo(R_ZOD, PAPEL, OURO, 1.2));
        s.append(circulo(R_FORA - 6, "none", OURO, 0.5, 0.45));

        // os graus, por dentro da faixa
        s.append("<g stroke=\"").append(OURO).append("\" stroke-linecap=\"round\">");
        for (int g = 0; g < 360; g++) {
            double comp = g % 10 == 0 ? 13 : g % 5 == 0 ? 8.5 : 4.5;
            double op = g % 10 == 0 ? 0.9 : g % 5 == 0 ? 0.7 : 0.45;
            s.append(linha(ang(g, asc), R_ZOD, R_ZOD + comp, null, g % 5 == 0 ? 1 : 0.6, op));
        }
        s.append("</g>");

        // os signos
        for (Signo sg : Signo.values()) {
            double inicio = sg.ordinal() * 30.0;
            s.append(linha(ang(inicio, asc), R_ZOD + 14, R_FORA - 6, OURO, 0.9, 0.55));
            usados.add(sg.glifo);
            double a = ang(inicio + 15, asc);
            s.append(simbolo(id, sg.glifo, x(a, (R_FORA + R_ZOD) / 2 + 5), y(a, (R_FORA + R_ZOD) / 2 + 5), 36, OURO,
                    sg.nome));
        }

        // as casas
        if (m.casas() != null) {
            double[] cs = m.casas().cuspides();
            for (int i = 0; i < 12; i++) {
                boolean eixo = i == 0 || i == 3 || i == 6 || i == 9;
                if (!eixo) {
                    s.append(linha(ang(cs[i], asc), R_ASPECTOS, R_ZOD, LINHA, 1, 1));
                }
                double meio = cs[i] + Angulos.arco(cs[i], cs[(i + 1) % 12]) / 2;
                double a = ang(meio, asc);
                s.append(texto(x(a, R_CASA_NUM), y(a, R_CASA_NUM), String.valueOf(i + 1), 19, OURO_ESCURO, 600));
            }
            String[] siglas = {"ASC", "FC", "DSC", "MC"};
            for (int k = 0; k < 4; k++) {
                double a = ang(cs[k * 3], asc);
                s.append(linha(a, R_ASPECTOS, R_ZOD, VINHO, 2.4, 1));
                double ar = a + Math.toRadians(k == 0 || k == 3 ? -4.6 : 4.6);
                s.append(texto(x(ar, R_DENTRO - 18), y(ar, R_DENTRO - 18), siglas[k], duplo ? 15 : 17, VINHO, 700));
            }
        } else {
            for (int i = 0; i < 12; i++) {
                s.append(linha(ang(i * 30.0, asc), R_ASPECTOS, R_ZOD, LINHA, 1, 0.7));
            }
        }

        // o circulo dos aspectos
        s.append(circulo(R_ASPECTOS, "#fbf6ec", LINHA, 1.2));
        s.append(estrela(18, OURO, 0.55));
        List<Mapa.Posicao> corpos = m.posicoes().stream().filter(p -> p.corpo().tipo != Corpo.Tipo.ANGULO).toList();
        for (LinhaDeAspecto a : linhas) {
            if (a.tipo() == TipoDeAspecto.CONJUNCAO) {
                continue;
            }
            String cor = switch (a.tipo().natureza) {
                case HARMONICO -> OURO_MEDIO;
                case TENSO -> VINHO;
                default -> "#8a7f73";
            };
            double largura = Math.max(0.8, 2.6 - a.orbe() * 0.28);
            double aa = ang(a.de(), asc), ab = ang(a.ate(), asc);
            s.append("<line x1=\"").append(n(x(aa, R_ASPECTOS))).append("\" y1=\"").append(n(y(aa, R_ASPECTOS)))
                    .append("\" x2=\"").append(n(x(ab, R_ASPECTOS))).append("\" y2=\"").append(n(y(ab, R_ASPECTOS)))
                    .append("\" stroke=\"").append(cor).append("\" stroke-width=\"").append(n(largura))
                    .append("\" stroke-opacity=\"0.85\"")
                    .append(a.tipo().natureza == TipoDeAspecto.Natureza.AJUSTE ? " stroke-dasharray=\"6 5\"" : "")
                    .append("><title>").append(esc(a.dica())).append("</title></line>");
        }

        // o anel de fora: os corpos do outro momento ou da outra pessoa
        if (duplo) {
            s.append(circulo(R_SEPARA, "none", OURO_ESCURO, 1, 0.6));
            List<Mapa.Posicao> fora = externos.stream().filter(p -> p.corpo().tipo != Corpo.Tipo.ANGULO).toList();
            double[] ex = espalhar(fora);
            for (int i = 0; i < fora.size(); i++) {
                Mapa.Posicao p = fora.get(i);
                double real = ang(p.longitude(), asc), mostra = ang(ex[i], asc);
                s.append("<g class=\"externo\"><title>").append(esc(p.corpo().nome + " " + p.grau() + " " + p.signo().nome
                        + (p.retrogrado() ? ", retrógrado" : ""))).append("</title>");
                s.append(linha(real, R_ZOD - 7, R_ZOD, OURO_ESCURO, 2, 1));
                usados.add(p.corpo().glifo);
                s.append(simbolo(id, p.corpo().glifo, x(mostra, R_EXTERNO), y(mostra, R_EXTERNO), 28, VINHO, null));
                s.append(texto(x(mostra, R_EXTERNO_GRAU), y(mostra, R_EXTERNO_GRAU),
                        (int) Math.floor(p.grauNoSigno()) + "°" + (p.retrogrado() ? "℞" : ""), 13, OURO_ESCURO, 600));
                s.append("</g>");
            }
        }

        // os planetas, afastados quando se amontoam
        double[] exib = espalhar(corpos);
        for (int i = 0; i < corpos.size(); i++) {
            Mapa.Posicao p = corpos.get(i);
            double real = ang(p.longitude(), asc), mostra = ang(exib[i], asc);
            String dica = p.corpo().nome + " " + p.grau() + " " + p.signo().nome
                    + (p.casa() != null ? ", casa " + p.casa() : "") + (p.retrogrado() ? ", retrógrado" : "");
            s.append("<g class=\"corpo\"><title>").append(esc(dica)).append("</title>");
            s.append(linha(real, R_DENTRO - 9, R_DENTRO, VINHO, 2, 1));
            s.append(circuloEm(x(real, R_ASPECTOS), y(real, R_ASPECTOS), 3.2, VINHO));
            s.append(linha2(x(real, R_DENTRO - 9), y(real, R_DENTRO - 9), x(mostra, R_PLANETA + TAM * 0.65),
                    y(mostra, R_PLANETA + TAM * 0.65), LINHA));
            usados.add(p.corpo().glifo);
            s.append(simbolo(id, p.corpo().glifo, x(mostra, R_PLANETA), y(mostra, R_PLANETA), TAM, TINTA, null));
            // o grau em cima e os minutos embaixo, sempre na vertical: lado a lado, os de um corpo
            // encostavam nos do vizinho
            double gx = x(mostra, R_GRAU), gy = y(mostra, R_GRAU);
            s.append(texto(gx, gy - 9, (int) Math.floor(p.grauNoSigno()) + "°", duplo ? 16 : 19, TINTA, 600));
            String min = String.format("%02d'", (int) Math.floor((p.grauNoSigno() % 1) * 60 + 1e-9));
            s.append(texto(gx, gy + 9, min + (p.retrogrado() ? " ℞" : ""), duplo ? 12 : 14, OURO_ESCURO, 600));
            s.append("</g>");
        }

        // os simbolos usados, uma vez so'
        StringBuilder defs = new StringBuilder("<defs>");
        for (int cod : usados) {
            Glifos.Glifo g = glifos.glifo(cod);
            defs.append("<symbol id=\"").append(id).append('-').append(g.id())
                    .append("\" viewBox=\"-50 -50 100 100\" overflow=\"visible\"><path d=\"").append(g.caminho())
                    .append("\"/></symbol>");
        }
        defs.append("</defs>");
        int fimDoTitulo = s.indexOf("</title>") + "</title>".length();
        s.insert(fimDoTitulo, defs);
        return s.append("</svg>").toString();
    }

    private volatile String simbolos;

    /**
     * Todos os simbolos (signos, corpos e aspectos) num SVG escondido, com os ids "s-g2609"...,
     * para a pagina usar com {@code <use href="#s-g2609">}.
     */
    public String simbolos() {
        String s = simbolos;
        if (s == null) {
            Set<Integer> cods = new LinkedHashSet<>();
            for (Signo x : Signo.values()) {
                cods.add(x.glifo);
            }
            for (Corpo x : Corpo.values()) {
                if (x.glifo != 0) {
                    cods.add(x.glifo);
                }
            }
            for (TipoDeAspecto x : TipoDeAspecto.values()) {
                cods.add(x.glifo);
            }
            StringBuilder b = new StringBuilder("<svg width=\"0\" height=\"0\" style=\"position:absolute\" aria-hidden=\"true\">");
            for (int cod : cods) {
                Glifos.Glifo g = glifos.glifo(cod);
                b.append("<symbol id=\"s-").append(g.id()).append("\" viewBox=\"-50 -50 100 100\"><path d=\"")
                        .append(g.caminho()).append("\"/></symbol>");
            }
            simbolos = s = b.append("</svg>").toString();
        }
        return s;
    }

    /** A Lua na fase do nascimento: {@code angulo} e' a distancia Sol-Lua (0 nova, 180 cheia). */
    public static String lua(double angulo) {
        double a = Angulos.normal(angulo);
        double rx = 45 * Math.abs(Math.cos(Math.toRadians(a)));
        String d;
        if (a < 180) {
            d = "M50 5A45 45 0 0 1 50 95A" + n(rx) + " 45 0 0 " + (a < 90 ? 0 : 1) + " 50 5Z";
        } else {
            d = "M50 5A45 45 0 0 0 50 95A" + n(rx) + " 45 0 0 " + (a < 270 ? 0 : 1) + " 50 5Z";
        }
        return "<svg class=\"lua\" viewBox=\"0 0 100 100\" aria-hidden=\"true\"><circle cx=\"50\" cy=\"50\" r=\"45\" fill=\""
               + VELUDO + "\" stroke=\"" + OURO + "\" stroke-width=\"1.5\"/><path d=\"" + d + "\" fill=\"" + OURO
               + "\"/></svg>";
    }

    /** Os angulos de exibicao: os corpos a menos de {@link #SEPARACAO} graus se afastam. */
    static double[] espalhar(List<Mapa.Posicao> corpos) {
        int n = corpos.size();
        Integer[] ordem = new Integer[n];
        for (int i = 0; i < n; i++) {
            ordem[i] = i;
        }
        java.util.Arrays.sort(ordem, Comparator.comparingDouble(i -> corpos.get(i).longitude()));
        double[] d = new double[n];
        for (int k = 0; k < n; k++) {
            d[k] = corpos.get(ordem[k]).longitude();
        }
        for (int volta = 0; volta < 300 && n > 1; volta++) {
            boolean mexeu = false;
            for (int k = 0; k < n; k++) {
                int j = (k + 1) % n;
                double gap = Angulos.arco(d[k], d[j]);
                if (n == 2 && k == 1) {
                    break;
                }
                if (gap < SEPARACAO) {
                    double empurra = (SEPARACAO - gap) / 2 + 0.01;
                    d[k] -= empurra;
                    d[j] += empurra;
                    mexeu = true;
                }
            }
            if (!mexeu) {
                break;
            }
        }
        double[] r = new double[n];
        for (int k = 0; k < n; k++) {
            r[ordem[k]] = d[k];
        }
        return r;
    }

    /** O angulo na tela (radianos) de uma longitude: o Ascendente a' esquerda, o zodiaco anti-horario. */
    static double ang(double longitude, double asc) {
        return Math.PI + Math.toRadians(longitude - asc);
    }

    static double x(double a, double r) {
        return C + r * Math.cos(a);
    }

    static double y(double a, double r) {
        return C - r * Math.sin(a);
    }

    private String simbolo(String id, int glifo, double cx, double cy, double tam, String cor, String dica) {
        StringBuilder b = new StringBuilder("<use href=\"#").append(id).append('-').append(glifos.glifo(glifo).id())
                .append("\" x=\"").append(n(cx - tam / 2)).append("\" y=\"").append(n(cy - tam / 2))
                .append("\" width=\"").append(n(tam)).append("\" height=\"").append(n(tam)).append("\" fill=\"")
                .append(cor).append("\"");
        if (dica != null) {
            return b.append("><title>").append(esc(dica)).append("</title></use>").toString();
        }
        return b.append("/>").toString();
    }

    private static String circulo(double r, String fundo, String traco, double largura) {
        return circulo(r, fundo, traco, largura, 1);
    }

    private static String circulo(double r, String fundo, String traco, double largura, double opacidade) {
        return "<circle cx=\"500\" cy=\"500\" r=\"" + n(r) + "\" fill=\"" + fundo + "\" stroke=\"" + traco
                + "\" stroke-width=\"" + n(largura) + "\"" + (opacidade < 1 ? " stroke-opacity=\"" + n(opacidade) + "\"" : "")
                + "/>";
    }

    private static String circuloEm(double cx, double cy, double r, String cor) {
        return "<circle cx=\"" + n(cx) + "\" cy=\"" + n(cy) + "\" r=\"" + n(r) + "\" fill=\"" + cor + "\"/>";
    }

    private static String linha(double a, double r1, double r2, String cor, double largura, double opacidade) {
        return "<line x1=\"" + n(x(a, r1)) + "\" y1=\"" + n(y(a, r1)) + "\" x2=\"" + n(x(a, r2)) + "\" y2=\"" + n(y(a, r2))
                + "\"" + (cor != null ? " stroke=\"" + cor + "\"" : "") + " stroke-width=\"" + n(largura) + "\""
                + (opacidade < 1 ? " stroke-opacity=\"" + n(opacidade) + "\"" : "") + "/>";
    }

    private static String linha2(double x1, double y1, double x2, double y2, String cor) {
        return "<line x1=\"" + n(x1) + "\" y1=\"" + n(y1) + "\" x2=\"" + n(x2) + "\" y2=\"" + n(y2) + "\" stroke=\"" + cor
                + "\" stroke-width=\"1\"/>";
    }

    private static String texto(double cx, double cy, String t, double tam, String cor, int peso) {
        return "<text x=\"" + n(cx) + "\" y=\"" + n(cy) + "\" font-family=\"" + LETRA + "\" font-size=\"" + n(tam)
                + "\" font-weight=\"" + peso + "\" fill=\"" + cor
                + "\" text-anchor=\"middle\" dominant-baseline=\"central\">" + esc(t) + "</text>";
    }

    /** A estrela de oito pontas do emblema, no centro. */
    private static String estrela(double r, String cor, double opacidade) {
        List<String> pts = new ArrayList<>();
        for (int k = 0; k < 16; k++) {
            double raio = k % 4 == 0 ? r : k % 2 == 0 ? r * 0.62 : r * 0.22;
            double a = k * Math.PI / 8 - Math.PI / 2;
            pts.add(n(C + raio * Math.cos(a)) + "," + n(C + raio * Math.sin(a)));
        }
        return "<polygon points=\"" + String.join(" ", pts) + "\" fill=\"" + cor + "\" fill-opacity=\"" + n(opacidade) + "\"/>";
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s, "UTF-8");
    }

    static String n(double v) {
        return Glifos.n(v);
    }
}
