package br.riyu.pokemarket.network;

import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.auction.LeilaoEncerrado;
import br.riyu.pokemarket.auction.Leiloes;
import br.riyu.pokemarket.auction.RegrasLeilao;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.network.LeilaoPayloads.Aba;
import br.riyu.pokemarket.network.LeilaoPayloads.Estado;
import br.riyu.pokemarket.network.LeilaoPayloads.LinhaFim;
import br.riyu.pokemarket.network.LeilaoPayloads.LinhaLeilao;
import br.riyu.pokemarket.network.LeilaoPayloads.Passado;
import br.riyu.pokemarket.network.LeilaoPayloads.Pedido;
import br.riyu.pokemarket.network.LeilaoPayloads.Visao;
import br.riyu.pokemarket.pokemonmarket.MercadoPokemon;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Permissao;
import br.riyu.pokemarket.transactions.Requisicoes;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Atende a tela de leiloes. Usa a mesma sessao do mercado: longe do quadro, nada e aceito. */
public final class SessoesLeilao {
    private static final long UMA_HORA = 3_600_000L;
    private static final Requisicoes REQUISICOES = new Requisicoes();

    private SessoesLeilao() {}

    public static void encerrar(UUID jogador) {
        REQUISICOES.esquecer(jogador);
    }

    static void abrir(ServerPlayer jogador) {
        enviar(jogador, true, Aba.ATIVOS, Visao.INICIAL, Resultado.NADA, AcaoPayload.SEM_ALVO);
    }

