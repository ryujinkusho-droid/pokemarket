package br.riyu.pokemarket.economy;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Saldos em PokeCoin (PC). Nunca ficam negativos e nunca estouram: a operacao e recusada antes de mudar algo. */
public final class Carteiras {
    public static final long SALDO_MAXIMO = 1_000_000_000_000_000L;

    private final Map<UUID, Long> saldos = new HashMap<>();

    public boolean existe(UUID jogador) {
        return saldos.containsKey(jogador);
    }

    public long saldo(UUID jogador) {
        return saldos.getOrDefault(jogador, 0L);
    }

    public void definir(UUID jogador, long valor) {
        saldos.put(jogador, Math.clamp(valor, 0L, SALDO_MAXIMO));
    }

    public boolean podeReceber(UUID jogador, long valor) {
        return valor >= 0 && valor <= SALDO_MAXIMO - saldo(jogador);
    }

    public boolean creditar(UUID jogador, long valor) {
        if (!podeReceber(jogador, valor)) return false;
        saldos.put(jogador, saldo(jogador) + valor);
        return true;
    }

    /** Dinheiro que ja existia e estava reservado, ou o pagamento de uma venda concluida: nunca e recusado. */
    public void devolver(UUID jogador, long valor) {
        if (valor < 0) throw new IllegalArgumentException("valor negativo");
        saldos.put(jogador, saldo(jogador) + valor);
    }

    public boolean debitar(UUID jogador, long valor) {
        if (valor < 0 || saldo(jogador) < valor) return false;
        saldos.put(jogador, saldo(jogador) - valor);
        return true;
    }

    /** Tira "valor" de um e entrega "valor - taxa" ao outro. Ou as duas coisas acontecem, ou nenhuma. */
    public boolean mover(UUID de, UUID para, long valor, long taxa) {
        if (valor <= 0 || taxa < 0 || taxa > valor || de.equals(para)) return false;
        if (saldo(de) < valor || !podeReceber(para, valor - taxa)) return false;
        saldos.put(de, saldo(de) - valor);
        saldos.put(para, saldo(para) + valor - taxa);
        return true;
    }

    public Map<UUID, Long> todos() {
        return Collections.unmodifiableMap(saldos);
    }
}
