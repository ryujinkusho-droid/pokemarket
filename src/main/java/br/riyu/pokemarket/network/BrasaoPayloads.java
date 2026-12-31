package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.data.ImagensData;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Mensagens do brasao. As cores da imagem ocupam 16 KB, abaixo do limite de 32 KB por pacote do jogador. */
public final class BrasaoPayloads {
    private BrasaoPayloads() {}

    /** Servidor manda abrir o editor. */
    public record Abrir(UUID loja, String nome, String brasao, boolean permitirPng) implements CustomPacketPayload {
        public static final Type<Abrir> TYPE = new Type<>(PokeMarket.id("brasao_abrir"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Abrir> CODEC = StreamCodec.of((b, p) -> {
            b.writeUUID(p.loja);
            b.writeUtf(p.nome);
            b.writeUtf(p.brasao);
            b.writeBoolean(p.permitirPng);
        }, b -> new Abrir(b.readUUID(), b.readUtf(), b.readUtf(), b.readBoolean()));

        @Override
        public Type<Abrir> type() {
            return TYPE;
        }
    }

    /** Jogador pede para salvar. */
    public record Definir(UUID loja, String nome, String pronta, byte[] pontos) implements CustomPacketPayload {
        public static final Type<Definir> TYPE = new Type<>(PokeMarket.id("brasao_definir"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Definir> CODEC = StreamCodec.of((b, p) -> {
            b.writeUUID(p.loja);
            b.writeUtf(p.nome, 64);
            b.writeUtf(p.pronta, 64);
            b.writeByteArray(p.pontos);
        }, b -> new Definir(b.readUUID(), b.readUtf(64), b.readUtf(64), b.readByteArray(ImagensData.BYTES)));

        @Override
        public Type<Definir> type() {
            return TYPE;
        }
    }

    /** Jogador viu uma placa cuja imagem ainda nao tem. */
    public record Pedir(String brasao) implements CustomPacketPayload {
        public static final Type<Pedir> TYPE = new Type<>(PokeMarket.id("imagem_pedir"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedir> CODEC =
                StreamCodec.of((b, p) -> b.writeUtf(p.brasao, 64), b -> new Pedir(b.readUtf(64)));

        @Override
        public Type<Pedir> type() {
            return TYPE;
        }
    }

    public record Imagem(String brasao, byte[] pontos) implements CustomPacketPayload {
        public static final Type<Imagem> TYPE = new Type<>(PokeMarket.id("imagem"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Imagem> CODEC = StreamCodec.of((b, p) -> {
            b.writeUtf(p.brasao, 64);
            b.writeByteArray(p.pontos);
        }, b -> new Imagem(b.readUtf(64), b.readByteArray(ImagensData.BYTES)));

        @Override
        public Type<Imagem> type() {
            return TYPE;
        }
    }
}
