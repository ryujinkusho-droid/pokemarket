package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.shops.Ramo;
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

/** O que a tela precisa para se desenhar. "loja" e o estabelecimento deste balcao,
 * ou null; "filtro" e a loja que esta sendo olhada no catalogo, ou vazio.
 * "abrir" manda abrir a tela; sem ele, so atualiza a que ja esta aberta. */
public record EstadoPayload(boolean abrir, Aba aba, DadosLoja loja, String filtro, String nomeFiltro, long saldo, int taxa, List<Linha> catalogo, int pagina,
                            int paginas, List<Linha> destaque, List<Linha> meus, List<LinhaEstoque> estoque, List<Registro> historico,
                            MercadoData.Totais totais, int entregas, List<LinhaVitrine> vitrines, int vitrinesUsadas, int maxVitrines,
                            MinhasLojas minhas,                            Resultado resultado)
        implements CustomPacketPayload {
    /** "numeros" sao os da FichaPokemon; menos de 18 quer dizer sem grafico. */
    public record Linha(UUID id, ItemStack item, int quantidade, long preco, String vendedor, String loja, boolean meu,
                        boolean pokemon, List<Integer> numeros) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            ItemStack.STREAM_CODEC.encode(b, item);
            b.writeVarInt(quantidade);
            b.writeLong(preco);
            b.writeUtf(vendedor);
            b.writeUtf(loja);
            b.writeBoolean(meu);
            b.writeBoolean(pokemon);
            lista(b, numeros, b::writeVarInt);
        }

        static Linha ler(RegistryFriendlyByteBuf b) {
            return new Linha(b.readUUID(), ItemStack.STREAM_CODEC.decode(b), b.readVarInt(), b.readLong(),
                    b.readUtf(), b.readUtf(), b.readBoolean(), b.readBoolean(), lista(b, x -> x.readVarInt()));
        }
    }

    /** "permissoes" sao as deste jogador nesta loja; 0 para visitantes. A equipe so vai para quem pode ve-la. */
    public record DadosLoja(UUID id, String nome, String dono, boolean souDono, int permissoes, boolean aberta,
                            boolean donoVisivel, Ramo ramo, List<Funcionario> equipe) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            b.writeUtf(nome);
            b.writeUtf(dono);
            b.writeBoolean(souDono);
            b.writeVarInt(permissoes);
            b.writeBoolean(aberta);
            b.writeBoolean(donoVisivel);
            b.writeEnum(ramo);
            lista(b, equipe, f -> f.escrever(b));
        }

        static DadosLoja ler(RegistryFriendlyByteBuf b) {
            return new DadosLoja(b.readUUID(), b.readUtf(), b.readUtf(), b.readBoolean(), b.readVarInt(),
                    b.readBoolean(), b.readBoolean(), b.readEnum(Ramo.class), lista(b, Funcionario::ler));
        }
    }

    public enum Situacao { ABERTA, FECHADA, SEM_BALCAO, ENCERRANDO, OFERTA }

    /**
     * Aba Minhas Lojas.
     *
     * @param balcaoLivre se este balcao pode receber uma loja do jogador
     */
    public record MinhasLojas(List<LinhaLoja> lojas, int maximo, long custo, int horas, boolean podeCriar,
                              boolean podeTransferir, boolean balcaoLivre) {
        void escrever(RegistryFriendlyByteBuf b) {
            lista(b, lojas, l -> l.escrever(b));
            b.writeVarInt(maximo);
            b.writeLong(custo);
            b.writeVarInt(horas);
            b.writeBoolean(podeCriar);
            b.writeBoolean(podeTransferir);
            b.writeBoolean(balcaoLivre);
        }

        static MinhasLojas ler(RegistryFriendlyByteBuf b) {
            return new MinhasLojas(lista(b, LinhaLoja::ler), b.readVarInt(), b.readLong(), b.readVarInt(),
                    b.readBoolean(), b.readBoolean(), b.readBoolean());
        }
    }

    /**
     * @param falta milissegundos ate a exclusao se completar
     * @param outro para quem a loja foi oferecida ou, em uma OFERTA recebida, quem ofereceu
     */
    public record LinhaLoja(UUID id, String nome, Ramo ramo, Situacao situacao, long falta, int vitrines, int anuncios,
                            int funcionarios, long criadaEm, String outro) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            b.writeUtf(nome);
            b.writeEnum(ramo);
            b.writeEnum(situacao);
            b.writeLong(falta);
            b.writeVarInt(vitrines);
            b.writeVarInt(anuncios);
            b.writeVarInt(funcionarios);
            b.writeLong(criadaEm);
            b.writeUtf(outro);
        }

        static LinhaLoja ler(RegistryFriendlyByteBuf b) {
            return new LinhaLoja(b.readUUID(), b.readUtf(), b.readEnum(Ramo.class), b.readEnum(Situacao.class),
                    b.readLong(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readLong(), b.readUtf());
        }
    }

    public record Funcionario(UUID id, String nome, int permissoes) {
        void escrever(RegistryFriendlyByteBuf b) {
            b.writeUUID(id);
            b.writeUtf(nome);
            b.writeVarInt(permissoes);
        }

        static Funcionario ler(RegistryFriendlyByteBuf b) {
            return new Funcionario(b.readUUID(), b.readUtf(), b.readVarInt());
        }
    }

    public int permissoes() {
        return loja == null ? 0 : loja.permissoes();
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
        b.writeBoolean(loja != null);
        if (loja != null) loja.escrever(b);
        b.writeUtf(filtro);
        b.writeUtf(nomeFiltro);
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
        b.writeVarInt(vitrinesUsadas);
        b.writeVarInt(maxVitrines);
        b.writeBoolean(minhas != null);
        if (minhas != null) minhas.escrever(b);
        b.writeBoolean(resultado.ok());
        b.writeUtf(resultado.chave());
    }

    private static EstadoPayload ler(RegistryFriendlyByteBuf b) {
        return new EstadoPayload(b.readBoolean(), b.readEnum(Aba.class),
                b.readBoolean() ? DadosLoja.ler(b) : null, b.readUtf(), b.readUtf(), b.readLong(), b.readVarInt(),
                lista(b, Linha::ler), b.readVarInt(), b.readVarInt(), lista(b, Linha::ler), lista(b, Linha::ler),
                lista(b, LinhaEstoque::ler), lista(b, Registro::ler),
                new MercadoData.Totais(b.readLong(), b.readLong(), b.readLong()), b.readVarInt(),
                lista(b, LinhaVitrine::ler), b.readVarInt(), b.readVarInt(),
                b.readBoolean() ? MinhasLojas.ler(b) : null,
                new Resultado(b.readBoolean(), b.readUtf()));
    }

    static <T> void lista(RegistryFriendlyByteBuf b, List<T> itens, Consumer<T> escritor) {
        b.writeVarInt(itens.size());
        itens.forEach(escritor);
    }

    static <T> List<T> lista(RegistryFriendlyByteBuf b, Function<RegistryFriendlyByteBuf, T> leitor) {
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
