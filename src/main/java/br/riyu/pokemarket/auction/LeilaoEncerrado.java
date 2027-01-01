package br.riyu.pokemarket.auction;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** Linha do historico. So informa: nenhum item ou dinheiro depende dela. "vencedor" null se ninguem levou. */
public record LeilaoEncerrado(UUID id, ItemStack imagem, int quantidade, String nome, UUID vendedor, String loja,
                              UUID vencedor, long valor, long taxa, long quando, int lances, int extensoes,
                              Motivo motivo, Set<UUID> participantes) {
    public enum Motivo { VENDA, IMEDIATA, SEM_LANCES, CANCELADO, CANCELADO_ADMIN }

    public LeilaoEncerrado {
        participantes = Set.copyOf(participantes);
    }

    public CompoundTag salvar(HolderLookup.Provider registros) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.put("Imagem", imagem.saveOptional(registros));
        t.putInt("Quantidade", quantidade);
        t.putString("Nome", nome);
        t.putUUID("Vendedor", vendedor);
        t.putString("Loja", loja);
        if (vencedor != null) t.putUUID("Vencedor", vencedor);
        t.putLong("Valor", valor);
        t.putLong("Taxa", taxa);
        t.putLong("Quando", quando);
        t.putInt("Lances", lances);
        t.putInt("Extensoes", extensoes);
        t.putString("Motivo", motivo.name());
        t.put("Participantes", salvarIds(participantes));
        return t;
    }

    public static LeilaoEncerrado carregar(CompoundTag t, HolderLookup.Provider registros) {
        Motivo motivo = Motivo.CANCELADO;
        for (Motivo m : Motivo.values()) if (m.name().equals(t.getString("Motivo"))) motivo = m;
        return new LeilaoEncerrado(t.getUUID("Id"), ItemStack.parseOptional(registros, t.getCompound("Imagem")),
                t.getInt("Quantidade"), t.getString("Nome"), t.getUUID("Vendedor"), t.getString("Loja"),
                t.hasUUID("Vencedor") ? t.getUUID("Vencedor") : null, t.getLong("Valor"), t.getLong("Taxa"),
                t.getLong("Quando"), t.getInt("Lances"), t.getInt("Extensoes"), motivo,
                carregarIds(t.getList("Participantes", Tag.TAG_COMPOUND)));
    }

    public static ListTag salvarIds(Set<UUID> ids) {
        ListTag lista = new ListTag();
        for (UUID id : ids) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id);
            lista.add(t);
        }
        return lista;
    }

    public static Set<UUID> carregarIds(ListTag lista) {
        Set<UUID> ids = new HashSet<>();
        for (int i = 0; i < lista.size(); i++) ids.add(lista.getCompound(i).getUUID("Id"));
        return ids;
    }
}
