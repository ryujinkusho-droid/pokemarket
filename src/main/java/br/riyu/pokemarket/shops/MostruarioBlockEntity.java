package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.itemmarket.Ordem;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.Funcao;
import br.riyu.pokemarket.registry.Registros;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Vitrine e Quadro. Mostram anuncios que ja existem no mercado; nenhum item fica guardado aqui, entao quebrar
 * o bloco nao perde nada.
 */
public class MostruarioBlockEntity extends BlockEntity {
    /** Um produto em exposicao. "anuncio" serve so para saber quando a lista mudou. */
    public record Exposto(UUID anuncio, ItemStack item, int quantidade, long preco) {}

    private static final int INTERVALO = 40;

    private UUID dono;
    private String nomeDono = "";
    private List<Exposto> expostos = List.of();
    private int relogio;

    public MostruarioBlockEntity(BlockPos pos, BlockState estado) {
        super(Registros.MOSTRUARIO.get(), pos, estado);
    }

    public boolean quadro() {
        return getBlockState().getBlock() instanceof BlocoMercado b && b.funcao == Funcao.QUADRO_LEILOES;
    }

    public void definirDono(UUID dono, String nome) {
        this.dono = dono;
        this.nomeDono = nome;
        setChanged();
    }

    /** Vazio quando mostra os anuncios de todos. */
    public String nomeDono() {
        return nomeDono;
    }

    public List<Exposto> expostos() {
        return expostos;
    }

    public void tick() {
        if (relogio++ % INTERVALO == 0 && level instanceof ServerLevel sl) atualizar(MercadoData.de(sl.getServer()));
    }

    public void atualizar(MercadoData dados) {
        List<Exposto> novos = dados.anuncios().stream().filter(a -> dono == null || a.vendedor().equals(dono))
                .sorted(Ordem.RECENTES.comparador).limit(quadro() ? 4 : 3).map(MostruarioBlockEntity::expor).toList();
        if (iguais(novos, expostos)) return;
        expostos = novos;
        if (level != null) level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Exposto expor(AnuncioItem a) {
        return new Exposto(a.id(), a.modelo(), a.quantidade(), a.precoUnitario());
    }

    private static boolean iguais(List<Exposto> a, List<Exposto> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).anuncio().equals(b.get(i).anuncio()) || a.get(i).quantidade() != b.get(i).quantidade()) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        if (dono != null) tag.putUUID("Dono", dono);
        tag.putString("NomeDono", nomeDono);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        dono = tag.hasUUID("Dono") ? tag.getUUID("Dono") : null;
        nomeDono = tag.getString("NomeDono");
        List<Exposto> lidos = new ArrayList<>();
        ListTag lista = tag.getList("Expostos", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag t = lista.getCompound(i);
            lidos.add(new Exposto(t.getUUID("Id"), ItemStack.parseOptional(registros, t.getCompound("Item")),
                    t.getInt("Quantidade"), t.getLong("Preco")));
        }
        expostos = lidos;
    }

    /** Os produtos vao so para o cliente; no disco nao precisam ficar. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registros) {
        CompoundTag tag = saveCustomOnly(registros);
        ListTag lista = new ListTag();
        for (Exposto e : expostos) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", e.anuncio());
            t.put("Item", e.item().saveOptional(registros));
            t.putInt("Quantidade", e.quantidade());
            t.putLong("Preco", e.preco());
            lista.add(t);
        }
        tag.put("Expostos", lista);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
