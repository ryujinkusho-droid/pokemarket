package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.BlocoQuadro;
import br.riyu.pokemarket.registry.Funcao;
import br.riyu.pokemarket.registry.Registros;
import java.util.ArrayList;
import java.util.Comparator;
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
 * Vitrine e Quadro. O quadro mostra sozinho os leiloes que acabam primeiro; a vitrine mostra os anuncios que o dono
 * escolheu no registro dela (ver Vitrine). Nenhum item real fica guardado aqui, entao quebrar o bloco nao perde nem cria nada.
 */
public class MostruarioBlockEntity extends BlockEntity {
    /** Um produto em exposicao. Item vazio e um lugar sem produto. "fim" e a hora em que o leilao acaba, ou 0. */
    public record Exposto(UUID anuncio, ItemStack item, int quantidade, long preco, long fim) {}

    private static final UUID SEM_ANUNCIO = new UUID(0, 0);
    private static final int INTERVALO = 40;

    private UUID vitrine;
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

    public UUID dono() {
        return dono;
    }

    /** Id do registro desta vitrine, ou null se ela ainda nao foi registrada. */
    public UUID vitrine() {
        return vitrine;
    }

    /** O registro desta vitrine, ou null se ele nao existe ou pertence a outro lugar. */
    public Vitrine registro(MercadoData dados) {
        Vitrine v = dados.vitrine(vitrine);
        return v != null && level != null && v.fica(level.dimension().location().toString(), getBlockPos()) ? v : null;
    }

    /** Garante que esta vitrine tem um registro. False se o dono ja esta no limite. */
    public boolean registrar() {
        if (!(level instanceof ServerLevel sl) || dono == null) return false;
        MercadoData dados = MercadoData.de(sl.getServer());
        if (registro(dados) != null) return true;
        Vitrine v = Vitrines.colocar(dados, dono, sl.dimension().location().toString(), getBlockPos(),
                Vitrines.maximo());
        if (v == null) return false;
        ligar(v);
        return true;
    }

    public void ligar(Vitrine v) {
        vitrine = v.id();
        relogio = 0;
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
        if (relogio++ % INTERVALO != 0 || !(level instanceof ServerLevel sl)) return;
        atualizar(MercadoData.de(sl.getServer()));
        if (quadro()) BlocoQuadro.crescer(sl, getBlockPos(), getBlockState());
    }

    public void atualizar(MercadoData dados) {
        // A loja pode ter mudado de dono.
        Vitrine v = registro(dados);
        if (v != null && !v.dono().equals(dono)) definirDono(v.dono(), dados.nome(v.dono()));
        List<Exposto> novos = quadro() ? leiloes(dados) : daVitrine(dados);
        if (iguais(novos, expostos)) return;
        expostos = novos;
        if (level != null) level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static List<Exposto> leiloes(MercadoData dados) {
        return dados.leiloes().stream().sorted(Comparator.comparingLong(Leilao::fim)).limit(6)
                .map(l -> new Exposto(l.id(), l.produto().modelo(), l.produto().quantidade(), l.preco(), l.fim()))
                .toList();
    }

    /** Sempre 4 posicoes, para cada produto ficar no lugar escolhido. */
    private List<Exposto> daVitrine(MercadoData dados) {
        return Vitrines.visiveis(dados, registro(dados)).stream().map(a -> a == null
                ? new Exposto(SEM_ANUNCIO, ItemStack.EMPTY, 0, 0, 0) : expor(a)).toList();
    }

    private static Exposto expor(AnuncioItem a) {
        return new Exposto(a.id(), a.modelo(), a.quantidade(), a.precoUnitario(), 0);
    }

    private static boolean iguais(List<Exposto> a, List<Exposto> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).anuncio().equals(b.get(i).anuncio()) || a.get(i).quantidade() != b.get(i).quantidade()
                    || a.get(i).preco() != b.get(i).preco() || a.get(i).fim() != b.get(i).fim()
                    || !ItemStack.matches(a.get(i).item(), b.get(i).item())) {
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
        if (vitrine != null) tag.putUUID("Vitrine", vitrine);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        dono = tag.hasUUID("Dono") ? tag.getUUID("Dono") : null;
        nomeDono = tag.getString("NomeDono");
        vitrine = tag.hasUUID("Vitrine") ? tag.getUUID("Vitrine") : null;
        List<Exposto> lidos = new ArrayList<>();
        ListTag lista = tag.getList("Expostos", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag t = lista.getCompound(i);
            lidos.add(new Exposto(t.getUUID("Id"), ItemStack.parseOptional(registros, t.getCompound("Item")),
                    t.getInt("Quantidade"), t.getLong("Preco"),
                    t.contains("Falta") ? System.currentTimeMillis() + t.getLong("Falta") : 0));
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
            // O relogio do jogador pode ser diferente do servidor, entao vai o tempo que falta.
            if (e.fim() > 0) t.putLong("Falta", e.fim() - System.currentTimeMillis());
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
