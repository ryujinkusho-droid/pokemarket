package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.LeilaoEncerrado.Motivo;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import br.riyu.pokemarket.network.EstadoPayload.LinhaEstoque;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Conversa entre a tela de leiloes e o servidor. Como no mercado, o cliente so pede; o servidor confere tudo. */
public final class LeilaoPayloads {
    private LeilaoPayloads() {}

    public enum Aba { ATIVOS, PARTICIPO, MEUS, CRIAR, HISTORICO }

    public enum Ordem { ACABANDO, RECENTES, MENOR_PRECO, MAIOR_PRECO }

    public enum Passado { TODOS, MEUS_LEILOES, MEUS_LANCES, VENCI, SEM_VENCEDOR }

    public enum Tipo { CONSULTAR, TROCAR_LOJA, CRIAR_ITEM, CRIAR_POKEMON, LANCE, COMPRAR, CANCELAR }

    /** Como a lista deve vir. "acabando" mostra so os que terminam em menos de 1 hora. */
    public record Visao(Filtro filtro, Ordem ordem, boolean soImediato, boolean acabando, Passado passado) {
        public static final Visao INICIAL = new Visao(Filtro.INICIAL, Ordem.ACABANDO, false, false, Passado.TODOS);

        void escrever(RegistryFriendlyByteBuf b) {
            filtro.escrever(b);
            b.writeEnum(ordem);
            b.writeBoolean(soImediato);
            b.writeBoolean(acabando);
            b.writeEnum(passado);
        }

        static Visao ler(RegistryFriendlyByteBuf b) {
            return new Visao(Filtro.ler(b), b.readEnum(Ordem.class), b.readBoolean(), b.readBoolean(),
                    b.readEnum(Passado.class));
        }
    }

    /**
     * @param alvo     leilao ou, em CRIAR_POKEMON, o Pokemon
     * @param valor    lance, lance inicial ou preco imediato visto
     * @param imediato preco da compra imediata ao criar; 0 sem
     * @param item     id do item que o jogador via no estoque
     */
    public record Pedido(UUID requisicao, Tipo tipo, UUID alvo, int slot, int quantidade, long valor, long imediato,
                         int horas, String item, Aba aba, Visao visao) implements CustomPacketPayload {
        public static final Type<Pedido> TYPE = new Type<>(PokeMarket.id("leilao_pedido"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedido> CODEC = StreamCodec.of((b, p) -> {
            b.writeUUID(p.requisicao);
            b.writeEnum(p.tipo);
            b.writeUUID(p.alvo);
            b.writeVarInt(p.slot);
            b.writeVarInt(p.quantidade);
            b.writeLong(p.valor);
            b.writeLong(p.imediato);
            b.writeVarInt(p.horas);
            b.writeUtf(p.item, 256);
            b.writeEnum(p.aba);
            p.visao.escrever(b);
        }, b -> new Pedido(b.readUUID(), b.readEnum(Tipo.class), b.readUUID(), b.readVarInt(), b.readVarInt(),
                b.readLong(), b.readLong(), b.readVarInt(), b.readUtf(256), b.readEnum(Aba.class), Visao.ler(b)));

        @Override
        public Type<Pedido> type() {
            return TYPE;
        }
    }

    /**
     * "produto.preco" e o lance atual ou, sem lances, o inicial.
     *
     * @param falta milissegundos ate acabar: o relogio do jogador pode estar errado, entao nunca vai a hora
     */
    public record LinhaLeilao(Linha produto, long minimo, long imediato, long falta, int lances, int extensoes,
                              boolean lidero) {
        void escrever(RegistryFriendlyByteBuf b) {
            produto.escrever(b);
            b.writeLong(minimo);
            b.writeLong(imediato);
            b.writeLong(falta);
            b.writeVarInt(lances);
            b.writeVarInt(extensoes);
            b.writeBoolean(lidero);
        }

        static LinhaLeilao ler(RegistryFriendlyByteBuf b) {
            return new LinhaLeilao(Linha.ler(b), b.readLong(), b.readLong(), b.readLong(), b.readVarInt(),
                    b.readVarInt(), b.readBoolean());
        }
    }

    public record LinhaFim(ItemStack imagem, String nome, int quantidade, String loja, String vencedor, long valor,
                           long taxa, long quando, int lances, int extensoes, Motivo motivo) {
        void escrever(RegistryFriendlyByteBuf b) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(b, imagem);
            b.writeUtf(nome);
            b.writeVarInt(quantidade);
            b.writeUtf(loja);
            b.writeUtf(vencedor);
            b.writeLong(valor);
            b.writeLong(taxa);
            b.writeLong(quando);
            b.writeVarInt(lances);
            b.writeVarInt(extensoes);
            b.writeEnum(motivo);
        }

        static LinhaFim ler(RegistryFriendlyByteBuf b) {
            return new LinhaFim(ItemStack.OPTIONAL_STREAM_CODEC.decode(b), b.readUtf(), b.readVarInt(), b.readUtf(),
                    b.readUtf(), b.readLong(), b.readLong(), b.readLong(), b.readVarInt(), b.readVarInt(),
                    b.readEnum(Motivo.class));
        }
    }

    /** @param loja loja em que um leilao novo entra; vazio se o jogador nao pode criar */
    public record Estado(boolean abrir, Aba aba, long saldo, String loja, int taxa, boolean permiteImediato, boolean variasLojas,
                         List<Integer> horas, List<LinhaLeilao> linhas, int pagina, int paginas,
                         List<LinhaLeilao> destaque, List<LinhaEstoque> estoque, List<LinhaFim> historico,
                         Resultado resultado) implements CustomPacketPayload {
        public static final Type<Estado> TYPE = new Type<>(PokeMarket.id("leilao_estado"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Estado> CODEC = StreamCodec.of((b, p) -> {
            b.writeBoolean(p.abrir);
            b.writeEnum(p.aba);
            b.writeLong(p.saldo);
            b.writeUtf(p.loja);
            b.writeVarInt(p.taxa);
            b.writeBoolean(p.permiteImediato);
            b.writeBoolean(p.variasLojas);
            EstadoPayload.lista(b, p.horas, b::writeVarInt);
            EstadoPayload.lista(b, p.linhas, l -> l.escrever(b));
            b.writeVarInt(p.pagina);
            b.writeVarInt(p.paginas);
            EstadoPayload.lista(b, p.destaque, l -> l.escrever(b));
            EstadoPayload.lista(b, p.estoque, l -> l.escrever(b));
            EstadoPayload.lista(b, p.historico, l -> l.escrever(b));
            b.writeBoolean(p.resultado.ok());
            b.writeUtf(p.resultado.chave());
        }, b -> new Estado(b.readBoolean(), b.readEnum(Aba.class), b.readLong(), b.readUtf(), b.readVarInt(),
                b.readBoolean(), b.readBoolean(), EstadoPayload.lista(b, x -> x.readVarInt()), EstadoPayload.lista(b, LinhaLeilao::ler),
                b.readVarInt(), b.readVarInt(), EstadoPayload.lista(b, LinhaLeilao::ler),
                EstadoPayload.lista(b, LinhaEstoque::ler), EstadoPayload.lista(b, LinhaFim::ler),
                new Resultado(b.readBoolean(), b.readUtf())));

        @Override
        public Type<Estado> type() {
            return TYPE;
        }
    }
}
