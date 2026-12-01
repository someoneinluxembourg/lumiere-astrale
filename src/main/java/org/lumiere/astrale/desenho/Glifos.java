package org.lumiere.astrale.desenho;

import java.awt.Font;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Os simbolos astrologicos como caminhos SVG, tirados das fontes Noto Sans Symbols (OFL).
 *
 * Desenhados, e nao como texto: o SVG da roda fica inteiro sozinho, igual em qualquer aparelho,
 * dentro de outro sistema ou num PDF, sem depender de o telefone ter a fonte (no Android, os
 * signos viravam emoji).
 */
@Component
public class Glifos {

    /** Um simbolo num quadrado de 100 x 100 centrado em (0, 0). */
    public record Glifo(int codigo, String caminho) {

        public String id() {
            return "g" + Integer.toHexString(codigo);
        }
    }

    private final Font[] fontes;
    private final Map<Integer, Glifo> cache = new ConcurrentHashMap<>();

    public Glifos() {
        fontes = new Font[] {carregar("/fontes/NotoSansSymbols-Regular.ttf"), carregar("/fontes/NotoSansSymbols2-Regular.ttf")};
    }

    private static Font carregar(String recurso) {
        try (InputStream in = Glifos.class.getResourceAsStream(recurso)) {
            return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(200f);
        } catch (Exception e) {
            throw new IllegalStateException("Fonte " + recurso, e);
        }
    }

    public Glifo glifo(int codigo) {
        return cache.computeIfAbsent(codigo, this::desenhar);
    }

    private Glifo desenhar(int codigo) {
        Font f = fontes[0].canDisplay(codigo) ? fontes[0] : fontes[1];
        Shape s = f.createGlyphVector(new FontRenderContext(null, true, true), Character.toChars(codigo)).getOutline();
        Rectangle2D b = s.getBounds2D();
        double k = 100.0 / Math.max(b.getWidth(), b.getHeight());
        double cx = b.getCenterX(), cy = b.getCenterY();
        StringBuilder d = new StringBuilder();
        double[] p = new double[6];
        for (PathIterator it = s.getPathIterator(null); !it.isDone(); it.next()) {
            int tipo = it.currentSegment(p);
            switch (tipo) {
                case PathIterator.SEG_MOVETO -> d.append('M').append(n((p[0] - cx) * k)).append(' ').append(n((p[1] - cy) * k));
                case PathIterator.SEG_LINETO -> d.append('L').append(n((p[0] - cx) * k)).append(' ').append(n((p[1] - cy) * k));
                case PathIterator.SEG_QUADTO -> d.append('Q').append(n((p[0] - cx) * k)).append(' ').append(n((p[1] - cy) * k))
                        .append(' ').append(n((p[2] - cx) * k)).append(' ').append(n((p[3] - cy) * k));
                case PathIterator.SEG_CUBICTO -> d.append('C').append(n((p[0] - cx) * k)).append(' ').append(n((p[1] - cy) * k))
                        .append(' ').append(n((p[2] - cx) * k)).append(' ').append(n((p[3] - cy) * k))
                        .append(' ').append(n((p[4] - cx) * k)).append(' ').append(n((p[5] - cy) * k));
                case PathIterator.SEG_CLOSE -> d.append('Z');
                default -> {
                }
            }
        }
        return new Glifo(codigo, d.toString());
    }

    static String n(double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
