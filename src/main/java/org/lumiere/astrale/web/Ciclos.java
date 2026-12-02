package org.lumiere.astrale.web;

import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.lumiere.astrale.cidades.Cidades;
import org.lumiere.astrale.desenho.Roda;
import org.lumiere.astrale.mapa.Calculador;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Revolucao;
import org.lumiere.astrale.mapa.Sinastria;
import org.lumiere.astrale.mapa.Transitos;
import org.lumiere.astrale.web.CiclosForms.RevolucaoForm;
import org.lumiere.astrale.web.CiclosForms.SinastriaForm;
import org.lumiere.astrale.web.CiclosForms.TransitosForm;
import org.springframework.stereotype.Component;

/** Os transitos, a revolucao solar e a sinastria a partir dos pedidos, para o site e para a API. */
@Component
public class Ciclos {

    private final Calculador calculador;
    private final Cidades cidades;
    private final Transitos transitos;
    private final Revolucao revolucao;
    private final Roda roda;

    public Ciclos(Calculador calculador, Cidades cidades, Transitos transitos, Revolucao revolucao, Roda roda) {
        this.calculador = calculador;
        this.cidades = cidades;
        this.transitos = transitos;
        this.revolucao = revolucao;
        this.roda = roda;
    }

    /** Sem momento, agora; sem periodo, doze meses a partir do dia do momento. */
    public Transitos.Resultado transitos(TransitosForm f) {
        Mapa natal = calculador.calcular(f.paraPedido(cidades));
        ZoneId fuso = natal.pedido().local().fuso();
        Instant momento = f.momento(fuso);
        LocalDate de = f.de(LocalDate.ofInstant(momento, fuso));
        return transitos.calcular(natal, momento, de, f.ate(de.plusMonths(12).minusDays(1)));
    }

    /** Sem ano, a revolucao que esta' valendo hoje (a do ultimo aniversario). */
    public Revolucao.Resultado revolucao(RevolucaoForm f) {
        Mapa natal = calculador.calcular(f.paraPedido(cidades));
        int ano = f.getAno() != null ? f.getAno() : anoEmVigor(natal.pedido().data(), LocalDate.now(natal.pedido().local().fuso()));
        return revolucao.calcular(natal, ano, f.getOnde() == null ? null : f.getOnde().paraLocal(cidades));
    }

    public Sinastria.Resultado sinastria(SinastriaForm f) {
        return Sinastria.de(calculador.calcular(f.getA().paraPedido(cidades)), calculador.calcular(f.getB().paraPedido(cidades)));
    }

    static int anoEmVigor(LocalDate nascimento, LocalDate hoje) {
        MonthDay aniversario = MonthDay.from(nascimento);
        return MonthDay.from(hoje).isBefore(aniversario) ? hoje.getYear() - 1 : hoje.getYear();
    }

    public String svg(Transitos.Resultado r, String id) {
        List<Roda.LinhaDeAspecto> linhas = new ArrayList<>();
        for (Transitos.Transito t : r.aspectos()) {
            Mapa.Posicao n = r.natal().posicao(t.natal()).orElseThrow();
            linhas.add(new Roda.LinhaDeAspecto(t.transito().longitude(), n.longitude(), t.tipo(), t.orbe(),
                    t.transito().corpo().nome + " (trânsito) " + t.tipo().nome.toLowerCase(Locale.ROOT) + " " + t.natal().nome
                            + " (orbe " + t.orbeTexto() + ")"));
        }
        return roda.svgDuplo(r.natal(), r.posicoes(), linhas, id, "Trânsitos");
    }

    public String svg(Revolucao.Resultado r, String id) {
        return roda.svg(r.mapa(), id);
    }

    public String svg(Sinastria.Resultado r, String id) {
        List<Roda.LinhaDeAspecto> linhas = new ArrayList<>();
        for (Sinastria.Cruzado c : r.aspectos()) {
            linhas.add(new Roda.LinhaDeAspecto(r.a().posicao(c.a()).orElseThrow().longitude(),
                    r.b().posicao(c.b()).orElseThrow().longitude(), c.tipo(), c.orbe(),
                    c.a().nome + " (1) " + c.tipo().nome.toLowerCase(Locale.ROOT) + " " + c.b().nome + " (2) (orbe " + c.orbeTexto() + ")"));
        }
        return roda.svgDuplo(r.a(), r.b().posicoes(), linhas, id, "Sinastria");
    }
}
