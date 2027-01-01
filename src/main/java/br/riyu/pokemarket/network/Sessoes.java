package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.economy.Transferencias;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.pokemonmarket.MercadoPokemon;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.Funcao;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.CobblemonPonte;
import br.riyu.pokemarket.shops.Equipe;
import br.riyu.pokemarket.shops.ImagemPronta;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Lojas;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.shops.Permissao;
import br.riyu.pokemarket.shops.Ramo;
import br.riyu.pokemarket.shops.Vitrine;
import br.riyu.pokemarket.shops.Vitrines;
import br.riyu.pokemarket.storage.Armazem;
import br.riyu.pokemarket.storage.Entregas;
import br.riyu.pokemarket.transactions.Requisicoes;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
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
    /** "gerindo" e a loja escolhida em Minhas Lojas, ou null para usar a do proprio balcao. */
    private record Sessao(ResourceKey<Level> dimensao, BlockPos pos, UUID gerindo) {}

    private static final Map<UUID, Sessao> ABERTAS = new HashMap<>();
    private static final Requisicoes REQUISICOES = new Requisicoes();

    private Sessoes() {}

    public static void encerrar(UUID jogador) {
        ABERTAS.remove(jogador);
        REQUISICOES.esquecer(jogador);
        Brasoes.encerrar(jogador);
        Vitrines.encerrar(jogador);
        SessoesLeilao.encerrar(jogador);
    }

    public static void usarBloco(ServerPlayer jogador, BlockPos pos, BlocoMercado bloco) {
        MercadoData dados = MercadoData.de(jogador.server);
        dados.conhecer(jogador.getUUID(), jogador.getGameProfile().getName(), Config.regras());
        switch (bloco.funcao) {
            case BALCAO -> abrirTela(jogador, pos);
            case VITRINE -> usarVitrine(jogador, pos);
            case QUADRO_LEILOES -> {
                // No quadro, quem tem loja ja pode criar leilao por ela; da para trocar na aba Criar.
                Loja minha = dados.lojasDe(jogador.getUUID()).stream().filter(l -> !l.excluindo()).findFirst().orElse(null);
                ABERTAS.put(jogador.getUUID(), new Sessao(jogador.level().dimension(), pos.immutable(),
                        minha == null ? null : minha.id()));
                SessoesLeilao.abrir(jogador);
            }
            case CAIXA_ENTREGAS -> {
                int n = Entregas.retirar(dados, jogador);
                int restam = dados.esperando(jogador.getUUID());
                String chave = n == 0 && restam == 0 ? "caixa_vazia" : restam > 0 ? "caixa_restam" : "caixa_retirou";
                jogador.displayClientMessage(Component.translatable("pokemarket.msg." + chave, n, restam), false);
            }
        }
    }

    /** Dono e funcionarios autorizados configuram; os outros (e eles, agachados) consultam os produtos. Ninguem retira nada daqui. */
    private static void usarVitrine(ServerPlayer jogador, BlockPos pos) {
        if (!(jogador.level().getBlockEntity(pos) instanceof MostruarioBlockEntity bloco)) return;
        ABERTAS.put(jogador.getUUID(), new Sessao(jogador.level().dimension(), pos.immutable(), null));
        MercadoData dados = MercadoData.de(jogador.server);
        Vitrine registro = bloco.registro(dados);
        boolean administra = registro == null ? Brasoes.podeEditar(jogador, bloco.dono())
                : Vitrines.podeMudar(jogador, dados, registro);
        if (administra && !jogador.isSecondaryUseActive()) {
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

    private static void abrirTela(ServerPlayer jogador, BlockPos pos) {
        ABERTAS.put(jogador.getUUID(), new Sessao(jogador.level().dimension(), pos.immutable(), null));
        // Balcao novo: ja abre onde se cria ou escolhe a loja.
        Aba primeira = balcaoLivre(jogador, MercadoData.de(jogador.server)) ? Aba.LOJAS : Aba.MERCADO;
        enviar(jogador, true, primeira, Filtro.INICIAL, Resultado.NADA, AcaoPayload.SEM_ALVO);
    }

    /** O estoque da loja abre pelo balcao dela. A Sessao ja garantiu que o jogador esta perto. */
    private static void abrirEstoque(ServerPlayer jogador, MercadoData dados, UUID loja) {
        BlockPos pos = ABERTAS.get(jogador.getUUID()).pos();
        Block bloco = jogador.level().getBlockState(pos).getBlock();
        SimpleContainer estoque = dados.estoque(loja);
        ContainerLevelAccess acesso = ContainerLevelAccess.create(jogador.level(), pos);
        jogador.openMenu(new SimpleMenuProvider((id, inv, p) ->
                new ChestMenu(MenuType.GENERIC_9x6, id, inv, estoque, MercadoData.TAMANHO_ESTOQUE / 9) {
                    @Override
                    public boolean stillValid(Player quem) {
                        // Perdeu a permissao com o estoque aberto: fecha.
                        return stillValid(acesso, quem, bloco)
                                && Permissao.ESTOQUE.tem(jogador, dados.loja(loja));
                    }
                }, Component.translatable("pokemarket.titulo.estoque")));
    }

    private static boolean noBalcao(ServerPlayer jogador) {
        return perto(jogador, Funcao::abreMercado);
    }

    static boolean noQuadro(ServerPlayer jogador) {
        return perto(jogador, f -> f == Funcao.QUADRO_LEILOES);
    }

    private static boolean perto(ServerPlayer jogador, Predicate<Funcao> aceita) {
        Sessao s = ABERTAS.get(jogador.getUUID());
        if (s == null || jogador.isSpectator() || !jogador.isAlive()) return false;
        // Com o estoque ou um bau aberto, o pedido nao pode ter vindo da nossa tela.
        if (jogador.containerMenu != jogador.inventoryMenu) return false;
        return jogador.level().dimension().equals(s.dimensao()) && jogador.canInteractWithBlock(s.pos(), 4.0)
                && jogador.level().getBlockState(s.pos()).getBlock() instanceof BlocoMercado b
                && aceita.test(b.funcao);
    }

    static void tratar(ServerPlayer jogador, AcaoPayload p) {
        if (!noBalcao(jogador)) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.longe"), true);
            return;
        }
        MercadoData dados = MercadoData.de(jogador.server);
        Regras regras = Config.regras();
        UUID eu = jogador.getUUID();
        Loja loja = lojaAqui(jogador, dados);
        int minhas = Permissao.de(jogador, loja);
        Resultado r = Resultado.NADA;
        if (p.tipo() == AcaoPayload.Tipo.ABRIR_ESTOQUE) {
            if (Permissao.ESTOQUE.em(minhas)) abrirEstoque(jogador, dados, loja.id());
            else enviar(jogador, false, p.aba(), p.filtro(), Resultado.erro("sem_permissao_loja"), p.alvo());
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.GERENCIAR) {
            boolean pode = Permissao.de(jogador, dados.loja(p.alvo())) != 0;
            if (pode) gerir(jogador, p.alvo());
            enviar(jogador, true, pode ? p.aba() : Aba.LOJAS, Filtro.INICIAL,
                    pode ? Resultado.NADA : Resultado.erro("loja_sumiu"), AcaoPayload.SEM_ALVO);
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.ABRIR_BRASAO) {
            BlockPos pos = ABERTAS.get(eu).pos();
            Brasoes.abrir(jogador, loja, pos);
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
        if (p.tipo() == AcaoPayload.Tipo.TROCAR_LOJA_VITRINE) {
            Vitrines.trocarLoja(jogador, p.alvo(), ABERTAS.get(eu).pos());
            return;
        }
        if (p.tipo() == AcaoPayload.Tipo.VER_ANUNCIO) {
            AnuncioItem a = dados.anuncio(p.alvo());
            // Da vitrine para a tela de compra do mercado, ja com o produto escolhido.
            enviar(jogador, true, Aba.MERCADO, Filtro.INICIAL.daLoja(a == null ? null : a.loja()),
                    a == null ? Resultado.erro("anuncio_sumiu") : Resultado.NADA, p.alvo());
            return;
        }
        if (p.tipo() != AcaoPayload.Tipo.CONSULTAR) {
            // Clique repetido: o primeiro ja foi atendido e a resposta dele esta a caminho.
            if (!REQUISICOES.primeiraVez(eu, p.requisicao())) return;
            r = switch (p.tipo()) {
                case COMPRAR -> comprar(jogador, dados, regras, p);
                case TRANSFERIR -> transferir(jogador, dados, regras, p);
                case ALTERNAR_VITRINE -> Vitrines.alternar(jogador, dados, p.alvo());
                case EXCLUIR_VITRINE -> Vitrines.excluir(jogador, dados, p.alvo());
                case CRIAR_LOJA, USAR_BALCAO, EXCLUIR_LOJA, MANTER_LOJA, OFERECER_LOJA, RESPONDER_OFERTA ->
                        minhasLojas(jogador, dados, regras, p);
                default -> administrar(jogador, dados, regras, loja, minhas, p);
            };
        }
        enviar(jogador, false, p.aba(), p.filtro(), r, p.alvo());
    }

    /** A loja escolhida em Minhas Lojas ou a do balcao em que o jogador esta. Null se nao ha nenhuma. */
    static Loja lojaAqui(ServerPlayer jogador, MercadoData dados) {
        Sessao s = ABERTAS.get(jogador.getUUID());
        Loja escolhida = s.gerindo() == null ? null : dados.loja(s.gerindo());
        return Permissao.de(jogador, escolhida) != 0 ? escolhida : dados.lojaEm(Brasoes.dimensao(jogador), s.pos());
    }

    static void gerir(ServerPlayer jogador, UUID loja) {
        ABERTAS.computeIfPresent(jogador.getUUID(), (id, s) -> new Sessao(s.dimensao(), s.pos(), loja));
    }

    /** Balcao sem loja que este jogador colocou, ou de antes de o mod guardar quem colocou. */
    private static boolean balcaoLivre(ServerPlayer jogador, MercadoData dados) {
        BlockPos pos = ABERTAS.get(jogador.getUUID()).pos();
        String dimensao = Brasoes.dimensao(jogador);
        UUID quem = dados.donoDoBalcao(dimensao, pos);
        return jogador.level().getBlockState(pos).getBlock() instanceof BlocoMercado b && b.funcao == Funcao.BALCAO
                && dados.lojaEm(dimensao, pos) == null && (quem == null || quem.equals(jogador.getUUID()));
    }

    /** Aqui so o dono da loja (ou quem recebeu a oferta) pode; admins usam os comandos. */
    private static Resultado minhasLojas(ServerPlayer jogador, MercadoData dados, Regras regras, AcaoPayload p) {
        UUID eu = jogador.getUUID();
        BlockPos pos = ABERTAS.get(eu).pos();
        String dimensao = Brasoes.dimensao(jogador);
        Lojas.Limites limites = Config.limites();
        if (p.tipo() == AcaoPayload.Tipo.CRIAR_LOJA) {
            ImagemPronta[] prontas = ImagemPronta.values();
            String brasao = prontas[Math.clamp(p.slot(), 0, prontas.length - 1)].id();
            Resultado r = Lojas.criar(dados, regras, limites, jogador.isCreative() && jogador.hasPermissions(2), eu,
                    p.texto(), Ramo.de(p.numero()), brasao, dimensao, balcaoLivre(jogador, dados) ? pos : null);
            if (r.ok()) gerir(jogador, dados.lojaChamada(Lojas.arrumarNome(p.texto())).id());
            return r;
        }
        Loja loja = dados.loja(p.alvo());
        if (loja == null) return Resultado.erro("loja_sumiu");
        if (p.tipo() == AcaoPayload.Tipo.RESPONDER_OFERTA) {
            UUID antigo = loja.dono();
            Resultado r = p.numero() == 1 ? Lojas.aceitar(dados, limites, loja, eu) : Lojas.recusar(dados, loja, eu);
            if (r.ok()) avisar(jogador, antigo, p.numero() == 1 ? "oferta_aceita" : "oferta_negada", loja.nome());
            return r;
        }
        if (!loja.dono().equals(eu)) return Resultado.erro("sem_permissao_loja");
        return switch (p.tipo()) {
            case USAR_BALCAO -> {
                if (loja.excluindo()) yield Resultado.erro("loja_encerrando");
                if (!balcaoLivre(jogador, dados)) yield Resultado.erro("balcao_ocupado");
                Lojas.ligar(dados, loja, dimensao, pos);
                yield Resultado.sucesso("balcao_ligado");
            }
            case EXCLUIR_LOJA -> Lojas.pedirExclusao(dados, loja, p.texto(),
                    System.currentTimeMillis() + limites.horas() * 3_600_000L);
            case MANTER_LOJA -> Lojas.cancelarExclusao(dados, loja);
            case OFERECER_LOJA -> {
                Resultado r = Lojas.oferecer(dados, limites, loja, p.texto());
                Loja nova = dados.loja(loja.id());
                if (r.ok() && nova.ofertaPara() != null) avisar(jogador, nova.ofertaPara(), "oferta_chegou", loja.nome());
                yield r;
            }
            default -> Resultado.NADA;
        };
    }

    /** Mensagem no chat de outro jogador, se ele estiver no servidor. */
    private static void avisar(ServerPlayer autor, UUID quem, String chave, String loja) {
        ServerPlayer outro = autor.server.getPlayerList().getPlayer(quem);
        if (outro != null) {
            outro.sendSystemMessage(Component.translatable("pokemarket.msg." + chave, autor.getGameProfile().getName(),
                    loja));
        }
    }

    private static EstadoPayload.MinhasLojas dadosLojas(ServerPlayer jogador, MercadoData dados) {
        UUID eu = jogador.getUUID();
        long agora = System.currentTimeMillis();
        List<EstadoPayload.LinhaLoja> linhas = new ArrayList<>();
        for (Loja l : dados.lojasDe(eu)) {
            EstadoPayload.Situacao s = l.excluindo() ? EstadoPayload.Situacao.ENCERRANDO
                    : l.pos() == null ? EstadoPayload.Situacao.SEM_BALCAO
                    : l.aberta() ? EstadoPayload.Situacao.ABERTA : EstadoPayload.Situacao.FECHADA;
            linhas.add(linhaLoja(dados, l, s, agora, l.ofertaPara() == null ? "" : dados.nome(l.ofertaPara())));
        }
        for (Loja l : dados.lojas()) {
            if (!eu.equals(l.ofertaPara())) continue;
            linhas.add(linhaLoja(dados, l, EstadoPayload.Situacao.OFERTA, agora, dados.nome(l.dono())));
        }
        Lojas.Limites limites = Config.limites();
        return new EstadoPayload.MinhasLojas(linhas, limites.maxLojas(), limites.custo(), limites.horas(),
                limites.podeCriar() || (jogador.isCreative() && jogador.hasPermissions(2)), limites.podeTransferir(),
                balcaoLivre(jogador, dados));
    }

    private static EstadoPayload.LinhaLoja linhaLoja(MercadoData dados, Loja l, EstadoPayload.Situacao s, long agora,
                                                     String outro) {
        return new EstadoPayload.LinhaLoja(l.id(), l.nome(), l.ramo(), s, Math.max(0, l.prazo() - agora),
                dados.vitrinesDaLoja(l.id()).size(), dados.anunciosDa(l.id()).size(), l.equipe().size(), l.criadaEm(),
                outro);
    }

    /** Tudo que muda a loja passa por aqui, e cada pedido exige a sua permissao NESTA loja. */
    private static Resultado administrar(ServerPlayer jogador, MercadoData dados, Regras regras, Loja loja, int minhas,
                                         AcaoPayload p) {
        UUID eu = jogador.getUUID();
        boolean dono = loja != null && Brasoes.podeEditar(jogador, loja.dono());
        boolean pode = switch (p.tipo()) {
            case ANUNCIAR, ANUNCIAR_POKEMON, CANCELAR -> Permissao.ANUNCIOS.em(minhas);
            case MUDAR_PRECO -> Permissao.PRECOS.em(minhas);
            case CONTRATAR, PERMISSOES, DEMITIR -> Permissao.FUNCIONARIOS.em(minhas);
            case ABRIR_LOJA, MOSTRAR_DONO, MUDAR_RAMO -> dono && !loja.excluindo();
            default -> false;
        };
        if (!pode) return Resultado.erro("sem_permissao_loja");
        Resultado r = switch (p.tipo()) {
            case ANUNCIAR -> MercadoItens.anunciar(dados, regras, loja, p.slot(), p.texto(), p.numero(), p.valor());
            case ANUNCIAR_POKEMON -> MercadoPokemon.anunciar(dados, regras, jogador, loja, p.slot(), p.alvo(), p.valor());
            case CANCELAR -> cancelar(jogador, dados, loja, p.alvo());
            case MUDAR_PRECO -> MercadoItens.mudarPreco(dados, regras, loja, p.alvo(), p.valor());
            case CONTRATAR -> Equipe.adicionar(dados, loja, minhas, dono, p.texto());
            case PERMISSOES -> Equipe.mudar(dados, loja, eu, minhas, dono, p.alvo(), p.numero());
            case DEMITIR -> Equipe.remover(dados, loja, eu, minhas, dono, p.alvo());
            case MUDAR_RAMO -> {
                dados.salvarLoja(loja.comRamo(Ramo.de(p.numero())));
                yield Resultado.sucesso("loja_salva");
            }
            case ABRIR_LOJA -> {
                dados.salvarLoja(loja.comAberta(!loja.aberta()));
                yield Resultado.sucesso(loja.aberta() ? "loja_fechou" : "loja_abriu");
            }
            case MOSTRAR_DONO -> {
                dados.salvarLoja(loja.comDonoVisivel(!loja.donoVisivel()));
                yield Resultado.sucesso("loja_salva");
            }
            default -> Resultado.NADA;
        };
        if (r.ok()) {
            PokeMarket.LOG.info("[pokemarket] {} fez {} na loja '{}' ({}): alvo {}, valor {}, numero {}",
                    jogador.getGameProfile().getName(), p.tipo(), loja.nome(), loja.id(), p.alvo(), p.valor(), p.numero());
        }
        return r;
    }

    private static Resultado cancelar(ServerPlayer jogador, MercadoData dados, Loja loja, UUID anuncio) {
        AnuncioItem a = dados.anuncio(anuncio);
        Resultado r = MercadoItens.cancelar(dados, loja, anuncio);
        if (!r.ok() || !a.ehPokemon()) return r;
        // O Pokemon volta sempre para o dono, mesmo que outra pessoa tenha cancelado.
        if (!a.vendedor().equals(jogador.getUUID())) return Resultado.sucesso("pokemon_para_dono");
        MercadoPokemon.entregarPendentes(dados, jogador);
        return dados.pokemons(jogador.getUUID()).isEmpty() ? r : Resultado.sucesso("pokemon_na_caixa");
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

    private static void enviar(ServerPlayer jogador, boolean abrir, Aba pedida, Filtro f, Resultado r, UUID foco) {
        MercadoData dados = MercadoData.de(jogador.server);
        UUID eu = jogador.getUUID();
        Loja loja = lojaAqui(jogador, dados);
        int minhas = Permissao.de(jogador, loja);
        // Sem permissao, os dados da aba nem saem do servidor.
        Aba aba = pedida.visivel(minhas) ? pedida : Aba.MERCADO;
        completarFichas(jogador, dados);
        FiltroProduto.Raridade criterio = Config.raridade();
        List<AnuncioItem> achados = dados.anuncios().stream()
                .filter(a -> dados.aVenda(a) && f.aceita(a, criterio)).sorted(f.ordem().comparador).toList();
        int paginas = Math.max(1, (achados.size() + f.porPagina() - 1) / f.porPagina());
        int pagina = Math.min(f.pagina(), paginas - 1);
        List<EstadoPayload.Linha> catalogo = achados.stream().skip((long) pagina * f.porPagina())
                .limit(f.porPagina()).map(a -> linha(dados, a, eu)).toList();
        List<EstadoPayload.Linha> daLoja = aba != Aba.ANUNCIOS ? List.of() : dados.anuncios().stream()
                .filter(a -> loja.id().equals(a.loja())).map(a -> linha(dados, a, eu)).toList();
        AnuncioItem visto = dados.anuncio(foco);
        List<EstadoPayload.Linha> destaque = !dados.aVenda(visto) ? List.of() : List.of(linha(dados, visto, eu));
        String nomeFiltro = dados.lojas().stream().filter(l -> l.id().toString().equals(f.loja())).map(Loja::nome)
                .findFirst().orElse("");
        PacketDistributor.sendToPlayer(jogador, new EstadoPayload(abrir, aba, dadosLoja(jogador, dados, loja, minhas, aba),
                nomeFiltro.isEmpty() ? "" : f.loja(), nomeFiltro, dados.carteiras().saldo(eu),
                Config.regras().taxaPorcento(), catalogo, pagina, paginas, destaque, daLoja,
                aba == Aba.VENDER ? vendaveis(jogador, dados, loja) : List.of(),
                aba == Aba.LIVRO ? dados.vendas(loja.id()) : aba == Aba.CARTEIRA ? dados.historico(eu) : List.of(),
                aba == Aba.LIVRO ? dados.totais(loja.id()) : MercadoData.Totais.ZERO, dados.esperando(eu),
                aba == Aba.VITRINES ? vitrines(jogador, dados, loja) : List.of(),
                aba == Aba.VITRINES ? dados.vitrinesDe(loja.dono()).size() : 0, Vitrines.maximo(),
                aba == Aba.LOJAS ? dadosLojas(jogador, dados) : null, r));
    }

    /** Anuncios e leiloes de versoes antigas ganham a ficha inteira na primeira vez que alguem os ve. */
    public static void completarFichas(ServerPlayer jogador, MercadoData dados) {
        if (!PokeMarket.COBBLEMON) return;
        for (AnuncioItem a : List.copyOf(dados.anuncios())) {
            if (incompleta(a)) dados.salvarAnuncio(a.comFicha(CobblemonPonte.ficha(jogador, a.pokemon())));
        }
        for (Leilao l : List.copyOf(dados.leiloes())) {
            AnuncioItem p = l.produto();
            if (incompleta(p)) dados.salvarLeilao(l.comProduto(p.comFicha(CobblemonPonte.ficha(jogador, p.pokemon()))));
        }
    }

    private static boolean incompleta(AnuncioItem a) {
        return a.ehPokemon() && (a.ficha() == null || !a.ficha().completa());
    }

    private static EstadoPayload.DadosLoja dadosLoja(ServerPlayer jogador, MercadoData dados, Loja loja, int minhas,
                                                     Aba aba) {
        if (loja == null) return null;
        List<EstadoPayload.Funcionario> equipe = aba != Aba.LOJA ? List.of() : loja.equipe().entrySet().stream()
                .map(e -> new EstadoPayload.Funcionario(e.getKey(), dados.nome(e.getKey()), e.getValue()))
                .sorted(Comparator.comparing(EstadoPayload.Funcionario::nome)).toList();
        return new EstadoPayload.DadosLoja(loja.id(), loja.nome(),
                loja.donoVisivel() || minhas != 0 ? dados.nome(loja.dono()) : "",
                Brasoes.podeEditar(jogador, loja.dono()), minhas, loja.aberta(), loja.donoVisivel(),
                loja.ramo(), equipe);
    }

    /** O dono ve as vitrines de todas as lojas dele, porque o limite e um so; o funcionario, so as desta loja. */
    private static List<EstadoPayload.LinhaVitrine> vitrines(ServerPlayer jogador, MercadoData dados, Loja loja) {
        boolean dono = Brasoes.podeEditar(jogador, loja.dono());
        return dados.vitrinesDe(loja.dono()).stream().filter(v -> dono || loja.id().equals(v.loja())).map(v -> {
            Loja dela = v.loja() == null ? null : dados.loja(v.loja());
            String local = (dela == null ? "" : dela.nome() + ", ") + (v.colocada() ? v.pos().toShortString() : "");
            return new EstadoPayload.LinhaVitrine(v.id(), v.nome(), v.ativa(), v.colocada(), local,
                    Vitrines.visiveis(dados, v.com(v.nome(), true, v.produtos())).stream().filter(a -> a != null)
                            .map(AnuncioItem::modelo).toList());
        }).toList();
    }

    public static EstadoPayload.Linha linha(MercadoData dados, AnuncioItem a, UUID eu) {
        Loja l = a.loja() == null ? null : dados.loja(a.loja());
        boolean meu = a.vendedor().equals(eu);
        return new EstadoPayload.Linha(a.id(), a.modelo(), a.quantidade(), a.precoUnitario(),
                meu || l == null || l.donoVisivel() ? dados.nome(a.vendedor()) : "", dados.nomeLoja(a), meu,
                a.ehPokemon(), a.ficha() == null ? List.of() : a.ficha().numeros());
    }

    /** O time do dono primeiro, se houver Cobblemon, e depois o estoque da loja. */
    static List<EstadoPayload.LinhaEstoque> vendaveis(ServerPlayer jogador, MercadoData dados, Loja loja) {
        SimpleContainer c = dados.estoque(loja.id());
        List<EstadoPayload.LinhaEstoque> linhas = new ArrayList<>();
        if (PokeMarket.COBBLEMON && loja.dono().equals(jogador.getUUID())) {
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
