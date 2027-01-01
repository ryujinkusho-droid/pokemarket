package br.riyu.pokemarket.itemmarket;

import br.riyu.pokemarket.pokemonmarket.FichaPokemon;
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
 * @param ficha   dados do Pokemon para os filtros; null em itens e em anuncios de antes da 1.4
 * @param rotulo  especie do Pokemon, para a pesquisa e o historico; vazio para itens
 */
public record AnuncioItem(UUID id, UUID vendedor, UUID loja, ItemStack modelo, int quantidade, long precoUnitario,
                          long criadoEm, CompoundTag pokemon, String rotulo,
                          FichaPokemon ficha) {
    public static AnuncioItem item(UUID vendedor, UUID loja, ItemStack modelo, int quantidade, long preco) {
        return new AnuncioItem(UUID.randomUUID(), vendedor, loja, modelo, quantidade, preco,
                System.currentTimeMillis(), null, "", null);
    }

    public static AnuncioItem pokemon(UUID vendedor, UUID loja, ItemStack imagem, CompoundTag dados, String especie,
                                      FichaPokemon ficha, long preco) {
        return new AnuncioItem(UUID.randomUUID(), vendedor, loja, imagem, 1, preco, System.currentTimeMillis(), dados,
                especie, ficha);
    }

    public boolean ehPokemon() {
        return pokemon != null;
    }

    public Categoria categoria() {
        return ehPokemon() ? Categoria.POKEMON : Categoria.de(modelo);
    }

    public AnuncioItem comQuantidade(int nova) {
        return new AnuncioItem(id, vendedor, loja, modelo, nova, precoUnitario, criadoEm, pokemon, rotulo, ficha);
    }

    public AnuncioItem comFicha(FichaPokemon nova) {
        return new AnuncioItem(id, vendedor, loja, modelo, quantidade, precoUnitario, criadoEm, pokemon, rotulo, nova);
    }

    public AnuncioItem comPreco(long novo) {
        return new AnuncioItem(id, vendedor, loja, modelo, quantidade, novo, criadoEm, pokemon, rotulo, ficha);
    }

    public AnuncioItem deVendedor(UUID novo) {
        return new AnuncioItem(id, novo, loja, modelo, quantidade, precoUnitario, criadoEm, pokemon, rotulo, ficha);
    }

    public AnuncioItem naLoja(UUID nova) {
        return new AnuncioItem(id, vendedor, nova, modelo, quantidade, precoUnitario, criadoEm, pokemon, rotulo, ficha);
    }
}
