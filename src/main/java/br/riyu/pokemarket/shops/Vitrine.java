package br.riyu.pokemarket.shops;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Registro de uma vitrine. Fica nos dados do mundo, nao no bloco, entao conta para o limite e pode ser configurada
 * mesmo com o chunk descarregado. "produtos" sao sempre 4 ids de anuncio, 1 Pokemon e 3 itens; aqui nao ha item nem estoque.
 *
 * @param pos null quando a vitrine foi quebrada e esta guardada com a configuracao
 */
public record Vitrine(UUID id, UUID dono, UUID loja, String nome, String dimensao, BlockPos pos, boolean ativa,
                      List<UUID> produtos) {
    public static final int LUGARES = 4;
    /** Prateleira de cima. Os outros 3 lugares, na de baixo, sao so para itens. */
    public static final int LUGAR_POKEMON = 0;
    public static final int MAX_NOME = 24;
    public static final UUID VAZIO = new UUID(0, 0);
    public static final List<UUID> SEM_PRODUTOS = List.of(VAZIO, VAZIO, VAZIO, VAZIO);

    public boolean colocada() {
        return pos != null;
    }

    /** Um bloco copiado ou movido por outro mod nao vale como a vitrine registrada. */
    public boolean fica(String ondeDimensao, BlockPos onde) {
        return pos != null && pos.equals(onde) && dimensao.equals(ondeDimensao);
    }

    public Vitrine em(UUID novaLoja, String novaDimensao, BlockPos novaPos) {
        return new Vitrine(id, dono, novaLoja, nome, novaDimensao, novaPos, ativa, produtos);
    }

    public Vitrine comDono(UUID novo) {
        return new Vitrine(id, novo, loja, nome, dimensao, pos, ativa, produtos);
    }

    public Vitrine com(String novoNome, boolean novaAtiva, List<UUID> novos) {
        return new Vitrine(id, dono, loja, novoNome, dimensao, pos, novaAtiva, novos);
    }

    public CompoundTag salvar() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putUUID("Dono", dono);
        if (loja != null) t.putUUID("Loja", loja);
        t.putString("Nome", nome);
        t.putString("Dimensao", dimensao);
        if (pos != null) t.putLong("Pos", pos.asLong());
        t.putBoolean("Ativa", ativa);
        ListTag lista = new ListTag();
        for (UUID p : produtos) {
            CompoundTag x = new CompoundTag();
            x.putUUID("Id", p);
            lista.add(x);
        }
        t.put("Produtos", lista);
        return t;
    }

    /** Uma vitrine da 1.1.0, com 6 lugares, volta com os 6 ids: quem chama arruma nos lugares novos. */
    public static Vitrine carregar(CompoundTag t) {
        List<UUID> produtos = new ArrayList<>(SEM_PRODUTOS);
        ListTag lista = t.getList("Produtos", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size() && i < 6; i++) {
            UUID id = lista.getCompound(i).getUUID("Id");
            if (i < LUGARES) produtos.set(i, id);
            else produtos.add(id);
        }
        return new Vitrine(t.getUUID("Id"), t.getUUID("Dono"), t.hasUUID("Loja") ? t.getUUID("Loja") : null,
                t.getString("Nome"), t.getString("Dimensao"), t.contains("Pos") ? BlockPos.of(t.getLong("Pos")) : null,
                t.getBoolean("Ativa"), List.copyOf(produtos));
    }
}
