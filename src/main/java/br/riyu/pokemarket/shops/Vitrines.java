package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.network.VitrinePayloads;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Regras das vitrines: limite por jogador, o que cada uma pode mostrar e quem pode mudar. */
public final class Vitrines {
    private record Edicao(UUID vitrine, String dimensao, BlockPos perto) {}

    private static final Map<UUID, Edicao> EDITANDO = new HashMap<>();

    private Vitrines() {}

    public static void encerrar(UUID jogador) {
        EDITANDO.remove(jogador);
    }

    /** Dono, ou funcionario com permissao de vitrines na loja a que ela pertence. */
    public static boolean podeMudar(ServerPlayer jogador, MercadoData dados, Vitrine v) {
        Loja loja = v.loja() == null ? null : dados.loja(v.loja());
        return loja == null ? Brasoes.podeEditar(jogador, v.dono()) : Permissao.VITRINES.tem(jogador, loja);
    }

    // ---------- registro e limite ----------

    /** Vitrines guardadas contam para o limite, entao recolher uma nao abre espaco para passar dele. */
    public static boolean podeColocar(MercadoData dados, UUID dono, int maximo) {
        List<Vitrine> minhas = dados.vitrinesDe(dono);
        long colocadas = minhas.stream().filter(Vitrine::colocada).count();
        return colocadas < maximo && (colocadas < minhas.size() || minhas.size() < maximo);
    }

    /** Usa de novo uma vitrine guardada, com a configuracao dela, ou registra outra. Null se passou do limite. */
    public static Vitrine colocar(MercadoData dados, UUID dono, String dimensao, BlockPos pos, int maximo) {
        if (!podeColocar(dados, dono, maximo)) return null;
        List<Vitrine> minhas = dados.vitrinesDe(dono);
        Loja loja = dados.lojaPerto(dono, dimensao, pos);
        // Prefere uma guardada que ja era desta loja.
        Vitrine v = minhas.stream().filter(x -> !x.colocada()).min(Comparator.comparing(
                x -> loja == null || !loja.id().equals(x.loja()))).orElseGet(() -> new Vitrine(
                UUID.randomUUID(), dono, null, nomeLivre(minhas), "", null, true, Vitrine.SEM_PRODUTOS));
        v = v.em(loja == null ? null : loja.id(), dimensao, pos.immutable());
        dados.salvarVitrine(v);
        return v;
    }

    private static String nomeLivre(List<Vitrine> minhas) {
        int n = 1;
        while (true) {
            String nome = "Vitrine " + n++;
            if (minhas.stream().noneMatch(v -> v.nome().equals(nome))) return nome;
        }
    }

    public static void guardar(MercadoData dados, UUID id, String dimensao, BlockPos pos) {
        Vitrine v = dados.vitrine(id);
        if (v != null && v.fica(dimensao, pos)) dados.salvarVitrine(v.em(v.loja(), "", null));
    }

    // ---------- o que aparece ----------

    /** So anuncio ativo, do mesmo dono e da mesma loja. Qualquer outra coisa nunca aparece. */
    public static boolean permitido(Vitrine v, AnuncioItem a) {
        return a != null && a.quantidade() > 0 && a.vendedor().equals(v.dono()) && v.loja() != null
                && v.loja().equals(a.loja());
    }

    /** Em cima so Pokemon, embaixo so itens. */
    private static boolean cabe(int lugar, AnuncioItem a) {
        return (lugar == Vitrine.LUGAR_POKEMON) == a.ehPokemon();
    }

    /** Leva produtos de uma vitrine antiga para os lugares certos; o que nao couber sai so da vitrine. */
    public static List<UUID> arrumar(MercadoData dados, List<UUID> antigos) {
        List<UUID> produtos = new ArrayList<>(Vitrine.SEM_PRODUTOS);
        for (UUID id : antigos) {
            AnuncioItem a = dados.anuncio(id);
            for (int i = 0; a != null && i < Vitrine.LUGARES; i++) {
                if (cabe(i, a) && produtos.get(i).equals(Vitrine.VAZIO)) {
                    produtos.set(i, id);
                    break;
                }
            }
        }
        return List.copyOf(produtos);
    }

