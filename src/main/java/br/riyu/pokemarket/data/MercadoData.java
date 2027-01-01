package br.riyu.pokemarket.data;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.auction.LeilaoEncerrado;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.economy.Carteiras;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.pokemonmarket.FichaPokemon;
import br.riyu.pokemarket.pokemonmarket.PokemonGuardado;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Vitrine;
import br.riyu.pokemarket.shops.Vitrines;
import br.riyu.pokemarket.storage.Armazem;
import br.riyu.pokemarket.transactions.Registro;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** Tudo que o mod guarda, em um unico arquivo: data/pokemarket.dat na pasta do mundo. */
public class MercadoData extends SavedData {
    public static final int TAMANHO_ESTOQUE = 54;
    private static final int VERSAO = 1;

    /** Totais do livro-caixa, que continuam certos mesmo depois que o historico antigo e apagado. */
    public record Totais(long faturamento, long taxas, long vendas) {
        public static final Totais ZERO = new Totais(0, 0, 0);

        Totais mais(Totais o) {
            return new Totais(faturamento + o.faturamento, taxas + o.taxas, vendas + o.vendas);
        }

        CompoundTag salvar() {
            CompoundTag t = new CompoundTag();
            t.putLong("Faturamento", faturamento);
            t.putLong("Taxas", taxas);
            t.putLong("Vendas", vendas);
            return t;
        }

        static Totais carregar(CompoundTag t) {
            return new Totais(t.getLong("Faturamento"), t.getLong("Taxas"), t.getLong("Vendas"));
        }
    }

    private record Lugar(String dimensao, BlockPos pos) {}

    private final Carteiras carteiras = new Carteiras();
    private final Map<UUID, String> nomes = new HashMap<>();
    private final Map<UUID, AnuncioItem> anuncios = new LinkedHashMap<>();
    /** Por loja. */
    private final Map<UUID, SimpleContainer> estoques = new HashMap<>();
    /** Por jogador, de quem usou o estoque ate a 1.1 e ainda nao tem loja. Ver adotar. */
    private final Map<UUID, SimpleContainer> estoquesAntigos = new HashMap<>();
    private final Map<UUID, List<ItemStack>> entregas = new HashMap<>();
    private final Map<UUID, Deque<Registro>> historicos = new HashMap<>();
    /** Livro-caixa de cada loja. */
    private final Map<UUID, Deque<Registro>> vendas = new HashMap<>();
    private final Map<UUID, Totais> totais = new HashMap<>();
    private final Map<UUID, Loja> lojas = new LinkedHashMap<>();
    private final Map<UUID, Loja> encerradas = new LinkedHashMap<>();
    private final Map<UUID, Leilao> leiloes = new LinkedHashMap<>();
    private final List<CompoundTag> leiloesOrfaos = new ArrayList<>();
    private final Deque<LeilaoEncerrado> encerrados = new ArrayDeque<>();
    private final Map<Lugar, UUID> balcoes = new HashMap<>();
    private final Map<UUID, Vitrine> vitrines = new LinkedHashMap<>();
    private final Map<UUID, List<PokemonGuardado>> pokemons = new HashMap<>();
    /** Anuncios de itens que nao existem mais (mod removido). Ficam guardados para voltar se o mod voltar. */
    private final List<CompoundTag> orfaos = new ArrayList<>();

