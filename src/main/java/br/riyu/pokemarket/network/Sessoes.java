package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.economy.Transferencias;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.pokemonmarket.MercadoPokemon;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.Funcao;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.CobblemonPonte;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.shops.Vitrines;
import br.riyu.pokemarket.storage.Armazem;
import br.riyu.pokemarket.storage.Entregas;
import br.riyu.pokemarket.transactions.Requisicoes;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

/** Liga o jogador ao bloco em que ele clicou. Longe do bloco, nenhum pedido e aceito. */
public final class Sessoes {
    private record Sessao(ResourceKey<Level> dimensao, BlockPos pos) {}

    private static final Map<UUID, Sessao> ABERTAS = new HashMap<>();
    private static final Requisicoes REQUISICOES = new Requisicoes();

    private Sessoes() {}

    public static void encerrar(UUID jogador) {
        ABERTAS.remove(jogador);
        REQUISICOES.esquecer(jogador);
        Brasoes.encerrar(jogador);
        Vitrines.encerrar(jogador);
    }

    public static void usarBloco(ServerPlayer jogador, BlockPos pos, BlocoMercado bloco) {
        MercadoData dados = MercadoData.de(jogador.server);
        dados.conhecer(jogador.getUUID(), jogador.getGameProfile().getName(), Config.regras());
        switch (bloco.funcao) {
            case BALCAO -> abrirTela(jogador, pos, "");
            case VITRINE -> usarVitrine(jogador, pos);
            case QUADRO_LEILOES -> {
                jogador.sendSystemMessage(Component.translatable("pokemarket.msg.leiloes_em_breve"));
                abrirTela(jogador, pos, "");
            }
            case CAIXA_ENTREGAS -> {
                int n = Entregas.retirar(dados, jogador);
                int restam = dados.esperando(jogador.getUUID());
                String chave = n == 0 && restam == 0 ? "caixa_vazia" : restam > 0 ? "caixa_restam" : "caixa_retirou";
                jogador.displayClientMessage(Component.translatable("pokemarket.msg." + chave, n, restam), false);
            }
        }
    }

    /** O dono configura; os outros (e o dono agachado) consultam os produtos. Ninguem retira nada daqui. */
    private static void usarVitrine(ServerPlayer jogador, BlockPos pos) {
        if (!(jogador.level().getBlockEntity(pos) instanceof MostruarioBlockEntity bloco)) return;
        ABERTAS.put(jogador.getUUID(), new Sessao(jogador.level().dimension(), pos.immutable()));
        if (Brasoes.podeEditar(jogador, bloco.dono()) && !jogador.isSecondaryUseActive()) {
            if (bloco.registrar()) Vitrines.configurar(jogador, bloco.vitrine(), pos);
            else limiteAtingido(jogador);
        } else {
            Vitrines.mostrar(jogador, pos, true);
        }
    }

    public static void limiteAtingido(ServerPlayer jogador) {
        jogador.displayClientMessage(Component.translatable("pokemarket.msg.limite_vitrines", Vitrines.maximo()), true);
    }

    /** O comerciante abre exatamente a mesma tela do balcao em que ele trabalha. */
    public static void atender(ServerPlayer jogador, BlockPos balcao) {
        if (jogador.level().getBlockState(balcao).getBlock() instanceof BlocoMercado b && b.funcao == Funcao.BALCAO) {
            usarBloco(jogador, balcao, b);
        }
    }

    private static void abrirTela(ServerPlayer jogador, BlockPos pos, String loja) {
        ABERTAS.put(jogador.getUUID(), new Sessao(jogador.level().dimension(), pos.immutable()));
        enviar(jogador, true, Aba.MERCADO, Filtro.INICIAL.daLoja(loja), Resultado.NADA, AcaoPayload.SEM_ALVO);
    }

    /** O estoque abre pelo balcao. A Sessao ja garantiu que o jogador esta perto dele. */
    private static void abrirEstoque(ServerPlayer jogador, MercadoData dados) {
        BlockPos pos = ABERTAS.get(jogador.getUUID()).pos();
        Block bloco = jogador.level().getBlockState(pos).getBlock();
        SimpleContainer estoque = dados.estoque(jogador.getUUID());
        ContainerLevelAccess acesso = ContainerLevelAccess.create(jogador.level(), pos);
        jogador.openMenu(new SimpleMenuProvider((id, inv, p) ->
                new ChestMenu(MenuType.GENERIC_9x6, id, inv, estoque, MercadoData.TAMANHO_ESTOQUE / 9) {
                    @Override
                    public boolean stillValid(Player quem) {
                        return stillValid(acesso, quem, bloco);
                    }
                }, Component.translatable("pokemarket.titulo.estoque")));
    }

