package org.lumiere.astrale.web;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Limite de pedidos por endereco IP, na memoria: o site e' publico, e sem limite um robo
 * calcularia mapas sem parar. Nada disto vai para disco; o IP so' vive aqui pelo tempo da janela.
 */
@Component
public class LimiteDePedidos {

    private final Map<String, Deque<Long>> janelas = new ConcurrentHashMap<>();

    /** true quando o pedido cabe: no maximo {@code maximo} pedidos de {@code tipo} na {@code janela}. */
    public boolean permite(String tipo, String ip, int maximo, Duration janela) {
        long agora = System.currentTimeMillis();
        long corte = agora - janela.toMillis();
        Deque<Long> d = janelas.computeIfAbsent(tipo + "|" + ip, k -> new ArrayDeque<>());
        synchronized (d) {
            while (!d.isEmpty() && d.peekFirst() < corte) {
                d.pollFirst();
            }
            if (d.size() >= maximo) {
                return false;
            }
            d.addLast(agora);
            return true;
        }
    }

    @Scheduled(fixedDelay = 600_000)
    void limpar() {
        long corte = System.currentTimeMillis() - Duration.ofHours(1).toMillis();
        janelas.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast() < corte;
            }
        });
    }
}
