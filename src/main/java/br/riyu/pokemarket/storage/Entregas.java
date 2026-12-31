package br.riyu.pokemarket.storage;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.pokemonmarket.MercadoPokemon;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Tudo que se compra passa primeiro pela lista de entregas, que e salva junto com o dinheiro. */
public final class Entregas {
    private Entregas() {}

    /** Entrega itens no inventario e Pokemon no time ou no PC. O resto continua na Caixa de Entregas. */
    public static int retirar(MercadoData dados, ServerPlayer jogador) {
        List<ItemStack> fila = dados.entregas(jogador.getUUID());
        int entregues = 0;
        for (Iterator<ItemStack> it = fila.iterator(); it.hasNext(); ) {
            ItemStack s = it.next();
            int antes = s.getCount();
            jogador.getInventory().add(s);
            entregues += antes - s.getCount();
            if (s.isEmpty()) it.remove();
            else break;
        }
        if (entregues > 0) dados.setDirty();
        return entregues + MercadoPokemon.entregarPendentes(dados, jogador);
    }
}
