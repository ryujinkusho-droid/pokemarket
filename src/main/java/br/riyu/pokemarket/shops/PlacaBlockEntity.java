package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.registry.Registros;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Placa ligada a uma loja. Todas as placas da mesma loja mostram o mesmo brasao. */
public class PlacaBlockEntity extends BlockEntity {
    private UUID dono;
    private UUID loja;
    private String brasao = "";
    private int relogio;

    public PlacaBlockEntity(BlockPos pos, BlockState estado) {
        super(Registros.PLACA_BE.get(), pos, estado);
    }

    public UUID dono() {
        return dono;
    }

    public String brasao() {
        return brasao;
    }

    public void ligar(UUID dono, Loja loja) {
        this.dono = dono;
        this.loja = loja == null ? null : loja.id();
        setChanged();
        if (loja != null) mostrar(loja.brasao());
    }

    /** A loja desta placa, procurando um balcao do dono por perto se ela ainda nao tem uma. */
    public Loja loja(ServerLevel mundo) {
        MercadoData dados = MercadoData.de(mundo.getServer());
        Loja l = loja == null ? null : dados.loja(loja);
        if (l == null && dono != null) {
            l = dados.lojaPerto(dono, mundo.dimension().location().toString(), getBlockPos());
            if (l != null) ligar(dono, l);
        }
        return l;
    }

    public void tick() {
        if (relogio++ % 20 != 0 || !(level instanceof ServerLevel sl)) return;
        if (loja == null) return;
        Loja l = MercadoData.de(sl.getServer()).loja(loja);
        if (l == null) {
            // Loja excluida: a placa fica vazia e pode ser ligada a outra com um clique.
            loja = null;
            setChanged();
            mostrar("");
            return;
        }
        if (!l.dono().equals(dono)) ligar(l.dono(), l);
        mostrar(l.brasao());
    }

    private void mostrar(String novo) {
        if (novo.equals(brasao)) return;
        brasao = novo;
        setChanged();
        if (level != null) level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        if (dono != null) tag.putUUID("Dono", dono);
        if (loja != null) tag.putUUID("Loja", loja);
        tag.putString("Brasao", brasao);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        dono = tag.hasUUID("Dono") ? tag.getUUID("Dono") : null;
        loja = tag.hasUUID("Loja") ? tag.getUUID("Loja") : null;
        brasao = tag.getString("Brasao");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registros) {
        return saveCustomOnly(registros);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
