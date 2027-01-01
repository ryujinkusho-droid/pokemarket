package br.riyu.pokemarket.auction;

import java.util.List;

/** Copia da configuracao dos leiloes. "extensaoMs" e quanto o tempo aumenta em um lance no ultimo minuto. */
public record RegrasLeilao(int taxaPorcento, int minimoPorcento, long extensaoMs, boolean itens, boolean pokemon,
                           boolean imediato, int maxPorJogador, List<Integer> horas, int maxHistorico) {
    public static final RegrasLeilao PADRAO = new RegrasLeilao(5, 5, 60_000, true, true, true, 10,
            List.of(1, 6, 12, 24), 500);

    /** Vale para lance inicial, lances e compra imediata. */
    public static final long TETO = 1_000_000_000_000L;
    public static final long ULTIMO_MINUTO = 60_000;
}
