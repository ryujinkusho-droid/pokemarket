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
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.registry.BlocoVitrine;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.Loja;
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

    private static AnuncioItem anunciar(GameTestHelper t, MercadoData d, ItemStack item, int n, long preco) {
        d.estoque(ANA).setItem(0, item);
        Resultado r = MercadoItens.anunciar(d, R, ANA, null, 0, MercadoItens.idDe(item), n, preco);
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
                case 0 -> MercadoItens.anunciar(d, R, eu, null, r.nextInt(54), "minecraft:bread", r.nextInt(200) - 5, r.nextInt(9));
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
        Loja loja = d.abrirLoja(ANA, dim, balcao);
        Loja longe = d.abrirLoja(ANA, dim, balcao.east(500));
        Loja outra = d.abrirLoja(BETO, dim, balcao.east(3));
        AnuncioItem pao = AnuncioItem.item(ANA, loja.id(), new ItemStack(Items.BREAD), 2, 20);
        AnuncioItem mon = AnuncioItem.pokemon(ANA, loja.id(), new ItemStack(Items.PAPER), new CompoundTag(), "Torchic", 9);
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
        AnuncioItem a = AnuncioItem.pokemon(ANA, null, new ItemStack(Items.PAPER), dados, "Pikachu", 100);
        AnuncioItem b = AnuncioItem.pokemon(ANA, null, new ItemStack(Items.PAPER), dados.copy(), "Eevee", 100);
        d.salvarAnuncio(a);
        d.salvarAnuncio(b);
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 2, 100).ok(), "so existe um");
        HolderLookup.Provider registros = t.getLevel().registryAccess();
        d = MercadoData.carregar(d.save(new CompoundTag(), registros), registros);
        t.assertTrue(MercadoItens.comprar(d, R, BETO, a.id(), 1, 100).ok(), "compra");
        t.assertTrue(!MercadoItens.comprar(d, R, BETO, a.id(), 1, 100).ok(), "nao pode vender duas vezes");
        t.assertTrue(MercadoItens.cancelar(d, ANA, b.id()).ok(), "recolher");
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
        Loja l = d.abrirLoja(ANA, "minecraft:overworld", p);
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
        Loja mudou = v.abrirLoja(ANA, "minecraft:overworld", p.east(40));
        t.assertTrue(mudou.id().equals(l.id()) && mudou.brasao().equals(brasao), "mudar o balcao mantem o brasao");
        t.assertTrue(v.lojaPerto(BETO, "minecraft:overworld", p.east(40)) == null, "loja de outro dono");
        t.assertTrue(Brasoes.definir(v, im2, mudou, "coroa", new byte[0], true).ok(), "trocar por pronta");
        t.assertTrue(im2.ler(brasao) == null, "imagem sem uso precisa ser apagada");
        t.succeed();
    }
}