    /** Sempre 4 posicoes; null nos lugares vazios. */
    public static List<AnuncioItem> visiveis(MercadoData dados, Vitrine v) {
        List<AnuncioItem> lista = new ArrayList<>();
        for (int i = 0; i < Vitrine.LUGARES; i++) {
            AnuncioItem a = v == null || !v.ativa() ? null : dados.anuncio(v.produtos().get(i));
            lista.add(a != null && dados.aVenda(a) && permitido(v, a) && cabe(i, a) ? a : null);
        }
        return lista;
    }

    /** Aceita so o que pode aparecer; repetidos e ids estranhos viram lugar vazio. */
    public static Vitrine aplicar(MercadoData dados, Vitrine v, String nome, boolean ativa, List<UUID> pedidos) {
        List<UUID> produtos = new ArrayList<>(Vitrine.SEM_PRODUTOS);
        for (int i = 0; i < Vitrine.LUGARES && i < pedidos.size(); i++) {
            UUID id = pedidos.get(i);
            AnuncioItem a = dados.anuncio(id);
            if (permitido(v, a) && cabe(i, a) && !produtos.contains(id)) produtos.set(i, id);
        }
        String limpo = Loja.limparNome(nome, Vitrine.MAX_NOME);
        Vitrine nova = v.com(limpo.isEmpty() ? v.nome() : limpo, ativa, List.copyOf(produtos));
        dados.salvarVitrine(nova);
        return nova;
    }

    // ---------- pedidos dos jogadores ----------

    public static void configurar(ServerPlayer jogador, UUID id, BlockPos perto) {
        MercadoData dados = MercadoData.de(jogador.server);
        Vitrine v = dados.vitrine(id);
        if (v == null || !podeMudar(jogador, dados, v)) {
            avisar(jogador, "sem_permissao_loja");
            return;
        }
        // O balcao pode ter sido montado depois da vitrine.
        if (v.colocada() && (v.loja() == null || dados.loja(v.loja()) == null)) {
            Loja loja = dados.lojaPerto(v.dono(), v.dimensao(), v.pos());
            if (loja != null) {
                v = v.em(loja.id(), v.dimensao(), v.pos());
                dados.salvarVitrine(v);
            }
        }
        if (v.loja() == null) {
            avisar(jogador, "sem_loja");
            return;
        }
        Vitrine atual = v;
        UUID eu = jogador.getUUID();
        EDITANDO.put(jogador.getUUID(), new Edicao(id, Brasoes.dimensao(jogador), perto.immutable()));
        PacketDistributor.sendToPlayer(jogador, new VitrinePayloads.Configurar(id, v.nome(), v.ativa(), v.produtos(),
                dados.loja(v.loja()).nome(), Brasoes.podeEditar(jogador, v.dono()) && proximaLoja(dados, v) != null,
                dados.anuncios().stream().filter(a -> permitido(atual, a))
                        .map(a -> Sessoes.linha(dados, a, eu)).toList()));
    }

    /** Outra loja do mesmo dono, com balcao, na dimensao da vitrine. Null se so ha uma. */
    private static Loja proximaLoja(MercadoData dados, Vitrine v) {
        List<Loja> lojas = dados.lojasDe(v.dono()).stream().filter(l -> l.id().equals(v.loja())
                || (l.pos() != null && !l.excluindo() && (!v.colocada() || l.dimensao().equals(v.dimensao())))).toList();
        if (lojas.size() < 2) return null;
        int atual = -1;
        for (int i = 0; i < lojas.size(); i++) if (lojas.get(i).id().equals(v.loja())) atual = i;
        return lojas.get((atual + 1) % lojas.size());
    }

    /** Muda a vitrine de loja. A selecao comeca vazia, porque uma loja nunca mostra produto de outra. */
    public static void trocarLoja(ServerPlayer jogador, UUID id, BlockPos perto) {
        MercadoData dados = MercadoData.de(jogador.server);
        Vitrine v = dados.vitrine(id);
        if (v == null || !Brasoes.podeEditar(jogador, v.dono()) || !podeMudar(jogador, dados, v)) {
            avisar(jogador, "sem_permissao_loja");
            return;
        }
        Loja nova = proximaLoja(dados, v);
        if (nova == null) return;
        v = v.em(nova.id(), v.dimensao(), v.pos()).com(v.nome(), v.ativa(), Vitrine.SEM_PRODUTOS);
        dados.salvarVitrine(v);
        atualizarBloco(jogador, dados, v);
        configurar(jogador, id, perto);
    }

