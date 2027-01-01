package br.riyu.pokemarket.client;

/** Tempo que falta, curto o bastante para caber no quadro. */
final class Tempo {
    private Tempo() {}

    static String curto(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        if (s >= 3600) return s / 3600 + "h " + s % 3600 / 60 + "min";
        return s >= 60 ? s / 60 + "min " + s % 60 + "s" : s + "s";
    }
}
