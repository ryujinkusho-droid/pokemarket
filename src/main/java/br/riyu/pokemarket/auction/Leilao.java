package br.riyu.pokemarket.auction;

import br.riyu.pokemarket.itemmarket.AnuncioItem;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Leilao ativo. O produto ja saiu do estoque ou do time, e o valor de "lance" ja saiu da carteira do lider: enquanto
 * o leilao existe, os dois ficam guardados aqui.
 *
 * @param produto       o que e vendido, com o mesmo id do leilao; o preco dele e o lance inicial do lote inteiro
 * @param imediato      preco da compra imediata, ou 0
 * @param lance         dinheiro reservado do lider, ou 0 sem lances
 * @param participantes todos que ja deram lance
 */
public record Leilao(AnuncioItem produto, long imediato, long inicio, long fim, int extensoes, long lance, UUID lider,
                     int lances, Set<UUID> participantes) {
    public Leilao {
        participantes = Set.copyOf(participantes);
    }

    public static Leilao novo(AnuncioItem produto, long imediato, long agora, int horas) {
        return new Leilao(produto, imediato, agora, agora + horas * 3_600_000L, 0, 0, null, 0, Set.of());
    }

    public UUID id() {
        return produto.id();
    }

    public UUID vendedor() {
        return produto.vendedor();
    }

    public long inicial() {
        return produto.precoUnitario();
    }

    /** Lance atual ou, sem lances, o inicial. */
    public long preco() {
        return lances == 0 ? inicial() : lance;
    }

    /** O menor lance aceito agora, arredondado para cima. */
    public long minimo(int porcento) {
        return lances == 0 ? inicial() : Math.max(lance + 1, (lance * (100 + porcento) + 99) / 100);
    }

    Leilao comLance(UUID quem, long valor, long novoFim) {
        Set<UUID> todos = new HashSet<>(participantes);
        todos.add(quem);
        return new Leilao(produto, imediato, inicio, novoFim, extensoes + (novoFim == fim ? 0 : 1), valor, quem,
                lances + 1, todos);
    }

    /** O dinheiro do lider ja foi devolvido. */
    public Leilao semLances() {
        return new Leilao(produto, imediato, inicio, fim, extensoes, 0, null, 0, participantes);
    }

    public Leilao comProduto(AnuncioItem novo) {
        return new Leilao(novo, imediato, inicio, fim, extensoes, lance, lider, lances, participantes);
    }
}
