package br.riyu.pokemarket.itemmarket;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Produto reservado para venda, que ja saiu do estoque ou do time do vendedor.
 *
 * @param vendedor dono da loja, que recebe o dinheiro
 * @param loja    estabelecimento em que foi anunciado, ou null se o vendedor nao tem balcao
 * @param modelo  item vendido (sempre 1 unidade) ou, para Pokemon, so a imagem dele
 * @param pokemon dados completos do Pokemon, ou null se for um item
 * @param rotulo  especie do Pokemon, para a pesquisa e o historico; vazio para itens
 */
public record AnuncioItem(UUID id, UUID vendedor, UUID loja, ItemStack modelo, int quantidade, long precoUnitario,
                          long criadoEm, CompoundTag pokemon, String rotulo) {
    public static AnuncioItem item(UUID vendedor, UUID loja, ItemStack modelo, int quantidade, long preco) {
        return new AnuncioItem(UUID.randomUUID(), vendedor, loja, modelo, quantidade, preco,
                System.currentTimeMillis(), null, "");
    }

    public static AnuncioItem pokemon(UUID vendedor, UUID loja, ItemStack imagem, CompoundTag dados, String especie,
                                      long preco) {
        return new AnuncioItem(UUID.randomUUID(), vendedor, loja, imagem, 1, preco, System.currentTimeMillis(), dados,
                especie);
    }

    public boolean ehPokemon() {
        return pokemon != null;
    }

    public Categoria categoria() {
        return ehPokemon() ? Categoria.POKEMON : Categoria.de(modelo);
    }

    public AnuncioItem comQuantidade(int nova) {
        return new AnuncioItem(id, vendedor, loja, modelo, nova, precoUnitario, criadoEm, pokemon, rotulo);
    }

    public AnuncioItem comPreco(long novo) {
        return new AnuncioItem(id, vendedor, loja, modelo, quantidade, novo, criadoEm, pokemon, rotulo);
    }

    public AnuncioItem deVendedor(UUID novo) {
        return new AnuncioItem(id, novo, loja, modelo, quantidade, precoUnitario, criadoEm, pokemon, rotulo);
    }

    public AnuncioItem naLoja(UUID nova) {
        return new AnuncioItem(id, vendedor, nova, modelo, quantidade, precoUnitario, criadoEm, pokemon, rotulo);
    }
}
