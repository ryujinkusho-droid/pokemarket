package br.riyu.pokemarket.config;

import br.riyu.pokemarket.shops.Lojas;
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

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}

    public static int maxVitrines() {
        return MAX_VITRINES.get();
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
