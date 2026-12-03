package org.lumiere.astrale.web;

import java.time.LocalDate;
import org.lumiere.astrale.cidades.Cidades;
import org.lumiere.astrale.mapa.Calculador.PedidoInvalido;
import org.lumiere.astrale.mapa.Pedido;

/** O dia (padrao: hoje no lugar) e o lugar: a cidade da lista ou as coordenadas com o fuso. */
public class AlmanaqueForm extends CiclosForms.LocalForm {

    private String data;
    private String zodiaco;

    Pedido.Local local(Cidades cidades) {
        Pedido.Local l = paraLocal(cidades);
        if (l == null) {
            throw new PedidoInvalido("cidade", "Escolha a cidade.");
        }
        return l;
    }

    LocalDate dia() {
        LocalDate d = CiclosForms.data(data, "data", LocalDate.now());
        if (d.getYear() < Pedido.PRIMEIRO_ANO || d.getYear() > Pedido.ULTIMO_ANO) {
            throw new PedidoInvalido("data", "Os dias vão de " + Pedido.PRIMEIRO_ANO + " a " + Pedido.ULTIMO_ANO + ".");
        }
        return d;
    }

    public String getData() {
        return data;
    }

    public void setData(String data) {
        this.data = data;
    }

    public String getZodiaco() {
        return zodiaco;
    }

    public void setZodiaco(String zodiaco) {
        this.zodiaco = zodiaco;
    }
}
