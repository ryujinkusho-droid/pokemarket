package br.riyu.pokemarket.pokemonmarket;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.shops.CobblemonPonte;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/**
 * Entrada e saida de Pokemon do mercado. Enquanto anunciado, ele existe so aqui, fora do time e do PC, entao nao
 * pode ser usado nem vendido duas vezes. A compra em si e a mesma dos itens, em MercadoItens.
 */
public final class MercadoPokemon {
    private MercadoPokemon() {}

    public static Resultado anunciar(MercadoData dados, Regras regras, ServerPlayer jogador, Loja loja, int posicao,
                                     UUID esperado, long preco) {
        if (!PokeMarket.COBBLEMON) return Resultado.erro("sem_cobblemon");
        if (preco < 1 || preco > regras.precoMaximo()) return Resultado.erro("preco_invalido");
        // O dinheiro vai para o dono, entao so ele anuncia os proprios Pokemon.
        UUID eu = jogador.getUUID();
        if (!loja.dono().equals(eu)) return Resultado.erro("so_dono_pokemon");
        if (dados.anuncios().stream().filter(a -> a.vendedor().equals(eu)).count() >= regras.maxAnuncios()) {
            return Resultado.erro("muitos_anuncios");
        }
        CobblemonPonte.Retirada r = CobblemonPonte.retirar(jogador, posicao, esperado);
        if (r.erro() != null) return Resultado.erro(r.erro());
        dados.salvarAnuncio(AnuncioItem.pokemon(eu, loja.id(), r.imagem(), r.dados(), r.especie(), preco));
        return Resultado.sucesso("anunciado");
    }

    /** Entrega o que couber no time ou no PC; o resto continua esperando. Devolve quantos chegaram. */
    public static int entregarPendentes(MercadoData dados, ServerPlayer jogador) {
        if (!PokeMarket.COBBLEMON) return 0;
        List<PokemonGuardado> fila = dados.pokemons(jogador.getUUID());
        int entregues = 0;
        while (!fila.isEmpty() && CobblemonPonte.entregar(jogador, fila.get(0).dados())) {
            fila.remove(0);
            entregues++;
            dados.setDirty();
        }
        return entregues;
    }
}
