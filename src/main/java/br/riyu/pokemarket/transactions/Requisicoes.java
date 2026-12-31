package br.riyu.pokemarket.transactions;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Cada clique tem um id. O mesmo id nunca e executado duas vezes (clique duplo, pacote repetido). */
public final class Requisicoes {
    private static final int LEMBRAR = 64;
    private final Map<UUID, Set<UUID>> vistas = new HashMap<>();

    public boolean primeiraVez(UUID jogador, UUID requisicao) {
        Set<UUID> s = vistas.computeIfAbsent(jogador, k -> new LinkedHashSet<>());
        if (!s.add(requisicao)) return false;
        if (s.size() > LEMBRAR) s.remove(s.iterator().next());
        return true;
    }

    public void esquecer(UUID jogador) {
        vistas.remove(jogador);
    }
}
