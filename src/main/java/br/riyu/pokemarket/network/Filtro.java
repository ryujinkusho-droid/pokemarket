package br.riyu.pokemarket.network;

import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.itemmarket.Categoria;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.itemmarket.Ordem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Item;

/**
 * Pesquisa do catalogo. O servidor nao sabe o idioma do jogador, entao o cliente manda tambem os numeros dos
 * itens cujo nome traduzido bate com o texto ("espada" acha minecraft:iron_sword).
 * "loja" e o id de uma loja; vazio mostra todas.
 */
public record Filtro(String busca, List<Integer> itens, String loja, Categoria categoria, Ordem ordem, int pagina,
                     int porPagina, FiltroProduto extra) {
    public static final int MAX_BUSCA = 40;
    public static final int MAX_ITENS = 512;
    public static final Filtro INICIAL = new Filtro("", List.of(), "", Categoria.TODOS, Ordem.RECENTES, 0, 6,
            FiltroProduto.NENHUM);

    public Filtro daLoja(UUID loja) {
        return new Filtro(busca, itens, loja == null ? "" : loja.toString(), categoria, ordem, pagina, porPagina, extra);
    }

    public boolean aceita(AnuncioItem a, FiltroProduto.Raridade criterio) {
        if (!loja.isEmpty() && (a.loja() == null || !loja.equals(a.loja().toString()))) return false;
        if (categoria != Categoria.TODOS && a.categoria() != categoria) return false;
        return extra.aceita(a, a.precoUnitario(), criterio) && combina(a);
    }

    /** So o texto da pesquisa. */
    public boolean combina(AnuncioItem a) {
        String texto = busca.trim().toLowerCase(Locale.ROOT);
        if (a.ehPokemon()) return texto.isEmpty() || a.rotulo().toLowerCase(Locale.ROOT).contains(texto);
        return texto.isEmpty() || itens.contains(Item.getId(a.modelo().getItem()))
                || MercadoItens.idDe(a.modelo()).contains(texto);
    }

    public void escrever(RegistryFriendlyByteBuf b) {
        b.writeUtf(busca, MAX_BUSCA);
        b.writeVarInt(Math.min(itens.size(), MAX_ITENS));
        for (int i = 0; i < itens.size() && i < MAX_ITENS; i++) b.writeVarInt(itens.get(i));
        b.writeUtf(loja, MAX_BUSCA);
        b.writeEnum(categoria);
        b.writeEnum(ordem);
        b.writeVarInt(pagina);
        b.writeVarInt(porPagina);
        extra.escrever(b);
    }

    public static Filtro ler(RegistryFriendlyByteBuf b) {
        String busca = b.readUtf(MAX_BUSCA);
        int n = b.readVarInt();
        if (n < 0 || n > MAX_ITENS) throw new IllegalArgumentException("filtro grande demais");
        List<Integer> itens = new ArrayList<>(n);
        for (int i = 0; i < n; i++) itens.add(b.readVarInt());
        return new Filtro(busca, itens, b.readUtf(MAX_BUSCA), b.readEnum(Categoria.class), b.readEnum(Ordem.class),
                Math.clamp(b.readVarInt(), 0, 100_000), Math.clamp(b.readVarInt(), 1, 20),
                FiltroProduto.ler(b));
    }
}