    private static boolean noBalcao(ServerPlayer jogador) {
        Sessao s = ABERTAS.get(jogador.getUUID());
        if (s == null || jogador.isSpectator() || !jogador.isAlive()) return false;
        // Com o estoque ou um bau aberto, o pedido nao pode ter vindo da nossa tela.
        if (jogador.containerMenu != jogador.inventoryMenu) return false;
        return jogador.level().dimension().equals(s.dimensao()) && jogador.canInteractWithBlock(s.pos(), 4.0)
                && jogador.level().getBlockState(s.pos()).getBlock() instanceof BlocoMercado b
                && b.funcao.abreMercado();
    }

    static void tratar(ServerPlayer jogador, AcaoPayload p) {
        if (!noBalcao(jogador)) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.longe"), true);
            return;
        }
        MercadoData dados = MercadoData.de(jogador.server);
        Regras regras = Config.regras();
        UUID eu = jogador.getUUID();
        Resultado r = Resultado.NADA;
        if (p.tipo() == AcaoPayload.Tipo.ABRIR_ESTOQUE) {
            abrirEstoque(jogador, dados);
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.ABRIR_BRASAO) {
            BlockPos pos = ABERTAS.get(eu).pos();
            Brasoes.abrir(jogador, dados.lojaEm(Brasoes.dimensao(jogador), pos), pos);
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.VER_VITRINE) {
            Vitrines.mostrar(jogador, ABERTAS.get(eu).pos(), false);
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.CONFIGURAR_VITRINE) {
            Vitrines.configurar(jogador, p.alvo(), ABERTAS.get(eu).pos());
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.VER_ANUNCIO) {
            AnuncioItem a = dados.anuncio(p.alvo());
            // Da vitrine para a tela de compra do mercado, ja com o produto escolhido.
            enviar(jogador, true, Aba.MERCADO, Filtro.INICIAL.daLoja(a == null ? "" : dados.nome(a.vendedor())),
                    a == null ? Resultado.erro("anuncio_sumiu") : Resultado.NADA, p.alvo());
            return;
        }
        if (p.tipo() != AcaoPayload.Tipo.CONSULTAR) {
            // Clique repetido: o primeiro ja foi atendido e a resposta dele esta a caminho.
            if (!REQUISICOES.primeiraVez(eu, p.requisicao())) return;
            r = switch (p.tipo()) {
                case COMPRAR -> comprar(jogador, dados, regras, p);
                case ANUNCIAR -> MercadoItens.anunciar(dados, regras, eu, lojaAqui(jogador, dados), p.slot(),
                        p.texto(), p.numero(), p.valor());
                case ANUNCIAR_POKEMON -> MercadoPokemon.anunciar(dados, regras, jogador, lojaAqui(jogador, dados),
                        p.slot(), p.alvo(), p.valor());
                case ALTERNAR_VITRINE -> Vitrines.alternar(jogador, dados, p.alvo());
                case EXCLUIR_VITRINE -> Vitrines.excluir(jogador, dados, p.alvo());
                case CANCELAR -> cancelar(jogador, dados, p.alvo());
                case TRANSFERIR -> transferir(jogador, dados, regras, p);
                default -> Resultado.NADA;
            };
        }
        enviar(jogador, false, p.aba(), p.filtro(), r, p.alvo());
    }

    private static UUID lojaAqui(ServerPlayer jogador, MercadoData dados) {
        return dados.lojaPara(jogador.getUUID(), Brasoes.dimensao(jogador), ABERTAS.get(jogador.getUUID()).pos());
    }

    private static Resultado cancelar(ServerPlayer jogador, MercadoData dados, UUID anuncio) {
        Resultado r = MercadoItens.cancelar(dados, jogador.getUUID(), anuncio);
        if (r.ok()) MercadoPokemon.entregarPendentes(dados, jogador);
        return r.ok() && !dados.pokemons(jogador.getUUID()).isEmpty() ? Resultado.sucesso("pokemon_na_caixa") : r;
    }

    private static Resultado comprar(ServerPlayer jogador, MercadoData dados, Regras regras, AcaoPayload p) {
        AnuncioItem a = dados.anuncio(p.alvo());
        Resultado r = MercadoItens.comprar(dados, regras, jogador.getUUID(), p.alvo(), p.numero(), p.valor());
        if (!r.ok() || a == null) return r;
        ServerPlayer vendedor = jogador.server.getPlayerList().getPlayer(a.vendedor());
        if (vendedor != null) {
            vendedor.sendSystemMessage(Component.translatable("pokemarket.msg.vendeu", jogador.getGameProfile().getName(),
                    p.numero(), a.ehPokemon() ? Component.literal(a.rotulo()) : a.modelo().getHoverName()));
        }
        Entregas.retirar(dados, jogador);
        return dados.esperando(jogador.getUUID()) == 0 ? r : Resultado.sucesso("comprado_caixa");
    }

    private static Resultado transferir(ServerPlayer jogador, MercadoData dados, Regras regras, AcaoPayload p) {
        Resultado r = Transferencias.enviar(dados, regras, jogador.getUUID(), p.texto(), p.valor());
        UUID para = r.ok() ? dados.procurar(p.texto()) : null;
        ServerPlayer destino = para == null ? null : jogador.server.getPlayerList().getPlayer(para);
        if (destino != null) {
            destino.sendSystemMessage(Component.translatable("pokemarket.msg.recebeu", p.valor(),
                    jogador.getGameProfile().getName()));
        }
        return r;
    }

    private static void enviar(ServerPlayer jogador, boolean abrir, Aba aba, Filtro f, Resultado r, UUID foco) {
        MercadoData dados = MercadoData.de(jogador.server);
        UUID eu = jogador.getUUID();
        List<AnuncioItem> achados = dados.anuncios().stream()
                .filter(a -> f.aceita(a, dados.nome(a.vendedor()))).sorted(f.ordem().comparador).toList();
        int paginas = Math.max(1, (achados.size() + f.porPagina() - 1) / f.porPagina());
        int pagina = Math.min(f.pagina(), paginas - 1);
        List<EstadoPayload.Linha> catalogo = achados.stream().skip((long) pagina * f.porPagina())
                .limit(f.porPagina()).map(a -> linha(dados, a, eu)).toList();
        List<EstadoPayload.Linha> meus = aba != Aba.ANUNCIOS ? List.of() : dados.anuncios().stream()
                .filter(a -> a.vendedor().equals(eu)).map(a -> linha(dados, a, eu)).toList();
        AnuncioItem visto = dados.anuncio(foco);
        List<EstadoPayload.Linha> destaque = visto == null ? List.of() : List.of(linha(dados, visto, eu));
        PacketDistributor.sendToPlayer(jogador, new EstadoPayload(abrir, aba, f.vendedor(), dados.carteiras().saldo(eu),
                Config.regras().taxaPorcento(), catalogo, pagina, paginas, destaque, meus,
                aba == Aba.VENDER ? vendaveis(jogador, dados) : List.of(),
                aba == Aba.LIVRO ? dados.historico(eu) : List.of(), dados.totais(eu),
                dados.esperando(eu), aba == Aba.VITRINES ? vitrines(dados, eu) : List.of(), Vitrines.maximo(), r));
    }

    private static List<EstadoPayload.LinhaVitrine> vitrines(MercadoData dados, UUID eu) {
        return dados.vitrinesDe(eu).stream().map(v -> new EstadoPayload.LinhaVitrine(v.id(), v.nome(), v.ativa(),
                v.colocada(), v.colocada() ? v.pos().toShortString() + " (" + v.dimensao() + ")" : "",
                Vitrines.visiveis(dados, v.com(v.nome(), true, v.produtos())).stream().filter(a -> a != null)
                        .map(AnuncioItem::modelo).toList())).toList();
    }

    public static EstadoPayload.Linha linha(MercadoData dados, AnuncioItem a, UUID eu) {
        return new EstadoPayload.Linha(a.id(), a.modelo(), a.quantidade(), a.precoUnitario(),
                dados.nome(a.vendedor()), a.loja() == null || dados.loja(a.loja()) == null ? dados.nome(a.vendedor())
                : dados.loja(a.loja()).nome(), a.vendedor().equals(eu), a.ehPokemon());
    }

    /** O time primeiro, se houver Cobblemon, e depois o estoque. */
    private static List<EstadoPayload.LinhaEstoque> vendaveis(ServerPlayer jogador, MercadoData dados) {
        SimpleContainer c = dados.estoque(jogador.getUUID());
        List<EstadoPayload.LinhaEstoque> linhas = new ArrayList<>();
        if (PokeMarket.COBBLEMON) {
            for (CobblemonPonte.Membro m : CobblemonPonte.verTime(jogador)) {
                linhas.add(new EstadoPayload.LinhaEstoque(m.posicao(), m.imagem(), 1, m.id()));
            }
        }
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty() || linhas.stream().anyMatch(l -> ItemStack.isSameItemSameComponents(l.item(), s))) continue;
            linhas.add(new EstadoPayload.LinhaEstoque(i, s.copyWithCount(1), Armazem.contar(c, s),
                    AcaoPayload.SEM_ALVO));
        }
        return linhas;
    }
}