    public static MercadoData de(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(MercadoData::new, MercadoData::carregar), "pokemarket");
    }

    public Carteiras carteiras() {
        return carteiras;
    }

    /** Registra o nome atual e cria a carteira com o saldo inicial na primeira vez. */
    public void conhecer(UUID jogador, String nome, Regras regras) {
        nomes.put(jogador, nome);
        if (!carteiras.existe(jogador)) carteiras.definir(jogador, regras.saldoInicial());
        setDirty();
    }

    public String nome(UUID jogador) {
        return nomes.getOrDefault(jogador, "?");
    }

    public UUID procurar(String nome) {
        for (Map.Entry<UUID, String> e : nomes.entrySet()) if (e.getValue().equalsIgnoreCase(nome)) return e.getKey();
        return null;
    }

    public Collection<AnuncioItem> anuncios() {
        return Collections.unmodifiableCollection(anuncios.values());
    }

    public AnuncioItem anuncio(UUID id) {
        return anuncios.get(id);
    }

    public void salvarAnuncio(AnuncioItem a) {
        anuncios.put(a.id(), a);
        setDirty();
    }

    public void removerAnuncio(UUID id) {
        anuncios.remove(id);
        // Anuncio encerrado sai de todas as vitrines.
        for (Vitrine v : List.copyOf(vitrines.values())) {
            if (!v.produtos().contains(id)) continue;
            salvarVitrine(v.com(v.nome(), v.ativa(),
                    v.produtos().stream().map(p -> p.equals(id) ? Vitrine.VAZIO : p).toList()));
        }
        setDirty();
    }

    /** O estoque pertence a loja, nao ao bloco: vende com o chunk descarregado e nao se perde ao quebrar. */
    public SimpleContainer estoque(UUID loja) {
        return estoques.computeIfAbsent(loja, k -> novoEstoque());
    }

    private SimpleContainer novoEstoque() {
        return new SimpleContainer(TAMANHO_ESTOQUE) {
            @Override
            public void setChanged() {
                super.setChanged();
                MercadoData.this.setDirty();
            }
        };
    }

    public List<ItemStack> entregas(UUID jogador) {
        return entregas.computeIfAbsent(jogador, k -> new ArrayList<>());
    }

    public void entregar(UUID jogador, ItemStack modelo, int quantidade) {
        int max = modelo.getMaxStackSize();
        for (int falta = quantidade; falta > 0; falta -= max) {
            entregas(jogador).add(modelo.copyWithCount(Math.min(falta, max)));
        }
        setDirty();
    }

    /** Movimentacoes da carteira do jogador, mais recente primeiro. As vendas ficam no livro da loja. */
    public List<Registro> historico(UUID jogador) {
        return List.copyOf(historicos.getOrDefault(jogador, new ArrayDeque<>()));
    }

    public List<Registro> vendas(UUID loja) {
        return List.copyOf(vendas.getOrDefault(loja, new ArrayDeque<>()));
    }

    public Totais totais(UUID loja) {
        return totais.getOrDefault(loja, Totais.ZERO);
    }

    public void registrar(UUID jogador, Registro r, Regras regras) {
        anotar(historicos, jogador, r, regras.maxHistorico());
    }

    /** Venda de um anuncio sem loja (de versoes antigas) vai para o dono e entra na loja quando ele montar uma. */
    public void registrarVenda(AnuncioItem a, Registro r, Regras regras) {
        UUID livro = a.loja() != null ? a.loja() : a.vendedor();
        anotar(a.loja() != null ? vendas : historicos, livro, r, regras.maxHistorico());
        totais.put(livro, totais(livro).mais(new Totais(r.valor() + r.taxa(), r.taxa(), 1)));
    }

    private void anotar(Map<UUID, Deque<Registro>> onde, UUID chave, Registro r, int maximo) {
        Deque<Registro> d = onde.computeIfAbsent(chave, k -> new ArrayDeque<>());
        d.addFirst(r);
        while (d.size() > maximo) d.removeLast();
        setDirty();
    }

    public Collection<Loja> lojas() {
        return Collections.unmodifiableCollection(lojas.values());
    }

    public Loja loja(UUID id) {
        return lojas.get(id);
    }

    public void salvarLoja(Loja l) {
        lojas.put(l.id(), l);
        setDirty();
    }

    public Loja lojaEm(String dimensao, BlockPos pos) {
        for (Loja l : lojas.values()) if (pos.equals(l.pos()) && l.dimensao().equals(dimensao)) return l;
        return null;
    }

    /** Loja com este nome, sem diferenciar maiusculas. */
    public Loja lojaChamada(String nome) {
        return lojas.values().stream().filter(l -> l.nome().equalsIgnoreCase(nome)).findFirst().orElse(null);
    }

    /** Lojas ja excluidas, guardadas so para consulta. */
    public Collection<Loja> encerradas() {
        return Collections.unmodifiableCollection(encerradas.values());
    }

    /** Tira a loja das ativas. Vendas e totais continuam guardados com ela. */
    public void arquivar(Loja encerrada) {
        lojas.remove(encerrada.id());
        estoques.remove(encerrada.id());
        encerradas.put(encerrada.id(), encerrada);
        setDirty();
    }

    /** Balcao sem loja: guarda quem o colocou, para mais ninguem usar. */
    public void balcaoLivre(String dimensao, BlockPos pos, UUID dono) {
        balcoes.put(new Lugar(dimensao, pos.immutable()), dono);
        setDirty();
    }

    public void esquecerBalcao(String dimensao, BlockPos pos) {
        balcoes.remove(new Lugar(dimensao, pos));
        setDirty();
    }

    public UUID donoDoBalcao(String dimensao, BlockPos pos) {
        return balcoes.get(new Lugar(dimensao, pos));
    }

    public List<AnuncioItem> anunciosDa(UUID loja) {
        return anuncios.values().stream().filter(a -> loja.equals(a.loja())).toList();
    }

    public Collection<Leilao> leiloes() {
        return Collections.unmodifiableCollection(leiloes.values());
    }

    public Leilao leilao(UUID id) {
        return leiloes.get(id);
    }

    public List<Leilao> leiloesDa(UUID loja) {
        return leiloes.values().stream().filter(l -> loja.equals(l.produto().loja())).toList();
    }

    public void salvarLeilao(Leilao l) {
        leiloes.put(l.id(), l);
        setDirty();
    }

    public void removerLeilao(UUID id) {
        leiloes.remove(id);
        setDirty();
    }

    /** Mais recente primeiro. */
    public Collection<LeilaoEncerrado> leiloesEncerrados() {
        return Collections.unmodifiableCollection(encerrados);
    }

    public void arquivarLeilao(LeilaoEncerrado e, int maximo) {
        encerrados.addFirst(e);
        while (encerrados.size() > maximo) encerrados.removeLast();
        setDirty();
    }

    public List<Vitrine> vitrinesDaLoja(UUID loja) {
        return vitrines.values().stream().filter(v -> loja.equals(v.loja())).toList();
    }

    public List<Loja> lojasDe(UUID dono) {
        return lojas.values().stream().filter(l -> l.dono().equals(dono)).toList();
    }

    /** Ate a 1.1, estoque, vendas e totais eram do jogador. Passam para a loja sem perder nem copiar nada. */
    public void adotar(Loja l) {
        UUID dono = l.dono();
        for (AnuncioItem a : List.copyOf(anuncios.values())) {
            if (a.loja() == null && a.vendedor().equals(dono)) salvarAnuncio(a.naLoja(l.id()));
        }
        SimpleContainer antigo = estoquesAntigos.remove(dono);
        if (antigo != null) {
            for (ItemStack s : antigo.getItems()) {
                if (!s.isEmpty()) entregar(dono, s, Armazem.guardar(estoque(l.id()), s, s.getCount()));
            }
        }
        Totais t = totais.remove(dono);
        if (t != null) totais.put(l.id(), totais(l.id()).mais(t));
        Deque<Registro> meus = historicos.get(dono);
        if (meus != null) {
            Deque<Registro> livro = vendas.computeIfAbsent(l.id(), k -> new ArrayDeque<>());
            for (Registro r : List.copyOf(meus)) if (r.tipo() == Registro.Tipo.VENDA) livro.addLast(r);
            meus.removeIf(r -> r.tipo() == Registro.Tipo.VENDA);
        }
        setDirty();
    }

    /** Anuncio que pode aparecer e ser comprado agora. */
    public boolean aVenda(AnuncioItem a) {
        Loja l = a == null || a.loja() == null ? null : lojas.get(a.loja());
        return a != null && (a.loja() == null || (l != null && l.aberta() && !l.excluindo()));
    }

    /** Balcao removido: a loja fica guardada para o dono montar em outro lugar. */
    public void fecharLoja(String dimensao, BlockPos pos) {
        Loja l = lojaEm(dimensao, pos);
        if (l != null) salvarLoja(l.em("", null));
        esquecerBalcao(dimensao, pos);
    }

    public String nomeLoja(AnuncioItem a) {
        Loja l = a.loja() == null ? null : lojas.get(a.loja());
        return l == null ? nome(a.vendedor()) : l.nome();
    }

    public Vitrine vitrine(UUID id) {
        return id == null ? null : vitrines.get(id);
    }

    public List<Vitrine> vitrinesDe(UUID dono) {
        return vitrines.values().stream().filter(v -> v.dono().equals(dono)).toList();
    }

    public void salvarVitrine(Vitrine v) {
        vitrines.put(v.id(), v);
        setDirty();
    }

    public void excluirVitrine(UUID id) {
        vitrines.remove(id);
        setDirty();
    }

    /** Pokemon comprados ou recolhidos que esperam vaga no time ou no PC. */
    public List<PokemonGuardado> pokemons(UUID jogador) {
        return pokemons.computeIfAbsent(jogador, k -> new ArrayList<>());
    }

    /** Quantas coisas esperam na Caixa de Entregas, somando itens e Pokemon. */
    public int esperando(UUID jogador) {
        return entregas(jogador).stream().mapToInt(ItemStack::getCount).sum() + pokemons(jogador).size();
    }

    /** Coloca o produto de um anuncio na fila de entregas, seja item ou Pokemon. */
    public void entregarAnuncio(UUID jogador, AnuncioItem a, int quantidade) {
        if (a.ehPokemon()) {
            pokemons(jogador).add(new PokemonGuardado(a.pokemon(), a.rotulo()));
            setDirty();
        } else {
            entregar(jogador, a.modelo(), quantidade);
        }
    }

    /** A loja mais proxima desse dono, a ate 32 blocos. */
    public Loja lojaPerto(UUID dono, String dimensao, BlockPos pos) {
        Loja melhor = null;
        for (Loja l : lojas.values()) {
            if (l.pos() == null || l.excluindo() || !l.dono().equals(dono) || !l.dimensao().equals(dimensao)) continue;
            double d = l.pos().distSqr(pos);
            if (d <= 32 * 32 && (melhor == null || d < melhor.pos().distSqr(pos))) melhor = l;
        }
        return melhor;
    }

    private static CompoundTag salvarProduto(AnuncioItem a, HolderLookup.Provider registros) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", a.id());
        t.putUUID("Vendedor", a.vendedor());
        t.put("Item", a.modelo().save(registros));
        t.putInt("Quantidade", a.quantidade());
        t.putLong("Preco", a.precoUnitario());
        t.putLong("CriadoEm", a.criadoEm());
        if (a.loja() != null) t.putUUID("Loja", a.loja());
        if (a.ehPokemon()) {
            t.put("Pokemon", a.pokemon().copy());
            t.putString("Rotulo", a.rotulo());
            if (a.ficha() != null) t.put("Ficha", a.ficha().salvar());
        }
        return t;
    }

    /** Null se o item e de um mod que nao esta mais instalado. */
    private static AnuncioItem carregarProduto(CompoundTag t, HolderLookup.Provider registros) {
        ItemStack item = ItemStack.parseOptional(registros, t.getCompound("Item"));
        if (item.isEmpty()) return null;
        return new AnuncioItem(t.getUUID("Id"), t.getUUID("Vendedor"), t.hasUUID("Loja") ? t.getUUID("Loja") : null,
                item, t.getInt("Quantidade"), t.getLong("Preco"), t.getLong("CriadoEm"),
                t.contains("Pokemon") ? t.getCompound("Pokemon") : null, t.getString("Rotulo"),
                t.contains("Ficha") ? FichaPokemon.carregar(t.getCompound("Ficha")) : null);
    }

    private static CompoundTag salvarLeilao(Leilao l, HolderLookup.Provider registros) {
        CompoundTag t = new CompoundTag();
        t.put("Produto", salvarProduto(l.produto(), registros));
        t.putLong("Imediato", l.imediato());
        t.putLong("Inicio", l.inicio());
        t.putLong("Fim", l.fim());
        t.putInt("Extensoes", l.extensoes());
        t.putLong("Lance", l.lance());
        if (l.lider() != null) t.putUUID("Lider", l.lider());
        t.putInt("Lances", l.lances());
        t.put("Participantes", LeilaoEncerrado.salvarIds(l.participantes()));
        return t;
    }

    private void carregarLeilao(CompoundTag t, HolderLookup.Provider registros) {
        AnuncioItem p = carregarProduto(t.getCompound("Produto"), registros);
        UUID lider = t.hasUUID("Lider") ? t.getUUID("Lider") : null;
        if (p == null) {
            // O mod do produto saiu: o dinheiro volta ja, e o produto espera o mod voltar para ir ao dono.
            PokeMarket.LOG.warn("[pokemarket] leilao com item desconhecido guardado: {}", t);
            CompoundTag guardado = t.copy();
            if (lider != null) carteiras.devolver(lider, t.getLong("Lance"));
            guardado.remove("Lider");
            guardado.putLong("Lance", 0);
            guardado.putInt("Lances", 0);
            leiloesOrfaos.add(guardado);
            setDirty();
            return;
        }
        leiloes.put(p.id(), new Leilao(p, t.getLong("Imediato"), t.getLong("Inicio"), t.getLong("Fim"),
                t.getInt("Extensoes"), t.getLong("Lance"), lider, t.getInt("Lances"),
                LeilaoEncerrado.carregarIds(t.getList("Participantes", Tag.TAG_COMPOUND))));
    }

    private static ListTag salvarRegistros(Deque<Registro> registros) {
        ListTag lista = new ListTag();
        if (registros != null) for (Registro r : registros) lista.add(r.salvar());
        return lista;
    }

    private static Deque<Registro> carregarRegistros(ListTag lista) {
        Deque<Registro> registros = new ArrayDeque<>();
        for (int i = 0; i < lista.size(); i++) registros.addLast(Registro.carregar(lista.getCompound(i)));
        return registros;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
        tag.putInt("Versao", VERSAO);
        ListTag jogadores = new ListTag();
        carteiras.todos().forEach((id, saldo) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id);
            t.putString("Nome", nome(id));
            t.putLong("Saldo", saldo);
            t.merge(totais(id).salvar());
            SimpleContainer estoque = estoquesAntigos.get(id);
            if (estoque != null) {
                t.put("Estoque", ContainerHelper.saveAllItems(new CompoundTag(), estoque.getItems(), registros));
            }
            ListTag fila = new ListTag();
            for (ItemStack s : entregas.getOrDefault(id, List.of())) if (!s.isEmpty()) fila.add(s.save(registros));
            t.put("Entregas", fila);
            ListTag guardados = new ListTag();
            for (PokemonGuardado p : pokemons.getOrDefault(id, List.of())) {
                CompoundTag g = new CompoundTag();
                g.put("Dados", p.dados().copy());
                g.putString("Especie", p.especie());
                guardados.add(g);
            }
            t.put("Pokemons", guardados);
            t.put("Historico", salvarRegistros(historicos.get(id)));
            jogadores.add(t);
        });
        tag.put("Jogadores", jogadores);

        ListTag lista = new ListTag();
        for (AnuncioItem a : anuncios.values()) lista.add(salvarProduto(a, registros));
        for (CompoundTag o : orfaos) lista.add(o.copy());
        tag.put("Anuncios", lista);
        ListTag lojasTag = new ListTag();
        for (Loja l : lojas.values()) {
            CompoundTag t = l.salvar();
            t.put("Estoque", ContainerHelper.saveAllItems(new CompoundTag(), estoque(l.id()).getItems(), registros));
            t.put("Totais", totais(l.id()).salvar());
            t.put("Vendas", salvarRegistros(vendas.get(l.id())));
            lojasTag.add(t);
        }
        tag.put("Lojas", lojasTag);
        ListTag arquivo = new ListTag();
        for (Loja l : encerradas.values()) {
            CompoundTag t = l.salvar();
            t.put("Totais", totais(l.id()).salvar());
            t.put("Vendas", salvarRegistros(vendas.get(l.id())));
            arquivo.add(t);
        }
        tag.put("Encerradas", arquivo);
        ListTag ativos = new ListTag();
        for (Leilao l : leiloes.values()) ativos.add(salvarLeilao(l, registros));
        for (CompoundTag o : leiloesOrfaos) ativos.add(o.copy());
        tag.put("Leiloes", ativos);
        ListTag fechados = new ListTag();
        for (LeilaoEncerrado e : encerrados) fechados.add(e.salvar(registros));
        tag.put("LeiloesEncerrados", fechados);
        ListTag livres = new ListTag();
        balcoes.forEach((lugar, dono) -> {
            CompoundTag t = new CompoundTag();
            t.putString("Dimensao", lugar.dimensao());
            t.putLong("Pos", lugar.pos().asLong());
            t.putUUID("Dono", dono);
            livres.add(t);
        });
        tag.put("Balcoes", livres);
        ListTag vitrinesTag = new ListTag();
        for (Vitrine v : vitrines.values()) vitrinesTag.add(v.salvar());
        tag.put("Vitrines", vitrinesTag);
        return tag;
    }

    public static MercadoData carregar(CompoundTag tag, HolderLookup.Provider registros) {
        MercadoData d = new MercadoData();
        ListTag jogadores = tag.getList("Jogadores", Tag.TAG_COMPOUND);
        for (int i = 0; i < jogadores.size(); i++) {
            CompoundTag t = jogadores.getCompound(i);
            UUID id = t.getUUID("Id");
            d.nomes.put(id, t.getString("Nome"));
            d.carteiras.definir(id, t.getLong("Saldo"));
            Totais antigos = Totais.carregar(t);
            if (!antigos.equals(Totais.ZERO)) d.totais.put(id, antigos);
            if (t.contains("Estoque")) {
                SimpleContainer antigo = d.novoEstoque();
                ContainerHelper.loadAllItems(t.getCompound("Estoque"), antigo.getItems(), registros);
                d.estoquesAntigos.put(id, antigo);
            }
            ListTag fila = t.getList("Entregas", Tag.TAG_COMPOUND);
            for (int j = 0; j < fila.size(); j++) {
                ItemStack s = ItemStack.parseOptional(registros, fila.getCompound(j));
                if (!s.isEmpty()) d.entregas(id).add(s);
            }
            ListTag guardados = t.getList("Pokemons", Tag.TAG_COMPOUND);
            for (int j = 0; j < guardados.size(); j++) {
                CompoundTag g = guardados.getCompound(j);
                d.pokemons(id).add(new PokemonGuardado(g.getCompound("Dados"), g.getString("Especie")));
            }
            d.historicos.put(id, carregarRegistros(t.getList("Historico", Tag.TAG_COMPOUND)));
        }
        ListTag lista = tag.getList("Anuncios", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag t = lista.getCompound(i);
            AnuncioItem a = carregarProduto(t, registros);
            if (a == null) {
                PokeMarket.LOG.warn("[pokemarket] anuncio com item desconhecido guardado: {}", t);
                d.orfaos.add(t.copy());
            } else {
                d.anuncios.put(a.id(), a);
            }
        }
        ListTag lojasTag = tag.getList("Lojas", Tag.TAG_COMPOUND);
        for (int i = 0; i < lojasTag.size(); i++) {
            CompoundTag t = lojasTag.getCompound(i);
            Loja l = Loja.carregar(t);
            // Lojas da 1.0.2 ainda nao tinham nome.
            if (l.nome().isEmpty()) l = l.comNome("Loja de " + d.nome(l.dono()));
            // Ate a 1.2 duas lojas podiam ter o mesmo nome.
            String nome = l.nome();
            for (int n = 2; d.lojaChamada(l.nome()) != null; n++) l = l.comNome(nome + " " + n);
            d.lojas.put(l.id(), l);
            ContainerHelper.loadAllItems(t.getCompound("Estoque"), d.estoque(l.id()).getItems(), registros);
            d.totais.put(l.id(), Totais.carregar(t.getCompound("Totais")));
            d.vendas.put(l.id(), carregarRegistros(t.getList("Vendas", Tag.TAG_COMPOUND)));
        }
        ListTag arquivo = tag.getList("Encerradas", Tag.TAG_COMPOUND);
        for (int i = 0; i < arquivo.size(); i++) {
            CompoundTag t = arquivo.getCompound(i);
            Loja l = Loja.carregar(t);
            d.encerradas.put(l.id(), l);
            d.totais.put(l.id(), Totais.carregar(t.getCompound("Totais")));
            d.vendas.put(l.id(), carregarRegistros(t.getList("Vendas", Tag.TAG_COMPOUND)));
        }
        ListTag ativos = tag.getList("Leiloes", Tag.TAG_COMPOUND);
        for (int i = 0; i < ativos.size(); i++) d.carregarLeilao(ativos.getCompound(i), registros);
        ListTag fechados = tag.getList("LeiloesEncerrados", Tag.TAG_COMPOUND);
        for (int i = 0; i < fechados.size(); i++) {
            d.encerrados.addLast(LeilaoEncerrado.carregar(fechados.getCompound(i), registros));
        }
        ListTag livres = tag.getList("Balcoes", Tag.TAG_COMPOUND);
        for (int i = 0; i < livres.size(); i++) {
            CompoundTag t = livres.getCompound(i);
            d.balcoes.put(new Lugar(t.getString("Dimensao"), BlockPos.of(t.getLong("Pos"))), t.getUUID("Dono"));
        }
        // Anuncio de um mod que voltou depois que a loja ja tinha sido excluida: devolve ao dono.
        for (AnuncioItem a : List.copyOf(d.anuncios.values())) {
            if (a.loja() == null || d.lojas.containsKey(a.loja())) continue;
            d.anuncios.remove(a.id());
            d.entregarAnuncio(a.vendedor(), a, a.quantidade());
        }
        // Mundo da 1.1: a primeira loja de cada dono recebe o que era dele.
        for (Loja l : List.copyOf(d.lojas.values())) d.adotar(l);
        ListTag vitrinesTag = tag.getList("Vitrines", Tag.TAG_COMPOUND);
        for (int i = 0; i < vitrinesTag.size(); i++) {
            Vitrine v = Vitrine.carregar(vitrinesTag.getCompound(i));
            if (v.produtos().size() > Vitrine.LUGARES) {
                v = v.com(v.nome(), v.ativa(), Vitrines.arrumar(d, v.produtos()));
            }
            d.vitrines.put(v.id(), v);
        }
        return d;
    }
}
