package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** O que a tela precisa para se desenhar. "loja" e o nome do vendedor filtrado, ou vazio. "abrir" manda abrir a tela; sem ele, so atualiza a que ja esta aberta. */
public record EstadoPayload(boolean abrir, Aba aba, String loja, long saldo, int taxa, List<Linha> catalogo, int pagina,
                            int paginas, List<Linha> destaque, List<Linha> meus, List<LinhaEstoque> estoque, List<Registro> historico,
                            MercadoData.Totais totais, int entregas, List<LinhaVitrine> vitrines, int maxVitrines,
                            Resultado resultado)
        implements CustomPacketPayload {
    public record Linha(UUID id, ItemStack item, int quantidade, long preco, String vendedor, String loja, boolean meu,
                        boolean pokemon) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            ItemStack.STREAM_CODEC.encode(b, item);
            b.writeVarInt(quantidade);
            b.writeLong(preco);
            b.writeUtf(vendedor);
            b.writeUtf(loja);
            b.writeBoolean(meu);
            b.writeBoolean(pokemon);
        }

        static Linha ler(RegistryFriendlyByteBuf b) {
            return new Linha(b.readUUID(), ItemStack.STREAM_CODEC.decode(b), b.readVarInt(), b.readLong(),
                    b.readUtf(), b.readUtf(), b.readBoolean(), b.readBoolean());
        }
    }

    /** Uma vitrine do jogador na aba Minhas Vitrines. */
    public record LinhaVitrine(UUID id, String nome, boolean ativa, boolean colocada, String local,
                               List<ItemStack> previa) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            b.writeUtf(nome);
            b.writeBoolean(ativa);
            b.writeBoolean(colocada);
            b.writeUtf(local);
            lista(b, previa, s -> ItemStack.STREAM_CODEC.encode(b, s));
        }

        static LinhaVitrine ler(RegistryFriendlyByteBuf b) {
            return new LinhaVitrine(b.readUUID(), b.readUtf(), b.readBoolean(), b.readBoolean(), b.readUtf(),
                    lista(b, ItemStack.STREAM_CODEC::decode));
        }
    }

    /** Um tipo de item do estoque, somando as pilhas iguais, ou um Pokemon do time ("pokemon" diferente de zero). */
    public record LinhaEstoque(int slot, ItemStack item, int total, UUID pokemon) {
        public boolean ehPokemon() {
            return !pokemon.equals(AcaoPayload.SEM_ALVO);
        }

        void escrever(RegistryFriendlyByteBuf b) {
            b.writeVarInt(slot);
            ItemStack.STREAM_CODEC.encode(b, item);
            b.writeVarInt(total);
            b.writeUUID(pokemon);
        }

        static LinhaEstoque ler(RegistryFriendlyByteBuf b) {
            return new LinhaEstoque(b.readVarInt(), ItemStack.STREAM_CODEC.decode(b), b.readVarInt(), b.readUUID());
        }
    }

    public static final Type<EstadoPayload> TYPE = new Type<>(PokeMarket.id("estado"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EstadoPayload> CODEC =
            StreamCodec.of((b, p) -> p.escrever(b), EstadoPayload::ler);

    private void escrever(RegistryFriendlyByteBuf b) {
        b.writeBoolean(abrir);
        b.writeEnum(aba);
        b.writeUtf(loja);
        b.writeLong(saldo);
        b.writeVarInt(taxa);
        lista(b, catalogo, l -> l.escrever(b));
        b.writeVarInt(pagina);
        b.writeVarInt(paginas);
        lista(b, destaque, l -> l.escrever(b));
        lista(b, meus, l -> l.escrever(b));
        lista(b, estoque, l -> l.escrever(b));
        lista(b, historico, r -> r.escrever(b));
        b.writeLong(totais.faturamento());
        b.writeLong(totais.taxas());
        b.writeLong(totais.vendas());
        b.writeVarInt(entregas);
        lista(b, vitrines, l -> l.escrever(b));
        b.writeVarInt(maxVitrines);
        b.writeBoolean(resultado.ok());
        b.writeUtf(resultado.chave());
    }

    private static EstadoPayload ler(RegistryFriendlyByteBuf b) {
        return new EstadoPayload(b.readBoolean(), b.readEnum(Aba.class), b.readUtf(), b.readLong(), b.readVarInt(),
                lista(b, Linha::ler), b.readVarInt(), b.readVarInt(), lista(b, Linha::ler), lista(b, Linha::ler),
                lista(b, LinhaEstoque::ler), lista(b, Registro::ler),
                new MercadoData.Totais(b.readLong(), b.readLong(), b.readLong()), b.readVarInt(),
                lista(b, LinhaVitrine::ler), b.readVarInt(),
                new Resultado(b.readBoolean(), b.readUtf()));
    }

    private static <T> void lista(RegistryFriendlyByteBuf b, List<T> itens, Consumer<T> escritor) {
        b.writeVarInt(itens.size());
        itens.forEach(escritor);
    }

    private static <T> List<T> lista(RegistryFriendlyByteBuf b, Function<RegistryFriendlyByteBuf, T> leitor) {
        int n = b.readVarInt();
        List<T> itens = new ArrayList<>();
        for (int i = 0; i < n; i++) itens.add(leitor.apply(b));
        return itens;
    }

    @Override
    public Type<EstadoPayload> type() {
        return TYPE;
    }
}
