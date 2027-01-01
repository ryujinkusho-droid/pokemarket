package br.riyu.pokemarket.client;

import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.itemmarket.FiltroProduto.Especial;
import br.riyu.pokemarket.itemmarket.FiltroProduto.Mostrar;
import br.riyu.pokemarket.pokemonmarket.TipoPokemon;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Painel de filtros do mercado e dos leiloes. Ao fechar, volta para a tela de onde veio. */
class TelaFiltros extends Screen {
    private final Screen volta;
    private final Consumer<FiltroProduto> aplicar;
    private Mostrar mostrar;
    private Especial especial;
    private int tipos;
    private String nivelMin, nivelMax, precoMin, precoMax;
    private int x, y, w, h;

    TelaFiltros(Screen volta, FiltroProduto atual, Consumer<FiltroProduto> aplicar) {
        super(Component.translatable("pokemarket.titulo.filtros"));
        this.volta = volta;
        this.aplicar = aplicar;
        ler(atual);
    }

    private void ler(FiltroProduto f) {
        mostrar = f.mostrar();
        especial = f.especial();
        tipos = f.tipos();
        nivelMin = texto(f.nivelMin());
        nivelMax = texto(f.nivelMax());
        precoMin = texto(f.precoMin());
        precoMax = texto(f.precoMax());
    }

    private static String texto(long v) {
        return v == 0 ? "" : Long.toString(v);
    }

    private static long numero(String s) {
        return s.isEmpty() ? 0 : Long.parseLong(s);
    }

    private static String nome(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected void init() {
        w = Math.min(330, width - 12);
        h = Math.min(224, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        int meio = (w - 20) / 2;
        addRenderableWidget(new Botao(x + 8, y + 24, meio, 16, Produto.texto("mostrar." + nome(mostrar)), false, b -> {
            mostrar = Mostrar.values()[(mostrar.ordinal() + 1) % Mostrar.values().length];
            rebuildWidgets();
        }));
        addRenderableWidget(new Botao(x + 12 + meio, y + 24, meio, 16, Produto.texto("especial." + nome(especial)),
                especial != Especial.TODOS, b -> {
            especial = Especial.values()[(especial.ordinal() + 1) % Especial.values().length];
            rebuildWidgets();
        }));
        campo(x + 70, y + 46, 50, 3, nivelMin, s -> nivelMin = s);
        campo(x + 140, y + 46, 50, 3, nivelMax, s -> nivelMax = s);
        campo(x + 70, y + 66, 80, 13, precoMin, s -> precoMin = s);
        campo(x + 170, y + 66, 80, 13, precoMax, s -> precoMax = s);
        int coluna = (w - 16) / 6;
        for (TipoPokemon t : TipoPokemon.values()) {
            int i = t.ordinal();
            addRenderableWidget(new Botao(x + 8 + i % 6 * coluna, y + 102 + i / 6 * 18, coluna - 2, 16,
                    Produto.texto("tipo." + t.id()), (tipos & t.bit()) != 0, b -> {
                tipos ^= t.bit();
                rebuildWidgets();
            }));
        }
        addRenderableWidget(new Botao(x + 8, y + h - 24, 90, 16, Produto.texto("botao.limpar_filtros"), false, b -> {
            ler(FiltroProduto.NENHUM);
            rebuildWidgets();
        }));
        addRenderableWidget(new Botao(x + w - 98, y + h - 24, 90, 16, Produto.texto("botao.aplicar"), false, b -> {
            aplicar.accept(new FiltroProduto(mostrar, (int) numero(nivelMin), (int) numero(nivelMax), tipos,
                    numero(precoMin), numero(precoMax), especial));
            onClose();
        }));
    }

    private void campo(int cx, int cy, int largura, int max, String atual, Consumer<String> aoMudar) {
        EditBox e = new EditBox(font, cx, cy, largura, 16, title);
        e.setMaxLength(max);
        e.setFilter(s -> s.chars().allMatch(c -> c >= '0' && c <= '9'));
        e.setValue(atual);
        e.setResponder(aoMudar);
        addRenderableWidget(e);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
        renderTransparentBackground(g);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Cores.BORDA);
        g.fill(x, y, x + w, y + h, Cores.FUNDO);
        g.fill(x, y, x + w, y + 19, Cores.TOPO);
        g.fill(x, y + 19, x + w, y + 20, Cores.BORDA);
        g.drawString(font, title, x + 7, y + 6, Cores.BRANCO);
        g.drawString(font, Produto.texto("filtro_nivel"), x + 10, y + 50, Cores.BRANCO);
        g.drawString(font, "-", x + 128, y + 50, Cores.BRANCO);
        g.drawString(font, Produto.texto("filtro_preco"), x + 10, y + 70, Cores.BRANCO);
        g.drawString(font, "-", x + 158, y + 70, Cores.BRANCO);
        g.drawString(font, Produto.texto("filtro_tipos"), x + 10, y + 90, Cores.SUAVE);
        g.drawWordWrap(font, Produto.texto("filtro_ajuda"), x + 10, y + 162, w - 20, Cores.SUAVE);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(volta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
