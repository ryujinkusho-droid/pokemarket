package br.riyu.pokemarket.config;

/** Copia simples da configuracao. Os servicos recebem isto pronto, o que permite testa-los sem arquivo. */
public record Regras(long saldoInicial, int taxaPorcento, int maxAnuncios, int maxHistorico, long precoMaximo) {
    public static final Regras PADRAO = new Regras(500, 5, 20, 100, 1_000_000_000L);
}
