package br.riyu.pokemarket.teste;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.auction.LeilaoEncerrado;
import br.riyu.pokemarket.auction.Leiloes;
import br.riyu.pokemarket.auction.RegrasLeilao;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.network.LeilaoPayloads;
import br.riyu.pokemarket.network.SessoesLeilao;
import br.riyu.pokemarket.pokemonmarket.FichaPokemon;
import br.riyu.pokemarket.pokemonmarket.TipoPokemon;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.economy.Transferencias;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.registry.Registros;
import br.riyu.pokemarket.storage.Armazem;
import br.riyu.pokemarket.transactions.Resultado;
import br.riyu.pokemarket.shops.Comerciante;
import br.riyu.pokemarket.shops.Contratacao;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.registry.BlocoQuadro;
import br.riyu.pokemarket.registry.BlocoVitrine;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.Equipe;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Lojas;
import br.riyu.pokemarket.shops.Ramo;
import br.riyu.pokemarket.shops.Permissao;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.shops.Vitrine;
import br.riyu.pokemarket.shops.Vitrines;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Rodam em um servidor de verdade com "gradle runGameTestServer". Nao rodam no jogo normal. */
@GameTestHolder(PokeMarket.ID)
@PrefixGameTestTemplate(false)
public class TestesMercado {
    private static final Regras R = Regras.PADRAO;
    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BETO = new UUID(2, 2);

    private static MercadoData novo() {
        MercadoData d = new MercadoData();
        d.conhecer(ANA, "Ana", R);
        d.conhecer(BETO, "Beto", R);
        return d;
    }

    /** Reabre a loja sem balcao da pessoa ou cria outra, sem limite de quantidade. */
    private static Loja abrir(MercadoData d, UUID quem, String dimensao, BlockPos pos) {
        Loja l = Lojas.balcaoColocado(d, quem, dimensao, pos);
        if (l != null) return l;
        String nome = "Loja " + d.nome(quem) + " " + (d.lojasDe(quem).size() + 1);
        Lojas.criar(d, R, new Lojas.Limites(true, true, 99, 0, 24, 10), false, quem, nome, Ramo.GERAL, "guilda",
                dimensao, pos);
        return d.lojaChamada(nome);
    }

    /** A primeira loja da pessoa, criada na hora se ainda nao existir. */
    private static Loja lojaDe(MercadoData d, UUID quem) {
        return d.lojasDe(quem).isEmpty() ? abrir(d, quem, "minecraft:overworld",
                new BlockPos((int) quem.getMostSignificantBits() * 100, 64, 0)) : d.lojasDe(quem).get(0);
    }

    private static UUID idLoja(MercadoData d, UUID quem) {
        return lojaDe(d, quem).id();
    }

    private static AnuncioItem anunciar(GameTestHelper t, MercadoData d, ItemStack item, int n, long preco) {
        d.estoque(idLoja(d, ANA)).setItem(0, item);
        Resultado r = MercadoItens.anunciar(d, R, lojaDe(d, ANA), 0, MercadoItens.idDe(item), n, preco);
        t.assertTrue(r.ok(), "anunciar: " + r.chave());
        return d.anuncios().iterator().next();
    }

