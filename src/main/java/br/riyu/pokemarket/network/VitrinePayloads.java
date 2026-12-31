package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import br.riyu.pokemarket.shops.Vitrine;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class VitrinePayloads {
    private VitrinePayloads() {}

    /** Abre a configuracao para o dono. "disponiveis" sao os anuncios ativos da loja. */
    public record Configurar(UUID vitrine, String nome, boolean ativa, List<UUID> produtos, String loja, boolean podeTrocar,
                             List<Linha> disponiveis)
            implements CustomPacketPayload {
        public static final Type<Configurar> TYPE = new Type<>(PokeMarket.id("vitrine_configurar"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Configurar> CODEC = StreamCodec.of((b, p) -> {
            b.writeUUID(p.vitrine);
            b.writeUtf(p.nome);
            b.writeBoolean(p.ativa);
            ids(b, p.produtos);
            b.writeUtf(p.loja);
            b.writeBoolean(p.podeTrocar);
            linhas(b, p.disponiveis);
        }, b -> new Configurar(b.readUUID(), b.readUtf(), b.readBoolean(), ids(b), b.readUtf(),
                b.readBoolean(), linhas(b)));

        @Override
        public Type<Configurar> type() {
            return TYPE;
        }
    }

    public record Salvar(UUID vitrine, String nome, boolean ativa, List<UUID> produtos) implements CustomPacketPayload {
        public static final Type<Salvar> TYPE = new Type<>(PokeMarket.id("vitrine_salvar"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Salvar> CODEC = StreamCodec.of((b, p) -> {
            b.writeUUID(p.vitrine);
            b.writeUtf(p.nome, 64);
            b.writeBoolean(p.ativa);
            ids(b, p.produtos);
        }, b -> new Salvar(b.readUUID(), b.readUtf(64), b.readBoolean(), ids(b)));

        @Override
        public Type<Salvar> type() {
            return TYPE;
        }
    }

    /** O que o visitante ve. */
    public record Ver(boolean abrir, String nome, String loja, List<Linha> produtos) implements CustomPacketPayload {
        public static final Type<Ver> TYPE = new Type<>(PokeMarket.id("vitrine_ver"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ver> CODEC = StreamCodec.of((b, p) -> {
            b.writeBoolean(p.abrir);
            b.writeUtf(p.nome);
            b.writeUtf(p.loja);
            linhas(b, p.produtos);
        }, b -> new Ver(b.readBoolean(), b.readUtf(), b.readUtf(), linhas(b)));

        @Override
        public Type<Ver> type() {
            return TYPE;
        }
    }

    /** Sempre 4 ids, entao o tamanho nao depende do que o jogador manda. */
    private static void ids(RegistryFriendlyByteBuf b, List<UUID> ids) {
        for (int i = 0; i < Vitrine.LUGARES; i++) b.writeUUID(i < ids.size() ? ids.get(i) : Vitrine.VAZIO);
    }

    private static List<UUID> ids(RegistryFriendlyByteBuf b) {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < Vitrine.LUGARES; i++) ids.add(b.readUUID());
        return ids;
    }

    private static void linhas(RegistryFriendlyByteBuf b, List<Linha> linhas) {
        b.writeVarInt(linhas.size());
        for (Linha l : linhas) l.escrever(b);
    }

    private static List<Linha> linhas(RegistryFriendlyByteBuf b) {
        int n = b.readVarInt();
        List<Linha> linhas = new ArrayList<>();
        for (int i = 0; i < n; i++) linhas.add(Linha.ler(b));
        return linhas;
    }
}
