package org.lumiere.astrale.textos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FormatarTest {

    @Test
    void paragrafosNegritoItalicoELinks() {
        assertEquals("<p>Um <strong>forte</strong> e <em>leve</em>.</p><p>Dois <a href=\"https://x.org\" rel=\"noopener\">aqui</a></p>",
                Formatar.paraHtml("Um **forte** e *leve*.\n\nDois [aqui](https://x.org)"));
    }

    @Test
    void quemEditaNaoInjetaHtml() {
        assertEquals("<p>&lt;script&gt;alert(1)&lt;/script&gt;</p>", Formatar.paraHtml("<script>alert(1)</script>"));
        assertEquals("<p>[x](javascript:alert(1))</p>", Formatar.paraHtml("[x](javascript:alert(1))"));
    }

    @Test
    void oArquivoDePadroes() {
        Map<String, Textos.Definicao> d = new LinkedHashMap<>();
        Textos.ler("# comentario\n@ a.b | Grupo | Rótulo | curto\nUm\n@ c | G | R\nDois\n\nTres\n", d);
        assertEquals("Um", d.get("a.b").padrao());
        assertEquals(Textos.Formato.CURTO, d.get("a.b").formato());
        assertEquals("Dois\n\nTres", d.get("c").padrao());
        assertEquals(Textos.Formato.LONGO, d.get("c").formato());
    }
}
