package br.riyu.pokemarket.config;

import br.riyu.pokemarket.auction.RegrasLeilao;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.shops.Lojas;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Fica em serverconfig/pokemarket-server.toml, dentro da pasta do mundo. */
public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    private static final ModConfigSpec.LongValue SALDO_INICIAL = B
            .comment("PokeCoins que cada jogador recebe na primeira vez que entra")
            .defineInRange("saldoInicial", Regras.PADRAO.saldoInicial(), 0L, 1_000_000_000L);
    private static final ModConfigSpec.IntValue TAXA = B
            .comment("Porcentagem descontada do vendedor em cada venda")
            .defineInRange("taxaVendaPorcento", Regras.PADRAO.taxaPorcento(), 0, 100);
    private static final ModConfigSpec.IntValue MAX_ANUNCIOS = B
            .comment("Maximo de anuncios ativos por jogador")
            .defineInRange("maxAnunciosPorJogador", Regras.PADRAO.maxAnuncios(), 1, 500);
    private static final ModConfigSpec.IntValue MAX_HISTORICO = B
            .comment("Quantas movimentacoes guardar por jogador")
            .defineInRange("maxHistoricoPorJogador", Regras.PADRAO.maxHistorico(), 10, 1000);
    private static final ModConfigSpec.LongValue PRECO_MAXIMO = B
            .comment("Maior preco por unidade")
            .defineInRange("precoMaximo", Regras.PADRAO.precoMaximo(), 1L, 1_000_000_000L);

    private static final ModConfigSpec.IntValue MAX_VITRINES = B
            .comment("Maximo de vitrines registradas por jogador, contando as guardadas")
            .defineInRange("maxVitrinesPorJogador", 10, 0, 200);
    private static final ModConfigSpec.IntValue MAX_LOJAS = B
            .comment("Maximo de lojas por jogador")
            .defineInRange("maxLojasPorJogador", Lojas.Limites.PADRAO.maxLojas(), 0, 100);
    private static final ModConfigSpec.LongValue CUSTO_LOJA = B
            .comment("PokeCoins cobrados para criar uma loja; 0 e gratuito")
            .defineInRange("custoCriarLoja", Lojas.Limites.PADRAO.custo(), 0L, 1_000_000_000L);
    private static final ModConfigSpec.IntValue HORAS_EXCLUSAO = B
            .comment("Horas reais em que o dono ainda pode desistir de excluir a loja; 0 exclui em poucos segundos")
            .defineInRange("horasParaExcluirLoja", Lojas.Limites.PADRAO.horas(), 0, 720);
    private static final ModConfigSpec.BooleanValue CRIAR_LOJAS = B
            .comment("Deixar os jogadores criarem lojas; admins no criativo sempre podem")
            .define("jogadoresCriamLojas", true);
    private static final ModConfigSpec.BooleanValue TRANSFERIR_LOJAS = B
            .comment("Deixar o dono passar a loja para outro jogador")
            .define("permitirTransferirLoja", true);
    private static final ModConfigSpec.BooleanValue PERMITIR_PNG = B
            .comment("Deixar os jogadores enviarem imagens PNG para o brasao da loja")
            .define("permitirPngNoBrasao", true);

    private static final ModConfigSpec.IntValue TAXA_LEILAO = B
            .comment("Leiloes: porcentagem descontada do vendedor")
            .defineInRange("leilaoTaxaPorcento", RegrasLeilao.PADRAO.taxaPorcento(), 0, 100);
    private static final ModConfigSpec.IntValue LANCE_MINIMO = B
            .comment("Leiloes: quantos por cento cada lance precisa passar do anterior")
            .defineInRange("leilaoLanceMinimoPorcento", RegrasLeilao.PADRAO.minimoPorcento(), 0, 100);
    private static final ModConfigSpec.IntValue EXTENSAO = B
            .comment("Leiloes: segundos somados quando ha lance no ultimo minuto; 0 desliga")
            .defineInRange("leilaoExtensaoSegundos", (int) (RegrasLeilao.PADRAO.extensaoMs() / 1000), 0, 3600);
    private static final ModConfigSpec.ConfigValue<List<? extends Integer>> HORAS_LEILAO = B
            .comment("Leiloes: duracoes permitidas, em horas")
            .defineList("leilaoHoras", RegrasLeilao.PADRAO.horas(), () -> 1,
                    h -> h instanceof Integer i && i >= 1 && i <= 720);
    private static final ModConfigSpec.BooleanValue LEILAO_ITENS = B
            .comment("Leiloes: permitir itens").define("leilaoDeItens", true);
    private static final ModConfigSpec.BooleanValue LEILAO_POKEMON = B
            .comment("Leiloes: permitir Pokemon").define("leilaoDePokemon", true);
    private static final ModConfigSpec.BooleanValue LEILAO_IMEDIATO = B
            .comment("Leiloes: permitir compra imediata").define("leilaoCompraImediata", true);
    private static final ModConfigSpec.IntValue MAX_LEILOES = B
            .comment("Leiloes: maximo ativo por jogador, somando todas as lojas dele")
            .defineInRange("leilaoMaximoPorJogador", RegrasLeilao.PADRAO.maxPorJogador(), 0, 200);
    private static final ModConfigSpec.IntValue HISTORICO_LEILAO = B
            .comment("Leiloes: quantos encerrados guardar no historico do servidor")
            .defineInRange("leilaoHistorico", RegrasLeilao.PADRAO.maxHistorico(), 10, 5000);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> ROTULOS_RAROS = B
            .comment("Filtro Raro: categorias de especie do Cobblemon que contam como raras")
            .defineList("pokemonRaroCategorias", FiltroProduto.Raridade.PADRAO.rotulos(), () -> "",
                    r -> r instanceof String);
    private static final ModConfigSpec.IntValue CAPTURA_RARA = B
            .comment("Filtro Raro: tambem conta como rara a especie com taxa de captura ate este numero; 0 desliga")
            .defineInRange("pokemonRaroCaptura", FiltroProduto.Raridade.PADRAO.captura(), 0, 255);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}

    public static int maxVitrines() {
        return MAX_VITRINES.get();
    }

    public static RegrasLeilao regrasLeilao() {
        return new RegrasLeilao(TAXA_LEILAO.get(), LANCE_MINIMO.get(), EXTENSAO.get() * 1000L, LEILAO_ITENS.get(),
                LEILAO_POKEMON.get(), LEILAO_IMEDIATO.get(), MAX_LEILOES.get(), List.copyOf(HORAS_LEILAO.get()),
                HISTORICO_LEILAO.get());
    }

    public static FiltroProduto.Raridade raridade() {
        return new FiltroProduto.Raridade(List.copyOf(ROTULOS_RAROS.get()), CAPTURA_RARA.get());
    }

    public static Lojas.Limites limites() {
        return new Lojas.Limites(CRIAR_LOJAS.get(), TRANSFERIR_LOJAS.get(), MAX_LOJAS.get(), CUSTO_LOJA.get(),
                HORAS_EXCLUSAO.get(), MAX_VITRINES.get());
    }

    public static boolean permitirPng() {
        return PERMITIR_PNG.get();
    }

    public static Regras regras() {
        return new Regras(SALDO_INICIAL.get(), TAXA.get(), MAX_ANUNCIOS.get(), MAX_HISTORICO.get(),
                PRECO_MAXIMO.get());
    }
}