    public static void salvar(ServerPlayer jogador, VitrinePayloads.Salvar p) {
        Edicao e = EDITANDO.get(jogador.getUUID());
        if (e == null || !e.vitrine().equals(p.vitrine()) || !e.dimensao().equals(Brasoes.dimensao(jogador))
                || !jogador.canInteractWithBlock(e.perto(), 4.0)) {
            avisar(jogador, "longe_vitrine");
            return;
        }
        MercadoData dados = MercadoData.de(jogador.server);
        Vitrine v = dados.vitrine(p.vitrine());
        if (v == null || !podeMudar(jogador, dados, v)) {
            avisar(jogador, "sem_permissao_loja");
            return;
        }
        atualizarBloco(jogador, dados, aplicar(dados, v, p.nome(), p.ativa(), p.produtos()));
        avisar(jogador, "vitrine_salva");
    }

    public static Resultado alternar(ServerPlayer jogador, MercadoData dados, UUID id) {
        Vitrine v = dados.vitrine(id);
        if (v == null || !podeMudar(jogador, dados, v)) return Resultado.erro("sem_permissao_loja");
        v = v.com(v.nome(), !v.ativa(), v.produtos());
        dados.salvarVitrine(v);
        atualizarBloco(jogador, dados, v);
        return Resultado.sucesso(v.ativa() ? "vitrine_ativada" : "vitrine_desativada");
    }

    /** So da para apagar o registro de uma vitrine que nao esta no mundo. */
    public static Resultado excluir(ServerPlayer jogador, MercadoData dados, UUID id) {
        Vitrine v = dados.vitrine(id);
        if (v == null || !podeMudar(jogador, dados, v)) return Resultado.erro("sem_permissao_loja");
        if (v.colocada()) return Resultado.erro("vitrine_colocada");
        dados.excluirVitrine(id);
        return Resultado.sucesso("vitrine_excluida");
    }

    /** Consulta do visitante. "abrir" false so atualiza a tela que ja esta aberta. */
    public static void mostrar(ServerPlayer jogador, BlockPos pos, boolean abrir) {
        MercadoData dados = MercadoData.de(jogador.server);
        Sessoes.completarFichas(jogador, dados);
        Vitrine v = jogador.level().getBlockEntity(pos) instanceof MostruarioBlockEntity m ? m.registro(dados) : null;
        if (v == null || !v.ativa()) {
            if (abrir) avisar(jogador, "vitrine_fechada");
            else PacketDistributor.sendToPlayer(jogador, new VitrinePayloads.Ver(false, "", "", List.of()));
            return;
        }
        Loja loja = v.loja() == null ? null : dados.loja(v.loja());
        UUID eu = jogador.getUUID();
        PacketDistributor.sendToPlayer(jogador, new VitrinePayloads.Ver(abrir, v.nome(),
                loja == null ? dados.nome(v.dono()) : loja.nome(), visiveis(dados, v).stream()
                .filter(a -> a != null).map(a -> Sessoes.linha(dados, a, eu)).toList()));
    }

    private static void atualizarBloco(ServerPlayer jogador, MercadoData dados, Vitrine v) {
        if (!v.colocada()) return;
        for (ServerLevel mundo : jogador.server.getAllLevels()) {
            if (mundo.dimension().location().toString().equals(v.dimensao()) && mundo.isLoaded(v.pos())
                    && mundo.getBlockEntity(v.pos()) instanceof MostruarioBlockEntity m) m.atualizar(dados);
        }
    }

    public static int maximo() {
        return Config.maxVitrines();
    }

    private static void avisar(ServerPlayer jogador, String chave) {
        jogador.displayClientMessage(Component.translatable("pokemarket.msg." + chave), true);
    }
}
