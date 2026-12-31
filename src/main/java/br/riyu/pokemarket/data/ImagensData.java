package br.riyu.pokemarket.data;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Imagens enviadas pelos jogadores, em data/pokemarket_imagens.dat. O servidor nunca recebe nem abre um PNG:
 * o arquivo e lido no computador do jogador e chegam aqui so as cores de 64x64 pontos, sempre do mesmo tamanho.
 */
public class ImagensData extends SavedData {
    public static final int LADO = 64;
    public static final int BYTES = LADO * LADO * 4;
    public static final String PREFIXO = "png:";

    private final Map<String, byte[]> imagens = new HashMap<>();

    public static ImagensData de(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ImagensData::new, ImagensData::carregar), "pokemarket_imagens");
    }

    /** Devolve o brasao correspondente, ou null se os dados nao tem o tamanho exato. */
    public String guardar(byte[] pontos) {
        if (pontos.length != BYTES) return null;
        String codigo;
        try {
            codigo = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pontos)).substring(0, 40);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        if (imagens.putIfAbsent(codigo, pontos.clone()) == null) setDirty();
        return PREFIXO + codigo;
    }

    public byte[] ler(String brasao) {
        return brasao.startsWith(PREFIXO) ? imagens.get(brasao.substring(PREFIXO.length())) : null;
    }

    public void apagar(String brasao) {
        if (brasao.startsWith(PREFIXO) && imagens.remove(brasao.substring(PREFIXO.length())) != null) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
        CompoundTag t = new CompoundTag();
        imagens.forEach(t::putByteArray);
        tag.put("Imagens", t);
        return tag;
    }

    public static ImagensData carregar(CompoundTag tag, HolderLookup.Provider registros) {
        ImagensData d = new ImagensData();
        CompoundTag t = tag.getCompound("Imagens");
        for (String codigo : t.getAllKeys()) {
            byte[] pontos = t.getByteArray(codigo);
            if (pontos.length == BYTES) d.imagens.put(codigo, pontos);
        }
        return d;
    }
}