    static void tratar(ServerPlayer jogador, Pedido p) {
        if (!Sessoes.noQuadro(jogador)) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.longe_quadro"), true);
            return;
        }
        MercadoData dados = MercadoData.de(jogador.server);
        RegrasLeilao r = Config.regrasLeilao();
        Regras regras = Config.regras();
        UUID eu = jogador.getUUID();
        long agora = System.currentTimeMillis();
        Resultado resposta = Resultado.NADA;
        if (p.tipo() == LeilaoPayloads.Tipo.TROCAR_LOJA) {
            trocarLoja(jogador, dados);
        } else if (p.tipo() != LeilaoPayloads.Tipo.CONSULTAR) {
            if (!REQUISICOES.primeiraVez(eu, p.requisicao())) return;
            Loja loja = Sessoes.lojaAqui(jogador, dados);
            boolean pode = Permissao.ANUNCIOS.tem(jogador, loja);
            Leilao antes = dados.leilao(p.alvo());
            resposta = switch (p.tipo()) {
                case CRIAR_ITEM -> !pode ? Resultado.erro("sem_permissao_loja") : Leiloes.criarItem(dados, r, loja,
                        p.slot(), p.item(), p.quantidade(), p.valor(), p.imediato(), p.horas(), agora);
                case CRIAR_POKEMON -> !pode ? Resultado.erro("sem_permissao_loja") : MercadoPokemon.leiloar(dados, r,
                        jogador, loja, p.slot(), p.alvo(), p.valor(), p.imediato(), p.horas(), agora);
                case LANCE -> Leiloes.lance(dados, r, regras, eu, p.alvo(), p.valor(), agora);
                case COMPRAR -> Leiloes.comprar(dados, r, regras, eu, p.alvo(), p.valor(), agora);
                case CANCELAR -> cancelar(jogador, dados, r, regras, antes, agora);
                default -> Resultado.NADA;
            };
            if (resposta.ok() && antes != null) avisarOutros(jogador, antes, p.tipo());
        }
        enviar(jogador, false, p.aba(), p.visao(), resposta, p.alvo());
    }

    /** Lojas em que o jogador pode criar leiloes, como dono ou funcionario. */
    private static List<Loja> lojas(ServerPlayer jogador, MercadoData dados) {
        return dados.lojas().stream().filter(l -> l.permissoes(jogador.getUUID()) != 0
                && Permissao.ANUNCIOS.tem(jogador, l)).toList();
    }

    private static void trocarLoja(ServerPlayer jogador, MercadoData dados) {
        List<Loja> minhas = lojas(jogador, dados);
        if (minhas.isEmpty()) return;
        Loja atual = Sessoes.lojaAqui(jogador, dados);
        int i = 0;
        while (i < minhas.size() && (atual == null || !minhas.get(i).id().equals(atual.id()))) i++;
        Sessoes.gerir(jogador, minhas.get((i + 1) % minhas.size()).id());
    }

    /** Vale a permissao na loja do leilao, nao na loja em que o jogador esta. */
    private static Resultado cancelar(ServerPlayer jogador, MercadoData dados, RegrasLeilao r, Regras regras, Leilao l,
                                      long agora) {
        if (l == null) return Resultado.erro("leilao_acabou");
        Loja dela = dados.loja(l.produto().loja());
        if (!Permissao.ANUNCIOS.tem(jogador, dela)) return Resultado.erro("sem_permissao_loja");
        return Leiloes.cancelar(dados, r, regras, dela, l.id(), false, agora);
    }

    private static void avisarOutros(ServerPlayer autor, Leilao antes, LeilaoPayloads.Tipo tipo) {
        MinecraftServer server = autor.server;
        Component produto = nome(antes.produto());
        boolean lance = tipo == LeilaoPayloads.Tipo.LANCE;
        if (!lance && tipo != LeilaoPayloads.Tipo.COMPRAR) return;
        if (!autor.getUUID().equals(antes.lider())) {
            avisar(server, antes.lider(), lance ? "lance_coberto" : "leilao_perdido", produto);
        }
        avisar(server, antes.vendedor(), lance ? "leilao_recebeu_lance" : "leilao_vendido", produto);
    }

    /** Chamado a cada segundo pelo servidor. */
    public static void passarTempo(MinecraftServer server) {
        for (LeilaoEncerrado e : Leiloes.encerrarVencidos(MercadoData.de(server), Config.regrasLeilao(), Config.regras(),
                System.currentTimeMillis())) {
            Component produto = e.imagem().isEmpty() ? Component.literal(e.nome()) : e.imagem().getHoverName();
            avisar(server, e.vencedor(), "leilao_venceu", produto);
            avisar(server, e.vendedor(), e.vencedor() == null ? "leilao_sem_lances" : "leilao_vendido", produto);
        }
    }

    private static void avisar(MinecraftServer server, UUID quem, String chave, Component produto) {
        ServerPlayer jogador = quem == null ? null : server.getPlayerList().getPlayer(quem);
        if (jogador != null) jogador.sendSystemMessage(Component.translatable("pokemarket.msg." + chave, produto));
    }

    private static Component nome(AnuncioItem p) {
        return p.ehPokemon() ? Component.literal(p.rotulo()) : p.modelo().getHoverName();
    }

    // ---------- o que o jogador ve ----------

    private static void enviar(ServerPlayer jogador, boolean abrir, Aba aba, Visao v, Resultado r, UUID foco) {
        MercadoData dados = MercadoData.de(jogador.server);
        Sessoes.completarFichas(jogador, dados);
        RegrasLeilao regras = Config.regrasLeilao();
        UUID eu = jogador.getUUID();
        long agora = System.currentTimeMillis();
        Loja loja = Sessoes.lojaAqui(jogador, dados);
        boolean cria = Permissao.ANUNCIOS.tem(jogador, loja);
        int porPagina = v.filtro().porPagina();
        List<LinhaLeilao> linhas = List.of();
        List<LinhaFim> historico = List.of();
        int total = 0;
        if (aba == Aba.HISTORICO) {
            List<LeilaoEncerrado> achados = dados.leiloesEncerrados().stream().filter(e -> mostra(e, v.passado(), eu))
                    .toList();
            total = achados.size();
            historico = pagina(achados, v, porPagina).stream().map(e -> linhaFim(dados, e)).toList();
        } else if (aba != Aba.CRIAR) {
            List<Leilao> achados = dados.leiloes().stream().filter(l -> l.fim() > agora && switch (aba) {
                case PARTICIPO -> l.participantes().contains(eu);
                case MEUS -> l.vendedor().equals(eu) || (cria && loja.id().equals(l.produto().loja()));
                default -> passa(dados, l, v, agora);
            }).sorted(ordem(v.ordem())).toList();
            total = achados.size();
            linhas = pagina(achados, v, porPagina).stream().map(l -> linha(dados, regras, l, eu, agora)).toList();
        }
        Leilao visto = dados.leilao(foco);
        int paginas = Math.max(1, (total + porPagina - 1) / porPagina);
        PacketDistributor.sendToPlayer(jogador, new Estado(abrir, aba, dados.carteiras().saldo(eu),
                cria ? loja.nome() : "", regras.taxaPorcento(), regras.imediato(),
                lojas(jogador, dados).size() > (cria ? 1 : 0), regras.horas(), linhas,
                Math.min(v.filtro().pagina(), paginas - 1), paginas,
                visto == null || visto.fim() <= agora ? List.of() : List.of(linha(dados, regras, visto, eu, agora)),
                aba == Aba.CRIAR && cria ? Sessoes.vendaveis(jogador, dados, loja) : List.of(), historico, r));
    }

    private static <T> List<T> pagina(List<T> todos, Visao v, int porPagina) {
        int ultima = Math.max(0, (todos.size() - 1) / porPagina);
        return todos.stream().skip((long) Math.min(v.filtro().pagina(), ultima) * porPagina).limit(porPagina).toList();
    }

    /** O texto da pesquisa acha o produto, a loja ou o vendedor (se ele nao estiver oculto). */
    private static boolean passa(MercadoData dados, Leilao l, Visao v, long agora) {
        if (v.soImediato() && l.imediato() <= 0 || v.acabando() && l.fim() - agora > UMA_HORA) return false;
        AnuncioItem p = l.produto();
        if (!v.filtro().extra().aceita(p, l.preco(), Config.raridade())) return false;
        String texto = v.filtro().busca().trim().toLowerCase(Locale.ROOT);
        EstadoPayload.Linha linha = Sessoes.linha(dados, p, AcaoPayload.SEM_ALVO);
        return v.filtro().combina(p) || linha.loja().toLowerCase(Locale.ROOT).contains(texto)
                || linha.vendedor().toLowerCase(Locale.ROOT).contains(texto);
    }

    private static Comparator<Leilao> ordem(LeilaoPayloads.Ordem o) {
        return switch (o) {
            case ACABANDO -> Comparator.comparingLong(Leilao::fim);
            case RECENTES -> Comparator.comparingLong(Leilao::inicio).reversed();
            case MENOR_PRECO -> Comparator.comparingLong(Leilao::preco);
            case MAIOR_PRECO -> Comparator.comparingLong(Leilao::preco).reversed();
        };
    }

    public static boolean mostra(LeilaoEncerrado e, Passado p, UUID eu) {
        return switch (p) {
            case TODOS -> true;
            case MEUS_LEILOES -> e.vendedor().equals(eu);
            case MEUS_LANCES -> e.participantes().contains(eu);
            case VENCI -> eu.equals(e.vencedor());
            case SEM_VENCEDOR -> e.vencedor() == null;
        };
    }

    private static LinhaLeilao linha(MercadoData dados, RegrasLeilao r, Leilao l, UUID eu, long agora) {
        EstadoPayload.Linha p = Sessoes.linha(dados, l.produto(), eu);
        return new LinhaLeilao(new EstadoPayload.Linha(p.id(), p.item(), p.quantidade(), l.preco(), p.vendedor(), p.loja(),
                p.meu(), p.pokemon(), p.numeros()), l.minimo(r.minimoPorcento()), r.imediato() ? l.imediato() : 0, l.fim() - agora,
                l.lances(), l.extensoes(), eu.equals(l.lider()));
    }

    private static LinhaFim linhaFim(MercadoData dados, LeilaoEncerrado e) {
        return new LinhaFim(e.imagem(), e.nome(), e.quantidade(), e.loja(),
                e.vencedor() == null ? "" : dados.nome(e.vencedor()), e.valor(), e.taxa(), e.quando(), e.lances(),
                e.extensoes(), e.motivo());
    }
}
