package br.riyu.pokemarket.data;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.economy.Carteiras;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.pokemonmarket.PokemonGuardado;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Vitrine;
import br.riyu.pokemarket.shops.Vitrines;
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
    }

    private final Carteiras carteiras = new Carteiras();
    private final Map<UUID, String> nomes = new HashMap<>();
    private final Map<UUID, AnuncioItem> anuncios = new LinkedHashMap<>();
    private final Map<UUID, SimpleContainer> estoques = new HashMap<>();
    private final Map<UUID, List<ItemStack>> entregas = new HashMap<>();
    private final Map<UUID, Deque<Registro>> historicos = new HashMap<>();
    private final Map<UUID, Totais> totais = new HashMap<>();
    private final Map<UUID, Loja> lojas = new LinkedHashMap<>();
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

    /** O estoque pertence ao jogador, nao ao bloco: vende com o chunk descarregado e nao se perde ao quebrar. */
    public SimpleContainer estoque(UUID jogador) {
        return estoques.computeIfAbsent(jogador, k -> new SimpleContainer(TAMANHO_ESTOQUE) {
            @Override
            public void setChanged() {
                super.setChanged();
                MercadoData.this.setDirty();
            }
        });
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

    /** Mais recente primeiro. */
    public List<Registro> historico(UUID jogador) {
        return List.copyOf(historicos.getOrDefault(jogador, new ArrayDeque<>()));
    }

    public Totais totais(UUID jogador) {
        return totais.getOrDefault(jogador, Totais.ZERO);
    }

    public void registrar(UUID jogador, Registro r, Regras regras) {
        Deque<Registro> d = historicos.computeIfAbsent(jogador, k -> new ArrayDeque<>());
        d.addFirst(r);
        while (d.size() > regras.maxHistorico()) d.removeLast();
        if (r.tipo() == Registro.Tipo.VENDA) {
            Totais t = totais(jogador);
            totais.put(jogador, new Totais(t.faturamento() + r.valor() + r.taxa(), t.taxas() + r.taxa(),
                    t.vendas() + 1));
        }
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

    /** Balcao colocado: reabre uma loja do dono que ficou sem balcao, com o mesmo brasao, ou cria uma nova. */
    public Loja abrirLoja(UUID dono, String dimensao, BlockPos pos) {
        Loja l = lojas.values().stream().filter(x -> x.pos() == null && x.dono().equals(dono)).findFirst()
                .orElseGet(() -> new Loja(UUID.randomUUID(), dono, "Loja de " + nome(dono), "", null, "guilda"));
        l = l.em(dimensao, pos.immutable());
        salvarLoja(l);
        // Anuncios feitos antes de o dono ter um balcao passam a ser desta loja.
        for (AnuncioItem a : List.copyOf(anuncios.values())) {
            if (a.loja() == null && a.vendedor().equals(dono)) salvarAnuncio(a.naLoja(l.id()));
        }
        return l;
    }

    /** Balcao removido: a loja fica guardada para o dono montar em outro lugar. */
    public void fecharLoja(String dimensao, BlockPos pos) {
        Loja l = lojaEm(dimensao, pos);
        if (l != null) salvarLoja(l.em("", null));
    }

    /** Loja em que um anuncio feito neste balcao entra: a do proprio balcao, uma por perto, ou qualquer uma dele. */
    public UUID lojaPara(UUID vendedor, String dimensao, BlockPos balcao) {
        Loja l = lojaEm(dimensao, balcao);
        if (l == null || !l.dono().equals(vendedor)) l = lojaPerto(vendedor, dimensao, balcao);
        if (l == null) {
            l = lojas.values().stream().filter(x -> x.dono().equals(vendedor)).findFirst().orElse(null);
        }
        return l == null ? null : l.id();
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
            if (l.pos() == null || !l.dono().equals(dono) || !l.dimensao().equals(dimensao)) continue;
            double d = l.pos().distSqr(pos);
            if (d <= 32 * 32 && (melhor == null || d < melhor.pos().distSqr(pos))) melhor = l;
        }
        return melhor;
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
            t.putLong("Faturamento", totais(id).faturamento());
            t.putLong("Taxas", totais(id).taxas());
            t.putLong("Vendas", totais(id).vendas());
            SimpleContainer estoque = estoques.get(id);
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
            ListTag historico = new ListTag();
            for (Registro r : historicos.getOrDefault(id, new ArrayDeque<>())) historico.add(r.salvar());
            t.put("Historico", historico);
            jogadores.add(t);
        });
        tag.put("Jogadores", jogadores);

        ListTag lista = new ListTag();
        for (AnuncioItem a : anuncios.values()) {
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
            }
            lista.add(t);
        }
        for (CompoundTag o : orfaos) lista.add(o.copy());
        tag.put("Anuncios", lista);
        ListTag lojasTag = new ListTag();
        for (Loja l : lojas.values()) lojasTag.add(l.salvar());
        tag.put("Lojas", lojasTag);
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
            d.totais.put(id, new Totais(t.getLong("Faturamento"), t.getLong("Taxas"), t.getLong("Vendas")));
            if (t.contains("Estoque")) {
                ContainerHelper.loadAllItems(t.getCompound("Estoque"), d.estoque(id).getItems(), registros);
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
            ListTag historico = t.getList("Historico", Tag.TAG_COMPOUND);
            Deque<Registro> h = new ArrayDeque<>();
            for (int j = 0; j < historico.size(); j++) h.addLast(Registro.carregar(historico.getCompound(j)));
            d.historicos.put(id, h);
        }
        ListTag lista = tag.getList("Anuncios", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag t = lista.getCompound(i);
            ItemStack item = ItemStack.parseOptional(registros, t.getCompound("Item"));
            if (item.isEmpty()) {
                PokeMarket.LOG.warn("[pokemarket] anuncio com item desconhecido guardado: {}", t);
                d.orfaos.add(t.copy());
                continue;
            }
            AnuncioItem a = new AnuncioItem(t.getUUID("Id"), t.getUUID("Vendedor"),
                    t.hasUUID("Loja") ? t.getUUID("Loja") : null, item, t.getInt("Quantidade"), t.getLong("Preco"),
                    t.getLong("CriadoEm"), t.contains("Pokemon") ? t.getCompound("Pokemon") : null, t.getString("Rotulo"));
            d.anuncios.put(a.id(), a);
        }
        ListTag lojasTag = tag.getList("Lojas", Tag.TAG_COMPOUND);
        for (int i = 0; i < lojasTag.size(); i++) {
            Loja l = Loja.carregar(lojasTag.getCompound(i));
            // Lojas da 1.0.2 ainda nao tinham nome.
            if (l.nome().isEmpty()) l = l.comNome("Loja de " + d.nome(l.dono()));
            d.lojas.put(l.id(), l);
        }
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
