package br.riyu.pokemarket.data;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.economy.Carteiras;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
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
            lista.add(t);
        }
        for (CompoundTag o : orfaos) lista.add(o.copy());
        tag.put("Anuncios", lista);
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
            AnuncioItem a = new AnuncioItem(t.getUUID("Id"), t.getUUID("Vendedor"), item, t.getInt("Quantidade"),
                    t.getLong("Preco"), t.getLong("CriadoEm"));
            d.anuncios.put(a.id(), a);
        }
        return d;
    }
}
