package br.riyu.pokemarket.teste;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Regras;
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
import net.minecraft.network.chat.Component;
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

    private static AnuncioItem anunciar(GameTestHelper t, MercadoData d, ItemStack item, int n, long preco) {
        d.estoque(ANA).setItem(0, item);
        Resultado r = MercadoItens.anunciar(d, R, ANA, 0, MercadoItens.idDe(item), n, preco);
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
        t.assertTrue(d.estoque(ANA).isEmpty(), "os itens anunciados precisam sair do estoque");
        t.assertTrue(MercadoItens.comprar(d, R, BETO, a.id(), 5, 20).ok(), "compra recusada");
        t.assertTrue(d.carteiras().saldo(BETO) == 400, "saldo do comprador");
        t.assertTrue(d.carteiras().saldo(ANA) == 595, "vendedor recebe 100 menos 5% de taxa");
        t.assertTrue(entregue(d, BETO) == 5 && d.anuncio(a.id()).quantidade() == 5, "quantidades");
        t.assertTrue(d.totais(ANA).faturamento() == 100 && d.totais(ANA).taxas() == 5, "livro-caixa");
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
        t.assertTrue(!MercadoItens.cancelar(d, BETO, a.id()).ok(), "cancelar anuncio dos outros");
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
        d.estoque(ANA).setItem(3, new ItemStack(Items.WHEAT, 32));
        d.entregar(BETO, new ItemStack(Items.EMERALD), 130);
        Transferencias.enviar(d, R, ANA, "Beto", 50);

        HolderLookup.Provider registros = t.getLevel().registryAccess();
        MercadoData v = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        AnuncioItem b = v.anuncio(a.id());
        t.assertTrue(b != null && ItemStack.matches(b.modelo(), a.modelo()) && b.precoUnitario() == 77, "anuncio");
        t.assertTrue(v.carteiras().saldo(ANA) == 450 && v.carteiras().saldo(BETO) == 550, "saldos");
        t.assertTrue(v.estoque(ANA).getItem(3).getCount() == 32, "estoque");
        t.assertTrue(entregue(v, BETO) == 130, "entregas");
        t.assertTrue(v.historico(ANA).equals(d.historico(ANA)) && v.nome(BETO).equals("Beto"), "historico");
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
        for (int i = 0; i < 54; i++) d.estoque(ANA).setItem(i, new ItemStack(Items.BREAD, 64));
        int paes = 54 * 64;
        UUID[] gente = {ANA, BETO};
        for (int i = 0; i < 5000; i++) {
            UUID eu = gente[r.nextInt(2)];
            List<AnuncioItem> todos = List.copyOf(d.anuncios());
            AnuncioItem a = todos.isEmpty() ? null : todos.get(r.nextInt(todos.size()));
            switch (r.nextInt(4)) {
                case 0 -> MercadoItens.anunciar(d, R, eu, r.nextInt(54), "minecraft:bread", r.nextInt(200) - 5, r.nextInt(9));
                case 1 -> { if (a != null) MercadoItens.cancelar(d, eu, a.id()); }
                case 2 -> { if (a != null) MercadoItens.comprar(d, R, eu, a.id(), r.nextInt(90) - 5, a.precoUnitario()); }
                default -> {
                    // O jogador guarda no estoque o que recebeu.
                    List<ItemStack> fila = List.copyOf(d.entregas(eu));
                    d.entregas(eu).clear();
                    for (ItemStack s : fila) d.entregar(eu, pao, Armazem.guardar(d.estoque(eu), pao, s.getCount()));
                }
            }
            int agora = 0;
            long dinheiro = 0;
            for (UUID g : gente) {
                agora += Armazem.contar(d.estoque(g), pao) + entregue(d, g);
                dinheiro += d.carteiras().saldo(g) + d.totais(g).taxas();
            }
            for (AnuncioItem x : d.anuncios()) agora += x.quantidade();
            t.assertTrue(agora == paes, "paes: " + agora + " na operacao " + i);
            t.assertTrue(dinheiro == 2_000_000, "dinheiro: " + dinheiro + " na operacao " + i);
        }
        t.assertTrue(d.totais(ANA).vendas() + d.totais(BETO).vendas() > 100, "o teste quase nao vendeu");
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

    @GameTest(template = "vazio")
    public static void vitrineMostraSoODono(GameTestHelper t) {
        MercadoData d = novo();
        AnuncioItem a = anunciar(t, d, new ItemStack(Items.BREAD, 10), 10, 20);
        d.estoque(BETO).setItem(0, new ItemStack(Items.APPLE, 5));
        t.assertTrue(MercadoItens.anunciar(d, R, BETO, 0, "minecraft:apple", 5, 3).ok(), "anuncio do Beto");
        BlockPos p = new BlockPos(1, 1, 1);
        t.setBlock(p, Registros.VITRINE.get());
        MostruarioBlockEntity vitrine = t.getBlockEntity(p);
        vitrine.definirDono(ANA, "Ana");
        vitrine.atualizar(d);
        t.assertTrue(vitrine.expostos().size() == 1 && vitrine.expostos().get(0).anuncio().equals(a.id()), "vitrine");
        t.setBlock(p, Registros.QUADRO_LEILOES.get());
        MostruarioBlockEntity quadro = t.getBlockEntity(p);
        quadro.atualizar(d);
        t.assertTrue(quadro.expostos().size() == 2, "o quadro mostra os anuncios de todos");
        t.succeed();
    }
}