    private static int entregue(MercadoData d, UUID quem) {
        return d.entregas(quem).stream().mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "vazio")
    public static void compraCobraTaxaEEntrega(GameTestHelper t) {
        MercadoData d = novo();
        AnuncioItem a = anunciar(t, d, new ItemStack(Items.BREAD, 10), 10, 20);
        t.assertTrue(d.estoque(idLoja(d, ANA)).isEmpty(), "os itens anunciados precisam sair do estoque");
        t.assertTrue(MercadoItens.comprar(d, R, BETO, a.id(), 5, 20).ok(), "compra recusada");
        t.assertTrue(d.carteiras().saldo(BETO) == 400, "saldo do comprador");
        t.assertTrue(d.carteiras().saldo(ANA) == 595, "vendedor recebe 100 menos 5% de taxa");
        t.assertTrue(entregue(d, BETO) == 5 && d.anuncio(a.id()).quantidade() == 5, "quantidades");
        t.assertTrue(d.totais(idLoja(d, ANA)).faturamento() == 100 && d.totais(idLoja(d, ANA)).taxas() == 5, "livro-caixa");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void comprasInvalidasNaoMudamNada(GameTestHelper t) {
        MercadoData d = novo();
        AnuncioItem a = anunciar(t, d, new ItemStack(Items.BREAD, 10), 10, 60);
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 10, 60).ok(), "sem saldo");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 1, 59).ok(), "preco diferente do visto");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 11, 60).ok(), "mais que o estoque");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 0, 60).ok(), "quantidade zero");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), -5, 60).ok(), "quantidade negativa");
        t.assertTrue(!MercadoItens.comprar(d, R, ANA, a.id(), 1, 60).ok(), "comprar de si mesmo");
        t.assertTrue(!MercadoItens.cancelar(d, lojaDe(d, BETO), a.id()).ok(), "cancelar anuncio dos outros");
        t.assertTrue(d.carteiras().saldo(ANA) == 500 && d.carteiras().saldo(BETO) == 500, "saldos mudaram");
        t.assertTrue(entregue(d, BETO) == 0 && d.anuncio(a.id()).quantidade() == 10, "itens mudaram");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void transferenciaValidaValores(GameTestHelper t) {
        MercadoData d = novo();
        t.assertTrue(Transferencias.enviar(d, R, ANA, "beto", 200).ok(), "transferencia recusada");
        t.assertTrue(!Transferencias.enviar(d, R, ANA, "Beto", 301).ok(), "sem saldo");
        t.assertTrue(!Transferencias.enviar(d, R, ANA, "Beto", -50).ok(), "valor negativo");
        t.assertTrue(!Transferencias.enviar(d, R, ANA, "Ana", 10).ok(), "para si mesmo");
        t.assertTrue(d.carteiras().saldo(ANA) == 300 && d.carteiras().saldo(BETO) == 700, "saldos");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void salvarECarregarMantemTudo(GameTestHelper t) {
        MercadoData d = novo();
        ItemStack espada = new ItemStack(Items.DIAMOND_SWORD);
        espada.set(DataComponents.CUSTOM_NAME, Component.literal("Obra-prima"));
        AnuncioItem a = anunciar(t, d, espada, 1, 77);
        d.estoque(idLoja(d, ANA)).setItem(3, new ItemStack(Items.WHEAT, 32));
        d.entregar(BETO, new ItemStack(Items.EMERALD), 130);
        Transferencias.enviar(d, R, ANA, "Beto", 50);

        HolderLookup.Provider registros = t.getLevel().registryAccess();
        MercadoData v = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        AnuncioItem b = v.anuncio(a.id());
        t.assertTrue(b != null && ItemStack.matches(b.modelo(), a.modelo()) && b.precoUnitario() == 77, "anuncio");
        t.assertTrue(v.carteiras().saldo(ANA) == 450 && v.carteiras().saldo(BETO) == 550, "saldos");
        t.assertTrue(v.estoque(idLoja(v, ANA)).getItem(3).getCount() == 32, "estoque");
        t.assertTrue(entregue(v, BETO) == 130, "entregas");
        t.assertTrue(v.historico(ANA).equals(d.historico(ANA)) && v.historico(ANA).size() == 1
                && v.loja(idLoja(d, ANA)).equals(lojaDe(d, ANA)) && v.nome(BETO).equals("Beto"), "historico");
        t.succeed();
    }

    private static final RegrasLeilao RL = RegrasLeilao.PADRAO;
    private static final UUID CAIO = new UUID(3, 3);
    private static final long HORA = 3_600_000L;

    private static MercadoData comCaio() {
        MercadoData d = novo();
        d.conhecer(CAIO, "Caio", R);
        d.estoque(idLoja(d, ANA)).setItem(0, new ItemStack(Items.BREAD, 20));
        return d;
    }

    /** Leilao de 5 paes da Ana, de 1 hora a partir do tempo zero. */
    private static UUID leiloar(GameTestHelper t, MercadoData d, long inicial, long imediato) {
        Resultado r = Leiloes.criarItem(d, RL, lojaDe(d, ANA), 0, "minecraft:bread", 5, inicial, imediato, 1, 0);
        t.assertTrue(r.ok(), "criar leilao: " + r.chave());
        return d.leiloes().stream().reduce((a, b) -> b).orElseThrow().id();
    }

    private static Resultado lance(MercadoData d, UUID quem, UUID id, long valor, long agora) {
        return Leiloes.lance(d, RL, R, quem, id, valor, agora);
    }

    /** Carteiras mais lances reservados mais taxas cobradas. */
    private static long dinheiroTotal(MercadoData d) {
        long total = 0;
        for (long s : d.carteiras().todos().values()) total += s;
        for (Leilao l : d.leiloes()) total += l.lance();
        for (LeilaoEncerrado e : d.leiloesEncerrados()) total += e.taxa();
        return total;
    }

    @GameTest(template = "vazio")
    public static void leilaoCriacaoReservaOProduto(GameTestHelper t) {
        MercadoData d = comCaio();
        Loja l = lojaDe(d, ANA);
        t.assertTrue(!Leiloes.criarItem(d, RL, l, 0, "minecraft:bread", 5, 0, 0, 1, 0).ok(), "inicial zero");
        t.assertTrue(!Leiloes.criarItem(d, RL, l, 0, "minecraft:bread", 5, 100, 100, 1, 0).ok(), "imediato igual ao inicial");
        t.assertTrue(!Leiloes.criarItem(d, RL, l, 0, "minecraft:bread", 5, 100, 0, 2, 0).ok(), "duracao fora da lista");
        t.assertTrue(!Leiloes.criarItem(d, RL, l, 0, "minecraft:bread", 21, 100, 0, 1, 0).ok(), "mais que o estoque");
        t.assertTrue(!Leiloes.criarItem(d, RL, l, 0, "minecraft:apple", 1, 100, 0, 1, 0).ok(), "outro item");
        t.assertTrue(d.leiloes().isEmpty() && d.estoque(l.id()).getItem(0).getCount() == 20, "nada mudou");
        UUID id = leiloar(t, d, 100, 300);
        t.assertTrue(d.estoque(l.id()).getItem(0).getCount() == 15 && d.leilao(id).fim() == HORA, "produto reservado");
        t.assertTrue(!MercadoItens.anunciar(d, R, l, 0, "minecraft:bread", 16, 1).ok(), "nao vende o que esta no leilao");
        t.assertTrue(!lance(d, ANA, id, 100, 1).ok(), "o vendedor nao da lance");
        t.assertTrue(!Leiloes.comprar(d, RL, R, ANA, id, 300, 1).ok(), "nem compra");
        t.assertTrue(!Leiloes.cancelar(d, RL, R, lojaDe(d, BETO), id, false, 1).ok(), "outra loja nao cancela");
        t.assertTrue(Leiloes.cancelar(d, RL, R, l, id, false, 1).ok() && d.estoque(l.id()).getItem(0).getCount() == 20,
                "cancelar sem lances devolve ao estoque");
        t.assertTrue(!Leiloes.cancelar(d, RL, R, l, id, false, 1).ok() && dinheiroTotal(d) == 1500, "uma vez so");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void leilaoLancesReservamEDevolvem(GameTestHelper t) {
        MercadoData d = comCaio();
        UUID id = leiloar(t, d, 100, 0);
        t.assertTrue(!lance(d, BETO, id, 99, 1).ok() && !lance(d, BETO, id, 501, 1).ok(), "abaixo do inicial e sem saldo");
        t.assertTrue(lance(d, BETO, id, 100, 1).ok() && d.carteiras().saldo(BETO) == 400, "reserva");
        t.assertTrue(!Transferencias.enviar(d, R, BETO, "Ana", 401).ok(), "o reservado nao pode ser gasto");
        t.assertTrue(!lance(d, BETO, id, 200, 1).ok(), "nao cobre o proprio lance");
        t.assertTrue(d.leilao(id).minimo(5) == 105 && !lance(d, CAIO, id, 104, 2).ok(), "minimo de 5%");
        t.assertTrue(lance(d, CAIO, id, 120, 2).ok(), "cobrir");
        t.assertTrue(d.carteiras().saldo(BETO) == 500 && d.carteiras().saldo(CAIO) == 380, "devolucao integral");
        t.assertTrue(!lance(d, BETO, id, 120, 2).ok(), "quem chega depois com o mesmo valor perde");
        t.assertTrue(!Leiloes.cancelar(d, RL, R, lojaDe(d, ANA), id, false, 3).ok(), "com lance nao cancela");
        t.assertTrue(!Lojas.pedirExclusao(d, lojaDe(d, ANA), lojaDe(d, ANA).nome(), 1).ok(), "nem exclui a loja");
        t.assertTrue(dinheiroTotal(d) == 1500, "dinheiro total");
        Leilao x = d.leilao(id);
        t.assertTrue(new Leilao(x.produto(), 0, 0, 1, 0, 103, BETO, 1, x.participantes()).minimo(5) == 109, "103 vira 109");
        t.assertTrue(Leiloes.cancelar(d, RL, R, null, id, true, 3).ok() && d.carteiras().saldo(CAIO) == 500,
                "o admin cancela e devolve");
        t.assertTrue(d.leiloesEncerrados().iterator().next().motivo() == LeilaoEncerrado.Motivo.CANCELADO_ADMIN, "motivo");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void leilaoTempoEstendeEEncerraOffline(GameTestHelper t) {
        MercadoData d = comCaio();
        UUID id = leiloar(t, d, 100, 0);
        UUID vazio = leiloar(t, d, 50, 0);
        t.assertTrue(lance(d, BETO, id, 100, HORA - 60_001).ok() && d.leilao(id).fim() == HORA, "antes do ultimo minuto");
        t.assertTrue(lance(d, CAIO, id, 105, HORA - 1).ok() && d.leilao(id).fim() == HORA + 60_000
                && d.leilao(id).extensoes() == 1, "no ultimo instante ganha 1 minuto");
        t.assertTrue(lance(d, BETO, id, 200, HORA + 59_999).ok() && d.leilao(id).fim() == HORA + 120_000, "de novo");
        t.assertTrue(!lance(d, CAIO, id, 400, HORA + 120_000).ok(), "depois do fim nao vale");
        t.assertTrue(Leiloes.encerrarVencidos(d, RL, R, HORA + 119_999).size() == 1 && d.leilao(vazio) == null, "so o sem lances");
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(d.carteiras().saldo(BETO) == 300 && d.leilao(id).lance() == 200 && BETO.equals(d.leilao(id).lider())
                && d.leilao(id).participantes().size() == 2 && d.leilao(id).extensoes() == 2, "tudo persiste");
        // O servidor ficou desligado por dias.
        t.assertTrue(Leiloes.encerrarVencidos(d, RL, R, 99 * HORA).size() == 1, "encerra ao voltar");
        for (int i = 0; i < 2; i++) {
            t.assertTrue(Leiloes.encerrarVencidos(d, RL, R, 100 * HORA).isEmpty(), "uma vez so");
            t.assertTrue(entregue(d, BETO) == 5 && entregue(d, CAIO) == 0, "entrega na caixa");
            t.assertTrue(d.carteiras().saldo(ANA) == 690 && d.carteiras().saldo(BETO) == 300
                    && d.carteiras().saldo(CAIO) == 500 && dinheiroTotal(d) == 1500, "200 menos 5%");
            t.assertTrue(d.estoque(idLoja(d, ANA)).getItem(0).getCount() == 15, "o sem lances voltou ao estoque");
            t.assertTrue(d.leiloesEncerrados().size() == 2 && d.totais(idLoja(d, ANA)).vendas() == 1, "historico");
            d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        }
        long venci = d.leiloesEncerrados().stream().filter(e -> SessoesLeilao.mostra(e, LeilaoPayloads.Passado.VENCI, BETO)).count();
        long perdi = d.leiloesEncerrados().stream().filter(e -> SessoesLeilao.mostra(e, LeilaoPayloads.Passado.MEUS_LANCES, CAIO)
                && !SessoesLeilao.mostra(e, LeilaoPayloads.Passado.VENCI, CAIO)).count();
        long sem = d.leiloesEncerrados().stream().filter(e -> SessoesLeilao.mostra(e, LeilaoPayloads.Passado.SEM_VENCEDOR, ANA)).count();
        t.assertTrue(venci == 1 && perdi == 1 && sem == 1, "filtros do historico");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void leilaoCompraImediata(GameTestHelper t) {
        MercadoData d = comCaio();
        UUID id = leiloar(t, d, 100, 400);
        t.assertTrue(!lance(d, BETO, id, 400, 1).ok(), "lance nao passa do imediato");
        t.assertTrue(lance(d, BETO, id, 300, 1).ok(), "lance");
        t.assertTrue(!Leiloes.comprar(d, RL, R, CAIO, id, 399, 2).ok(), "preco diferente do visto");
        t.assertTrue(Leiloes.comprar(d, RL, R, CAIO, id, 400, 2).ok(), "comprar");
        t.assertTrue(!Leiloes.comprar(d, RL, R, BETO, id, 400, 2).ok(), "o segundo nao compra");
        t.assertTrue(d.carteiras().saldo(BETO) == 500 && d.carteiras().saldo(CAIO) == 100
                && d.carteiras().saldo(ANA) == 880 && dinheiroTotal(d) == 1500, "contas");
        t.assertTrue(entregue(d, CAIO) == 5 && entregue(d, BETO) == 0 && d.leiloes().isEmpty(), "uma entrega");
        UUID outro = leiloar(t, d, 100, 450);
        t.assertTrue(lance(d, BETO, outro, 300, 3).ok() && Leiloes.comprar(d, RL, R, BETO, outro, 450, 3).ok()
                && d.carteiras().saldo(BETO) == 50, "o lider paga so a diferenca");
        t.succeed();
    }

    /** Sem o Cobblemon no teste, a retirada do time nao roda aqui; o resto do caminho e o mesmo. */
    @GameTest(template = "vazio")
    public static void leilaoDePokemonEFiltros(GameTestHelper t) {
        MercadoData d = comCaio();
        CompoundTag bicho = new CompoundTag();
        bicho.putString("Teste", "dragonite");
        FichaPokemon f = new FichaPokemon(55, true, "dragon", "flying", List.of("gen1"), 45,
                List.of(25, 9, 28, 11, 9, 16, 0, 0, 0, 0, 0, 0, 200, 150, 140, 130, 120, 110));
        AnuncioItem p = AnuncioItem.pokemon(ANA, idLoja(d, ANA), new ItemStack(Items.PAPER), bicho, "Dragonite", f, 200);
        Leiloes.publicar(d, p, 0, 1, 0);
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        AnuncioItem lido = d.leilao(p.id()).produto();
        t.assertTrue(f.equals(lido.ficha()) && bicho.equals(lido.pokemon()), "Pokemon persiste, com os numeros do grafico");
        t.assertTrue(!new FichaPokemon(5, false, "fire", "", List.of(), 45).completa() && f.completa()
                && FichaPokemon.DESCONHECIDA.completa(), "ficha antiga e refeita; ilegivel nao tenta de novo");
        FiltroProduto.Raridade padrao = FiltroProduto.Raridade.PADRAO;
        FiltroProduto.Raridade larga = new FiltroProduto.Raridade(List.of(), 45);
        int dragao = TipoPokemon.DRAGON.bit();
        int voador = TipoPokemon.FLYING.bit();
        int fogo = TipoPokemon.FIRE.bit();
        FiltroProduto.Mostrar tudo = FiltroProduto.Mostrar.TUDO;
        FiltroProduto.Especial todos = FiltroProduto.Especial.TODOS;
        t.assertTrue(new FiltroProduto(tudo, 50, 60, dragao | fogo, 100, 300, FiltroProduto.Especial.SHINY)
                .aceita(lido, 200, padrao), "tudo junto");
        t.assertTrue(new FiltroProduto(tudo, 0, 0, voador, 0, 0, todos).aceita(lido, 200, padrao), "tipo secundario");
        t.assertTrue(!new FiltroProduto(tudo, 0, 0, fogo, 0, 0, todos).aceita(lido, 200, padrao), "outro tipo");
        t.assertTrue(!new FiltroProduto(tudo, 56, 0, 0, 0, 0, todos).aceita(lido, 200, padrao)
                && !new FiltroProduto(tudo, 0, 54, 0, 0, 0, todos).aceita(lido, 200, padrao), "nivel");
        t.assertTrue(!new FiltroProduto(tudo, 0, 0, 0, 201, 0, todos).aceita(lido, 200, padrao)
                && !new FiltroProduto(tudo, 0, 0, 0, 0, 199, todos).aceita(lido, 200, padrao), "preco");
        FiltroProduto raro = new FiltroProduto(tudo, 0, 0, 0, 0, 0, FiltroProduto.Especial.RARO);
        t.assertTrue(!raro.aceita(lido, 200, padrao) && raro.aceita(lido, 200, larga), "raro segue a configuracao");
        AnuncioItem pao = AnuncioItem.item(ANA, null, new ItemStack(Items.BREAD), 1, 200);
        t.assertTrue(FiltroProduto.NENHUM.aceita(pao, 200, padrao)
                && !new FiltroProduto(tudo, 1, 0, 0, 0, 0, todos).aceita(pao, 200, padrao), "item nao tem nivel");
        t.assertTrue(lance(d, BETO, p.id(), 200, 1).ok(), "lance no Pokemon");
        Leiloes.encerrarVencidos(d, RL, R, 2 * HORA);
        t.assertTrue(d.pokemons(BETO).size() == 1 && d.pokemons(ANA).isEmpty() && entregue(d, BETO) == 0
                && d.pokemons(BETO).get(0).dados().equals(bicho), "o vencedor recebe o Pokemon, e nao a imagem");
        Leiloes.publicar(d, AnuncioItem.pokemon(ANA, idLoja(d, ANA), new ItemStack(Items.PAPER), bicho, "Dragonite", f, 9), 0, 1, 0);
        Leiloes.encerrarVencidos(d, RL, R, 2 * HORA);
        t.assertTrue(d.pokemons(ANA).size() == 1, "sem lances volta para a dona");
        t.succeed();
    }

    /** Disputa ao acaso, com salvamento no meio: dinheiro e paes nunca mudam de total. */
    @GameTest(template = "vazio")
    public static void leilaoNadaSomeNemDuplica(GameTestHelper t) {
        MercadoData d = comCaio();
        for (UUID g : List.of(ANA, BETO, CAIO)) d.carteiras().definir(g, 100_000);
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        RegrasLeilao r = new RegrasLeilao(5, 5, 60_000, true, true, true, 10, List.of(1, 6, 12, 24), 100_000);
        ItemStack pao = new ItemStack(Items.BREAD);
        UUID loja = idLoja(d, ANA);
        Random acaso = new Random(7);
        long agora = 0;
        int vendas = 0;
        for (int i = 0; i < 4000; i++) {
            agora += acaso.nextInt(600_000);
            UUID eu = List.of(ANA, BETO, CAIO).get(acaso.nextInt(3));
            List<Leilao> todos = List.copyOf(d.leiloes());
            Leilao l = todos.isEmpty() ? null : todos.get(acaso.nextInt(todos.size()));
            switch (acaso.nextInt(6)) {
                case 0 -> Leiloes.criarItem(d, r, d.loja(loja), 0, "minecraft:bread", 1 + acaso.nextInt(4),
                        1 + acaso.nextInt(50), acaso.nextBoolean() ? 0 : 100, 1, agora);
                case 1, 2 -> { if (l != null) Leiloes.lance(d, r, R, eu, l.id(), l.minimo(5) + acaso.nextInt(5) - 1, agora); }
                case 3 -> { if (l != null) Leiloes.comprar(d, r, R, eu, l.id(), l.imediato(), agora); }
                case 4 -> { if (l != null) Leiloes.cancelar(d, r, R, d.loja(loja), l.id(), acaso.nextInt(9) == 0, agora); }
                default -> vendas += Leiloes.encerrarVencidos(d, r, R, agora).size();
            }
            if (i % 500 == 0) d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
            // O que foi comprado volta ao estoque, para o teste nao ficar sem paes.
            for (UUID g : List.of(ANA, BETO, CAIO)) {
                int n = entregue(d, g);
                d.entregas(g).clear();
                d.entregar(ANA, pao, Armazem.guardar(d.estoque(loja), pao, n));
            }
            int paes = Armazem.contar(d.estoque(loja), pao) + entregue(d, ANA);
            for (Leilao x : d.leiloes()) paes += x.produto().quantidade();
            t.assertTrue(paes == 20, "paes: " + paes + " na operacao " + i);
            t.assertTrue(dinheiroTotal(d) == 300_000, "dinheiro: " + dinheiroTotal(d) + " na operacao " + i);
        }
        t.assertTrue(vendas > 20, "o teste quase nao encerrou leiloes");
        t.succeed();
    }

    /** Cada loja tem o proprio estoque, catalogo e livro, mesmo sendo do mesmo dono. */
    @GameTest(template = "vazio")
    public static void lojasDoMesmoDonoSaoSeparadas(GameTestHelper t) {
        MercadoData d = novo();
        Loja a = abrir(d, ANA, "minecraft:overworld", new BlockPos(0, 64, 0));
        Loja b = abrir(d, ANA, "minecraft:overworld", new BlockPos(9, 64, 0));
        t.assertTrue(!a.id().equals(b.id()) && !a.nome().equals(b.nome()), "duas lojas");
        d.estoque(a.id()).setItem(0, new ItemStack(Items.BREAD, 10));
        t.assertTrue(!MercadoItens.anunciar(d, R, b, 0, "minecraft:bread", 5, 20).ok(), "estoque de outra loja");
        t.assertTrue(MercadoItens.anunciar(d, R, a, 0, "minecraft:bread", 5, 20).ok(), "anunciar");
        UUID id = d.anuncios().iterator().next().id();
        t.assertTrue(!MercadoItens.cancelar(d, b, id).ok() && !MercadoItens.mudarPreco(d, R, b, id, 1).ok(),
                "uma loja nao mexe no anuncio da outra");
        t.assertTrue(MercadoItens.mudarPreco(d, R, a, id, 30).ok(), "mudar preco");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, id, 1, 20).ok(), "o preco antigo nao vale mais");
        d.salvarLoja(a.comAberta(false));
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, id, 1, 30).ok(), "loja fechada nao vende");
        d.salvarLoja(a);
        t.assertTrue(MercadoItens.comprar(d, R, BETO, id, 1, 30).ok(), "compra");
        t.assertTrue(d.totais(a.id()).vendas() == 1 && d.totais(b.id()).vendas() == 0 && d.vendas(a.id()).size() == 1
                && d.vendas(b.id()).isEmpty() && d.historico(ANA).isEmpty(), "a venda fica no livro da loja certa");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void criarLojaValidaTudo(GameTestHelper t) {
        MercadoData d = novo();
        Lojas.Limites pago = new Lojas.Limites(true, true, 3, 200, 24, 10);
        for (String ruim : new String[] {"", "  ", "ab", "x".repeat(33), "Loja\u00a7cVermelha", "<b>oi</b>"}) {
            t.assertTrue(!Lojas.criar(d, R, pago, false, ANA, ruim, Ramo.GERAL, "guilda", "", null).ok(), "nome: " + ruim);
        }
        t.assertTrue(d.carteiras().saldo(ANA) == 500 && d.lojas().isEmpty(), "nome ruim nao cobra nem cria");
        t.assertTrue(Lojas.criar(d, R, pago, false, ANA, " Mercado   Medieval ", Ramo.COMIDA, "coroa", "", null).ok(), "criar");
        Loja l = d.lojaChamada("MERCADO MEDIEVAL");
        t.assertTrue(l != null && l.nome().equals("Mercado Medieval") && l.dono().equals(ANA) && l.ramo() == Ramo.COMIDA
                && l.brasao().equals("coroa") && l.criadaEm() > 0, "dados da loja");
        t.assertTrue(d.estoque(l.id()).isEmpty() && d.anuncios().isEmpty() && d.carteiras().saldo(ANA) == 300, "nasce vazia");
        t.assertTrue(!Lojas.criar(d, R, pago, false, BETO, "mercado medieval", Ramo.GERAL, "guilda", "", null).ok(), "repetido");
        t.assertTrue(Lojas.criar(d, R, pago, false, ANA, "Segunda", Ramo.GERAL, "guilda", "", null).ok(), "segunda");
        t.assertTrue(!Lojas.criar(d, R, pago, false, ANA, "Terceira", Ramo.GERAL, "guilda", "", null).ok(), "sem saldo");
        Lojas.Limites gratis = Lojas.Limites.PADRAO;
        t.assertTrue(Lojas.criar(d, R, gratis, false, ANA, "Terceira", Ramo.GERAL, "guilda", "", null).ok(), "terceira");
        t.assertTrue(!Lojas.criar(d, R, gratis, false, ANA, "Quarta", Ramo.GERAL, "guilda", "", null).ok(), "limite de 3");
        Lojas.Limites fechado = new Lojas.Limites(false, true, 3, 0, 24, 10);
        t.assertTrue(!Lojas.criar(d, R, fechado, false, BETO, "Do Beto", Ramo.GERAL, "guilda", "", null).ok()
                && Lojas.criar(d, R, fechado, true, BETO, "Do Beto", Ramo.GERAL, "guilda", "", null).ok(), "so admin cria");
        t.assertTrue(d.lojasDe(ANA).size() == 3 && d.carteiras().saldo(ANA) == 100, "contas finais");
        t.succeed();
    }

    /** Excluir devolve cada item e cada Pokemon uma vez so, mesmo salvando no meio, e so depois do prazo. */
    @GameTest(template = "vazio")
    public static void excluirLojaDevolveTudo(GameTestHelper t) {
        MercadoData d = novo();
        ImagensData im = new ImagensData();
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        String dim = "minecraft:overworld";
        BlockPos balcao = new BlockPos(0, 64, 0);
        Loja l = abrir(d, ANA, dim, balcao);
        Loja outra = abrir(d, ANA, dim, balcao.east(500));
        for (Loja x : List.of(l, outra)) {
            d.salvarLoja(x.comFuncionario(BETO, Permissao.ESTOQUE.bit()));
            d.estoque(x.id()).setItem(5, new ItemStack(Items.BREAD, 40));
        }
        t.assertTrue(MercadoItens.anunciar(d, R, l, 5, "minecraft:bread", 15, 10).ok(), "anunciar");
        UUID pao = d.anuncios().iterator().next().id();
        CompoundTag bicho = new CompoundTag();
        bicho.putString("Teste", "eevee");
        AnuncioItem mon = AnuncioItem.pokemon(ANA, l.id(), new ItemStack(Items.PAPER), bicho, "Eevee", null, 50);
        d.salvarAnuncio(mon);
        t.assertTrue(MercadoItens.comprar(d, R, BETO, pao, 5, 10).ok(), "venda antes de excluir");
        Vitrine fica = Vitrines.colocar(d, ANA, dim, balcao.east(1), 10);
        Vitrine guardada = Vitrines.colocar(d, ANA, dim, balcao.east(2), 10);
        Vitrines.aplicar(d, fica, "Paes", true, produtos(mon.id(), pao));
        Vitrines.guardar(d, guardada.id(), dim, balcao.east(2));

        t.assertTrue(!Lojas.pedirExclusao(d, d.loja(l.id()), "outro nome", 1000).ok(), "precisa digitar o nome certo");
        t.assertTrue(Lojas.pedirExclusao(d, d.loja(l.id()), l.nome().toUpperCase(), 1000).ok(), "pedir");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, pao, 1, 10).ok(), "nao vende durante o prazo");
        t.assertTrue(Lojas.encerrarVencidas(d, im, 999).isEmpty(), "antes do prazo");
        t.assertTrue(Lojas.cancelarExclusao(d, d.loja(l.id())).ok() && MercadoItens.comprar(d, R, BETO, pao, 1, 10).ok(),
                "desistir volta ao normal");
        Lojas.pedirExclusao(d, d.loja(l.id()), l.nome(), 1000);
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(Lojas.encerrarVencidas(d, im, 1000).size() == 1, "o prazo continua depois de reiniciar");
        for (int i = 0; i < 2; i++) {
            t.assertTrue(entregue(d, ANA) == 34 && d.pokemons(ANA).size() == 1 && entregue(d, BETO) == 6,
                    "devolucao: " + entregue(d, ANA));
            t.assertTrue(d.loja(l.id()) == null && d.anuncios().isEmpty() && d.lojaChamada(l.nome()) == null, "acabou");
            t.assertTrue(d.encerradas().size() == 1 && d.totais(l.id()).vendas() == 2 && d.vendas(l.id()).size() == 2,
                    "o historico fica");
            t.assertTrue(d.vitrinesDe(ANA).size() == 1 && d.vitrine(fica.id()).loja() == null
                    && d.vitrine(fica.id()).produtos().equals(Vitrine.SEM_PRODUTOS), "vitrines soltas");
            t.assertTrue(ANA.equals(d.donoDoBalcao(dim, balcao)), "o balcao fica livre para o dono");
            t.assertTrue(d.loja(outra.id()).permissoes(BETO) == Permissao.ESTOQUE.bit()
                    && d.estoque(outra.id()).getItem(5).getCount() == 40, "a outra loja nao muda");
            t.assertTrue(Lojas.encerrarVencidas(d, im, Long.MAX_VALUE).isEmpty(), "nao encerra duas vezes");
            d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        }
        t.assertTrue(d.carteiras().saldo(ANA) == 558 && d.carteiras().saldo(BETO) == 440, "saldos nao mudam");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void transferirLojaPrecisaDeAceite(GameTestHelper t) {
        MercadoData d = novo();
        Lojas.Limites lim = Lojas.Limites.PADRAO;
        UUID caio = new UUID(3, 3);
        d.conhecer(caio, "Caio", R);
        String dim = "minecraft:overworld";
        Loja l = abrir(d, ANA, dim, new BlockPos(0, 64, 0));
        d.salvarLoja(l.comFuncionario(BETO, Permissao.TODAS).comFuncionario(caio, Permissao.PRECOS.bit()));
        d.estoque(l.id()).setItem(0, new ItemStack(Items.BREAD, 10));
        MercadoItens.anunciar(d, R, l, 0, "minecraft:bread", 4, 10);
        UUID pao = d.anuncios().iterator().next().id();
        d.salvarAnuncio(AnuncioItem.pokemon(ANA, l.id(), new ItemStack(Items.PAPER), new CompoundTag(), "Eevee", null, 50));
        Vitrine v = Vitrines.colocar(d, ANA, dim, new BlockPos(1, 64, 0), 10);
        t.assertTrue(!Lojas.aceitar(d, lim, d.loja(l.id()), BETO).ok(), "sem oferta");
        t.assertTrue(Lojas.oferecer(d, lim, d.loja(l.id()), "Beto").ok(), "oferecer");
        t.assertTrue(d.loja(l.id()).dono().equals(ANA), "oferecer nao muda o dono");
        t.assertTrue(!Lojas.aceitar(d, lim, d.loja(l.id()), caio).ok(), "a oferta era para o Beto");
        t.assertTrue(!Lojas.aceitar(d, new Lojas.Limites(true, true, 0, 0, 24, 10), d.loja(l.id()), BETO).ok(), "limite de lojas");
        t.assertTrue(!Lojas.aceitar(d, new Lojas.Limites(true, true, 3, 0, 24, 0), d.loja(l.id()), BETO).ok(), "limite de vitrines");
        t.assertTrue(Lojas.aceitar(d, lim, d.loja(l.id()), BETO).ok(), "aceitar");
        Loja n = d.loja(l.id());
        t.assertTrue(d.lojas().size() == 1 && n.dono().equals(BETO) && n.ofertaPara() == null, "uma loja, um dono");
        t.assertTrue(n.permissoes(ANA) == 0 && n.permissoes(BETO) == Permissao.TODAS
                && n.permissoes(caio) == Permissao.PRECOS.bit() && !n.equipe().containsKey(BETO), "permissoes");
        t.assertTrue(d.vitrine(v.id()).dono().equals(BETO) && d.vitrinesDe(ANA).isEmpty(), "vitrines");
        t.assertTrue(d.pokemons(ANA).size() == 1 && d.pokemons(BETO).isEmpty(), "o Pokemon volta para quem era dono dele");
        t.assertTrue(Armazem.contar(d.estoque(l.id()), new ItemStack(Items.BREAD)) == 6, "estoque vai junto");
        t.assertTrue(MercadoItens.comprar(d, R, ANA, pao, 1, 10).ok() && d.carteiras().saldo(BETO) == 510, "venda ao novo dono");
        t.assertTrue(!Lojas.aceitar(d, lim, d.loja(l.id()), BETO).ok(), "aceitar duas vezes");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void funcionarioSoPodeOQueRecebeu(GameTestHelper t) {
        MercadoData d = novo();
        UUID caio = new UUID(3, 3);
        d.conhecer(caio, "Caio", R);
        Loja a = abrir(d, ANA, "minecraft:overworld", new BlockPos(0, 64, 0));
        Loja b = abrir(d, ANA, "minecraft:overworld", new BlockPos(9, 64, 0));
        t.assertTrue(a.permissoes(ANA) == Permissao.TODAS && a.permissoes(BETO) == 0, "dono e visitante");
        t.assertTrue(!Equipe.adicionar(d, a, 0, false, "Caio").ok(), "visitante nao contrata");
        t.assertTrue(!Equipe.adicionar(d, a, Permissao.TODAS, true, "Ana").ok(), "o dono nao e funcionario");
        t.assertTrue(Equipe.adicionar(d, a, Permissao.TODAS, true, "beto").ok(), "contratar");
        t.assertTrue(d.loja(a.id()).permissoes(BETO) == 0, "entra sem permissao nenhuma");
        int gerente = Permissao.FUNCIONARIOS.bit() | Permissao.PRECOS.bit();
        t.assertTrue(Equipe.mudar(d, d.loja(a.id()), ANA, Permissao.TODAS, true, BETO, gerente).ok(), "dar permissao");
        t.assertTrue(Equipe.adicionar(d, d.loja(a.id()), gerente, false, "Caio").ok(), "gerente contrata");
        Loja x = d.loja(a.id());
        t.assertTrue(!Equipe.mudar(d, x, BETO, gerente, false, BETO, Permissao.TODAS).ok(), "nao se promove");
        t.assertTrue(!Equipe.mudar(d, x, BETO, gerente, false, caio, Permissao.ESTOQUE.bit()).ok(), "nao da o que nao tem");
        t.assertTrue(!Equipe.mudar(d, x, BETO, gerente, false, caio, gerente).ok(), "so o dono faz gerentes");
        t.assertTrue(Equipe.mudar(d, x, BETO, gerente, false, caio, Permissao.PRECOS.bit()).ok(), "da o que tem");
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        MercadoData v = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(v.loja(a.id()).permissoes(BETO) == gerente && v.loja(b.id()).permissoes(BETO) == 0,
                "a permissao persiste e vale so em uma loja");
        t.assertTrue(Equipe.remover(d, d.loja(a.id()), ANA, Permissao.TODAS, true, BETO).ok()
                && d.loja(a.id()).permissoes(BETO) == 0, "demitir");
        t.succeed();
    }

    /** Mundo salvo pela 1.1: o que era do jogador vai para a primeira loja dele, uma vez so. */
    @GameTest(template = "vazio")
    public static void mundoAntigoPassaParaALoja(GameTestHelper t) {
        MercadoData d = novo();
        Loja a = abrir(d, ANA, "minecraft:overworld", new BlockPos(0, 64, 0));
        Loja b = abrir(d, ANA, "minecraft:overworld", new BlockPos(9, 64, 0));
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        CompoundTag tag = d.save(new CompoundTag(), registros);
        for (Tag x : tag.getList("Jogadores", Tag.TAG_COMPOUND)) {
            CompoundTag j = (CompoundTag) x;
            SimpleContainer c = new SimpleContainer(54);
            c.setItem(7, new ItemStack(Items.BREAD, 33));
            j.put("Estoque", ContainerHelper.saveAllItems(new CompoundTag(), c.getItems(), registros));
            j.putLong("Faturamento", 100);
            j.putLong("Vendas", 2);
            ListTag h = new ListTag();
            h.add(Registro.novo(UUID.randomUUID(), Registro.Tipo.VENDA, "Zeca", "", 1, 95, 5).salvar());
            h.add(Registro.novo(UUID.randomUUID(), Registro.Tipo.ENVIO, "Zeca", "", 0, -9, 0).salvar());
            j.put("Historico", h);
        }
        ItemStack pao = new ItemStack(Items.BREAD);
        // Beto ainda nao tem loja: o estoque dele espera, mesmo salvando e abrindo de novo.
        for (int i = 0; i < 3; i++) {
            d = MercadoData.carregar(tag, registros);
            tag = d.save(new CompoundTag(), registros);
        }
        t.assertTrue(Armazem.contar(d.estoque(a.id()), pao) == 33 && d.estoque(b.id()).isEmpty(), "estoque da Ana");
        t.assertTrue(d.totais(a.id()).faturamento() == 100 && d.totais(a.id()).vendas() == 2, "totais");
        t.assertTrue(d.vendas(a.id()).size() == 1 && d.historico(ANA).size() == 1, "vendas na loja, envios na carteira");
        Loja c = abrir(d, BETO, "minecraft:overworld", new BlockPos(50, 64, 0));
        t.assertTrue(Armazem.contar(d.estoque(c.id()), pao) == 33, "estoque do Beto entra na loja nova");
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(Armazem.contar(d.estoque(c.id()), pao) == 33 && d.totais(c.id()).vendas() == 2, "sem duplicar");
        t.succeed();
    }

    /** Milhares de operacoes ao acaso: a soma de paes e de dinheiro (com as taxas) nunca pode mudar. */
    @GameTest(template = "vazio")
    public static void nadaSomeNemDuplica(GameTestHelper t) {
        MercadoData d = novo();
        Random r = new Random(42);
        d.carteiras().definir(ANA, 1_000_000);
        d.carteiras().definir(BETO, 1_000_000);
        ItemStack pao = new ItemStack(Items.BREAD);
        for (int i = 0; i < 54; i++) d.estoque(idLoja(d, ANA)).setItem(i, new ItemStack(Items.BREAD, 64));
        int paes = 54 * 64;
        UUID[] gente = {ANA, BETO};
        for (int i = 0; i < 5000; i++) {
            UUID eu = gente[r.nextInt(2)];
            List<AnuncioItem> todos = List.copyOf(d.anuncios());
            AnuncioItem a = todos.isEmpty() ? null : todos.get(r.nextInt(todos.size()));
            switch (r.nextInt(4)) {
                case 0 -> MercadoItens.anunciar(d, R, lojaDe(d, eu), r.nextInt(54), "minecraft:bread", r.nextInt(200) - 5, r.nextInt(9));
                case 1 -> { if (a != null) MercadoItens.cancelar(d, lojaDe(d, eu), a.id()); }
                case 2 -> { if (a != null) MercadoItens.comprar(d, R, eu, a.id(), r.nextInt(90) - 5, a.precoUnitario()); }
                default -> {
                    // O jogador guarda no estoque o que recebeu.
                    List<ItemStack> fila = List.copyOf(d.entregas(eu));
                    d.entregas(eu).clear();
                    for (ItemStack s : fila) d.entregar(eu, pao, Armazem.guardar(d.estoque(idLoja(d, eu)), pao, s.getCount()));
                }
            }
            int agora = 0;
            long dinheiro = 0;
            for (UUID g : gente) {
                agora += Armazem.contar(d.estoque(idLoja(d, g)), pao) + entregue(d, g);
                dinheiro += d.carteiras().saldo(g) + d.totais(idLoja(d, g)).taxas();
            }
            for (AnuncioItem x : d.anuncios()) agora += x.quantidade();
            t.assertTrue(agora == paes, "paes: " + agora + " na operacao " + i);
            t.assertTrue(dinheiro == 2_000_000, "dinheiro: " + dinheiro + " na operacao " + i);
        }
        t.assertTrue(d.totais(idLoja(d, ANA)).vendas() + d.totais(idLoja(d, BETO)).vendas() > 100, "o teste quase nao vendeu");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void blocosExistemNoMundo(GameTestHelper t) {
        BlockPos p = new BlockPos(1, 1, 1);
        for (var b : List.of(Registros.BALCAO, Registros.CAIXA_ENTREGAS, Registros.VITRINE, Registros.QUADRO_LEILOES,
                Registros.PLACA)) {
            t.setBlock(p, b.get());
            t.assertBlockPresent(b.get(), p);
        }
        for (String antigo : new String[] {"livro_caixa", "estoque"}) {
            t.assertTrue(BuiltInRegistries.BLOCK.get(PokeMarket.id(antigo)) == Registros.BALCAO.get(),
                    antigo + " da 1.0.0 precisa virar balcao");
        }
        t.succeed();
    }

    /** Quebrar qualquer uma das 4 partes tira todas e solta um item so. Um quadro antigo, de 1 bloco, cresce. */
    @GameTest(template = "vazio")
    public static void quadroDeDoisPorDois(GameTestHelper t) {
        BlockPos p = new BlockPos(1, 1, 1);
        BlockPos[] partes = {p, p.west(), p.above(), p.west().above()};
        BlockState base = Registros.QUADRO_LEILOES.get().defaultBlockState();
        for (BlockPos quebrar : partes) {
            t.setBlock(p, base);
            Registros.QUADRO_LEILOES.get().setPlacedBy(t.getLevel(), t.absolutePos(p), base, null, ItemStack.EMPTY);
            for (BlockPos x : partes) {
                t.assertBlockPresent(Registros.QUADRO_LEILOES.get(), x);
                t.assertTrue(BlocoQuadro.base(t.getBlockState(x), t.absolutePos(x)).equals(t.absolutePos(p)), "base de " + x);
            }
            t.getLevel().destroyBlock(t.absolutePos(quebrar), true);
            for (BlockPos x : partes) t.assertBlockPresent(Blocks.AIR, x);
        }
        int soltos = t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(p)).inflate(3)).stream()
                .filter(e -> e.getItem().is(Registros.QUADRO_LEILOES.asItem())).mapToInt(e -> e.getItem().getCount()).sum();
        t.assertTrue(soltos == 4, "4 quadros quebrados soltaram " + soltos);
        t.setBlock(p, base);
        BlocoQuadro.crescer(t.getLevel(), t.absolutePos(p), base);
        for (BlockPos x : partes) t.assertBlockPresent(Registros.QUADRO_LEILOES.get(), x);
        t.succeed();
    }

    /** Um contrato por balcao, comerciante atras dele, e contrato de volta quando o balcao some. */
    @GameTest(template = "vazio")
    public static void comercianteTrabalhaNoBalcao(GameTestHelper t) {
        BlockPos p = new BlockPos(1, 1, 1);
        BlockState balcao = Registros.BALCAO.get().defaultBlockState();
        t.setBlock(p, balcao);
        BlockPos real = t.absolutePos(p);
        String erro = Contratacao.contratar(t.getLevel(), real, balcao, ANA);
        t.assertTrue(erro == null, "contratar: " + erro);
        Comerciante c = Contratacao.atendente(t.getLevel(), real);
        t.assertTrue(c != null && c.blockPosition().equals(real.south()), "precisa ficar atras do balcao");
        t.assertTrue("ja_tem_comerciante".equals(Contratacao.contratar(t.getLevel(), real, balcao, ANA)), "dois no mesmo");
        t.runAfterDelay(25, () -> {
            t.assertTrue(c.isAlive() && c.blockPosition().equals(real.south()), "saiu do posto");
            t.setBlock(p, Blocks.AIR);
        });
        t.runAfterDelay(60, () -> {
            t.assertTrue(c.isRemoved(), "deveria ir embora sem o balcao");
            t.assertItemEntityPresent(Registros.CONTRATO.get(), new BlockPos(1, 1, 2), 2);
            t.succeed();
        });
    }

    private static List<UUID> produtos(UUID... ids) {
        List<UUID> lista = new ArrayList<>(Vitrine.SEM_PRODUTOS);
        for (int i = 0; i < ids.length; i++) lista.set(i, ids[i]);
        return lista;
    }

    /** So aparece anuncio ativo, da mesma loja e escolhido pelo dono; quando ele acaba, sai sozinho. */
    @GameTest(template = "vazio")
    public static void vitrineSoMostraAnuncioDaLoja(GameTestHelper t) {
        MercadoData d = novo();
        String dim = t.getLevel().dimension().location().toString();
        BlockPos p = new BlockPos(1, 1, 1);
        BlockPos balcao = t.absolutePos(p).west(2);
        Loja loja = abrir(d, ANA, dim, balcao);
        Loja longe = abrir(d, ANA, dim, balcao.east(500));
        Loja outra = abrir(d, BETO, dim, balcao.east(3));
        AnuncioItem pao = AnuncioItem.item(ANA, loja.id(), new ItemStack(Items.BREAD), 2, 20);
        AnuncioItem mon = AnuncioItem.pokemon(ANA, loja.id(), new ItemStack(Items.PAPER), new CompoundTag(), "Torchic", null, 9);
        AnuncioItem maca = AnuncioItem.item(ANA, loja.id(), new ItemStack(Items.APPLE), 1, 7);
        d.salvarAnuncio(mon);
        d.salvarAnuncio(maca);
        AnuncioItem deOutraLoja = AnuncioItem.item(ANA, longe.id(), new ItemStack(Items.APPLE), 5, 3);
        AnuncioItem doBeto = AnuncioItem.item(BETO, outra.id(), new ItemStack(Items.COOKIE), 5, 3);
        for (AnuncioItem a : List.of(pao, deOutraLoja, doBeto)) d.salvarAnuncio(a);

        Vitrine v = Vitrines.colocar(d, ANA, dim, balcao.east(2), 10);
        t.assertTrue(v != null && loja.id().equals(v.loja()), "precisa ficar na loja mais proxima do dono");
        t.assertTrue(Vitrines.visiveis(d, v).stream().allMatch(x -> x == null), "nao pode escolher sozinha");
        v = Vitrines.aplicar(d, v, "Paes", true, produtos(maca.id(), pao.id(), deOutraLoja.id(), doBeto.id()));
        t.assertTrue(v.nome().equals("Paes") && v.produtos().equals(produtos(Vitrine.VAZIO, pao.id())),
                "so o pao: item nao vai em cima, e as outras lojas nao entram");
        t.assertTrue(Vitrines.aplicar(d, v, "", true, produtos(mon.id(), pao.id(), mon.id(), pao.id())).produtos()
                .equals(produtos(mon.id(), pao.id())), "Pokemon so em cima, sem repetir");
        t.assertTrue(Vitrines.arrumar(d, List.of(pao.id(), Vitrine.VAZIO, mon.id(), maca.id())).equals(
                produtos(mon.id(), pao.id(), maca.id())), "vitrine da 1.1.0 vai para os lugares novos");
        v = Vitrines.aplicar(d, v, "Paes", true, produtos(Vitrine.VAZIO, pao.id()));

        t.setBlock(p, Registros.VITRINE.get());
        MostruarioBlockEntity bloco = t.getBlockEntity(p);
        bloco.definirDono(ANA, "Ana");
        bloco.ligar(v);
        bloco.atualizar(d);
        t.assertTrue(bloco.expostos().size() == 4 && bloco.expostos().get(1).preco() == 20, "pao no primeiro lugar de baixo");

        HolderLookup.Provider registros = t.getLevel().registryAccess();
        MercadoData salvo = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(v.equals(salvo.vitrine(v.id())), "configuracao precisa persistir");
        t.assertTrue(salvo.anuncio(pao.id()).loja().equals(loja.id()), "loja do anuncio precisa persistir");

        Vitrine desligada = v.com(v.nome(), false, v.produtos());
        t.assertTrue(Vitrines.visiveis(d, desligada).stream().allMatch(x -> x == null), "desativada nao mostra nada");
        t.assertTrue(MercadoItens.comprar(d, R, BETO, pao.id(), 2, 20).ok(), "compra");
        bloco.atualizar(d);
        t.assertTrue(bloco.expostos().stream().allMatch(e -> e.item().isEmpty()), "esgotado precisa sumir");
        t.assertTrue(d.vitrine(v.id()).produtos().equals(Vitrine.SEM_PRODUTOS), "anuncio encerrado sai do registro");
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void limiteDeVitrines(GameTestHelper t) {
        MercadoData d = novo();
        String dim = "minecraft:overworld";
        List<Vitrine> vs = new ArrayList<>();
        for (int i = 0; i < 10; i++) vs.add(Vitrines.colocar(d, ANA, dim, new BlockPos(i, 64, 0), 10));
        t.assertTrue(vs.stream().allMatch(v -> v != null) && d.vitrinesDe(ANA).size() == 10, "dez vitrines");
        t.assertTrue(Vitrines.colocar(d, ANA, dim, new BlockPos(50, 64, 0), 10) == null, "a decima primeira nao pode");
        t.assertTrue(Vitrines.colocar(d, BETO, dim, new BlockPos(60, 64, 0), 10) != null, "o limite e por jogador");
        Vitrines.guardar(d, vs.get(4).id(), dim, new BlockPos(99, 64, 0));
        t.assertTrue(d.vitrine(vs.get(4).id()).colocada(), "copia em outro lugar nao mexe no registro");
        Vitrines.guardar(d, vs.get(4).id(), dim, new BlockPos(4, 64, 0));
        t.assertTrue(d.vitrinesDe(ANA).size() == 10, "guardada continua contando");
        Vitrine volta = Vitrines.colocar(d, ANA, dim, new BlockPos(70, 64, 0), 10);
        t.assertTrue(volta != null && volta.id().equals(vs.get(4).id()), "colocar de novo usa a guardada");
        t.assertTrue(Vitrines.colocar(d, ANA, dim, new BlockPos(80, 64, 0), 10) == null, "guardar nao burla o limite");
        t.succeed();
    }

    /** Sem o Cobblemon aberto no teste, o Pokemon e so dados: o que importa aqui e nunca sumir nem duplicar. */
    @GameTest(template = "vazio")
    public static void pokemonCompradoEsperaNaCaixa(GameTestHelper t) {
        MercadoData d = novo();
        CompoundTag dados = new CompoundTag();
        dados.putString("Teste", "pikachu");
        AnuncioItem a = AnuncioItem.pokemon(ANA, idLoja(d, ANA), new ItemStack(Items.PAPER), dados, "Pikachu", null, 100);
        AnuncioItem b = AnuncioItem.pokemon(ANA, idLoja(d, ANA), new ItemStack(Items.PAPER), dados.copy(), "Eevee", null, 100);
        d.salvarAnuncio(a);
        d.salvarAnuncio(b);
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 2, 100).ok(), "so existe um");
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(MercadoItens.comprar(d, R, BETO, a.id(), 1, 100).ok(), "compra");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 1, 100).ok(), "nao pode vender duas vezes");
        t.assertTrue(MercadoItens.cancelar(d, lojaDe(d, ANA), b.id()).ok(), "recolher");
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(d.pokemons(BETO).size() == 1 && d.pokemons(BETO).get(0).dados().equals(dados)
                && d.pokemons(BETO).get(0).especie().equals("Pikachu"), "comprador");
        t.assertTrue(d.pokemons(ANA).size() == 1 && d.pokemons(ANA).get(0).especie().equals("Eevee"), "vendedor");
        t.assertTrue(entregue(d, BETO) == 0 && d.anuncios().isEmpty(), "a imagem nao pode virar item");
        t.assertTrue(d.carteiras().saldo(BETO) == 400 && d.carteiras().saldo(ANA) == 595, "saldos");
        t.succeed();
    }

    /** Quebrar qualquer metade tira a vitrine inteira e solta um item so. */
    @GameTest(template = "vazio")
    public static void vitrineQuebraInteira(GameTestHelper t) {
        BlockPos p = new BlockPos(1, 1, 1);
        for (BlockPos quebrar : new BlockPos[] {p, p.above()}) {
            BlockState baixo = Registros.VITRINE.get().defaultBlockState();
            t.setBlock(p, baixo);
            t.setBlock(p.above(), baixo.setValue(BlocoVitrine.METADE, DoubleBlockHalf.UPPER));
            t.assertBlockPresent(Registros.VITRINE.get(), p);
            t.getLevel().destroyBlock(t.absolutePos(quebrar), true);
            t.assertBlockPresent(Blocks.AIR, p);
            t.assertBlockPresent(Blocks.AIR, p.above());
        }
        int soltos = t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(p)).inflate(3)).stream()
                .filter(e -> e.getItem().is(Registros.VITRINE.asItem())).mapToInt(e -> e.getItem().getCount()).sum();
        t.assertTrue(soltos == 2, "2 vitrines quebradas soltaram " + soltos);
        t.succeed();
    }

    @GameTest(template = "vazio")
    public static void brasaoFicaNaLoja(GameTestHelper t) {
        MercadoData d = novo();
        ImagensData im = new ImagensData();
        BlockPos p = new BlockPos(5, 64, 5);
        Loja l = abrir(d, ANA, "minecraft:overworld", p);
        t.assertTrue(!Brasoes.definir(d, im, l, "nao_existe", new byte[0], true).ok(), "id desconhecido");
        t.assertTrue(!Brasoes.definir(d, im, l, "", new byte[100], true).ok(), "tamanho errado");
        byte[] pontos = new byte[ImagensData.BYTES];
        pontos[7] = 42;
        t.assertTrue(!Brasoes.definir(d, im, l, "", pontos, false).ok(), "PNG desligado na configuracao");
        t.assertTrue(Brasoes.definir(d, im, l, "", pontos, true).ok(), "imagem valida");
        String brasao = d.loja(l.id()).brasao();
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        ImagensData im2 = ImagensData.carregar(im.save(new CompoundTag(), registros), registros);
        t.assertTrue(im2.ler(brasao) != null && im2.ler(brasao)[7] == 42, "imagem persiste");
        d.fecharLoja("minecraft:overworld", p);
        MercadoData v = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        Loja mudou = abrir(v, ANA, "minecraft:overworld", p.east(40));
        t.assertTrue(mudou.id().equals(l.id()) && mudou.brasao().equals(brasao), "mudar o balcao mantem o brasao");
        t.assertTrue(v.lojaPerto(BETO, "minecraft:overworld", p.east(40)) == null, "loja de outro dono");
        t.assertTrue(Brasoes.definir(v, im2, mudou, "coroa", new byte[0], true).ok(), "trocar por pronta");
        t.assertTrue(im2.ler(brasao) == null, "imagem sem uso precisa ser apagada");
        t.succeed();
    }
}
