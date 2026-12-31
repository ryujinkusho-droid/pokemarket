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
                            int paginas, List<Linha> meus, List<LinhaEstoque> estoque, List<Registro> historico,
                            MercadoData.Totais totais, int entregas, Resultado resultado)
        implements CustomPacketPayload {
    public record Linha(UUID id, ItemStack item, int quantidade, long preco, String vendedor, boolean meu) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            ItemStack.STREAM_CODEC.encode(b, item);
            b.writeVarInt(quantidade);
            b.writeLong(preco);
            b.writeUtf(vendedor);
            b.writeBoolean(meu);
        }

        static Linha ler(RegistryFriendlyByteBuf b) {
            return new Linha(b.readUUID(), ItemStack.STREAM_CODEC.decode(b), b.readVarInt(), b.readLong(),
                    b.readUtf(), b.readBoolean());
        }
    }

    /** Um tipo de item do estoque, somando todas as pilhas iguais. */
    public record LinhaEstoque(int slot, ItemStack item, int total) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeVarInt(slot);
            ItemStack.STREAM_CODEC.encode(b, item);
            b.writeVarInt(total);
        }

        static LinhaEstoque ler(RegistryFriendlyByteBuf b) {
            return new LinhaEstoque(b.readVarInt(), ItemStack.STREAM_CODEC.decode(b), b.readVarInt());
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
        lista(b, meus, l -> l.escrever(b));
        lista(b, estoque, l -> l.escrever(b));
        lista(b, historico, r -> r.escrever(b));
        b.writeLong(totais.faturamento());
        b.writeLong(totais.taxas());
        b.writeLong(totais.vendas());
        b.writeVarInt(entregas);
        b.writeBoolean(resultado.ok());
        b.writeUtf(resultado.chave());
    }

    private static EstadoPayload ler(RegistryFriendlyByteBuf b) {
        return new EstadoPayload(b.readBoolean(), b.readEnum(Aba.class), b.readUtf(), b.readLong(), b.readVarInt(),
                lista(b, Linha::ler), b.readVarInt(), b.readVarInt(), lista(b, Linha::ler),
                lista(b, LinhaEstoque::ler), lista(b, Registro::ler),
                new MercadoData.Totais(b.readLong(), b.readLong(), b.readLong()), b.readVarInt(),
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
