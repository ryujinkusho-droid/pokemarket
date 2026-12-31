package br.riyu.pokemarket.itemmarket;

import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/** Itens que ja sairam do estoque do vendedor e estao reservados para venda. "modelo" tem sempre 1 unidade. */
public record AnuncioItem(UUID id, UUID vendedor, ItemStack modelo, int quantidade, long precoUnitario,
                          long criadoEm) {
    public AnuncioItem comQuantidade(int nova) {
        return new AnuncioItem(id, vendedor, modelo, nova, precoUnitario, criadoEm);
    }
}
