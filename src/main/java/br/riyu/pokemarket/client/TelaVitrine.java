package br.riyu.pokemarket.client;

import br.riyu.pokemarket.network.Aba;
import br.riyu.pokemarket.network.AcaoPayload;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import br.riyu.pokemarket.network.Filtro;
import br.riyu.pokemarket.network.VitrinePayloads;
import br.riyu.pokemarket.shops.Vitrine;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** O dono escolhe quais anuncios da loja aparecem nesta vitrine. Esquerda: as prateleiras. Direita: os anuncios. */
public class TelaVitrine extends Screen {
    private static final int CELULA = 40;
    private static final int LINHA = 20;

    private final VitrinePayloads.Configurar dados;
    private final List<UUID> lugares;
    private String nome;
    private boolean ativa;
    private int marcado = -1;
    private int pagina;
    private int x, y, w, h;

    TelaVitrine(VitrinePayloads.Configurar dados) {
        super(Component.translatable("pokemarket.titulo.vitrine"));
        this.dados = dados;
        this.lugares = new ArrayList<>(dados.produtos());
        this.nome = dados.nome();
        this.ativa = dados.ativa();
        // Um anuncio que saiu da loja some daqui tambem.
        lugares.replaceAll(id -> linha(id) == null ? Vitrine.VAZIO : id);
    }

    private Linha linha(UUID id) {
        return dados.disponiveis().stream().filter(l -> l.id().equals(id)).findFirst().orElse(null);
    }

    private int porPagina() {
        return Math.max(1, (h - 82) / LINHA);
    }

    @Override
    protected void init() {
        w = Math.min(350, width - 12);
        h = Math.min(222, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        EditBox campo = new EditBox(font, x + 8, y + 26, 124, 16, Produto.texto("campo.nome_vitrine"));
        campo.setMaxLength(Vitrine.MAX_NOME);
        campo.setValue(nome);
        campo.setResponder(s -> nome = s);
        addRenderableWidget(campo);

        // Dono com mais de uma loja: clicar passa a vitrine para a proxima.
        if (dados.podeTrocar()) {
            addRenderableWidget(new Botao(x + 142, y + 21, w - 150, 15, Component.literal(font.plainSubstrByWidth(
                    dados.loja(), w - 172) + " >"), false, b -> PacketDistributor.sendToServer(new AcaoPayload(
                    UUID.randomUUID(), AcaoPayload.Tipo.TROCAR_LOJA_VITRINE, dados.vitrine(), 0, 0, 0, "", Aba.VITRINES,
                    Filtro.INICIAL))));
        }

        Botao antes = new Botao(x + 10, y + 134, 24, 16, Component.literal("<"), false, b -> mover(-1));
        Botao depois = new Botao(x + 36, y + 134, 24, 16, Component.literal(">"), false, b -> mover(1));
        Botao tirar = new Botao(x + 62, y + 134, 68, 16, Produto.texto("botao.tirar"), false, b -> {
            lugares.set(marcado, Vitrine.VAZIO);
            rebuildWidgets();
        });
        antes.active = marcado > 1;
        depois.active = marcado > Vitrine.LUGAR_POKEMON && marcado < Vitrine.LUGARES - 1;
        tirar.active = marcado >= 0 && !lugares.get(marcado).equals(Vitrine.VAZIO);
        addRenderableWidget(antes);
        addRenderableWidget(depois);
        addRenderableWidget(tirar);

        int paginas = Math.max(1, (dados.disponiveis().size() + porPagina() - 1) / porPagina());
        Botao volta = new Botao(x + w - 60, y + h - 44, 24, 14, Component.literal("<"), false, b -> virar(-1));
        Botao vai = new Botao(x + w - 32, y + h - 44, 24, 14, Component.literal(">"), false, b -> virar(1));
        volta.active = pagina > 0;
        vai.active = pagina + 1 < paginas;
        addRenderableWidget(volta);
        addRenderableWidget(vai);

        addRenderableWidget(new Botao(x + 8, y + h - 24, 124, 16,
                Produto.texto(ativa ? "vitrine_ativa" : "vitrine_inativa"), ativa, b -> {
            ativa = !ativa;
            rebuildWidgets();
        }));
        addRenderableWidget(new Botao(x + w - 170, y + h - 24, 78, 16, Produto.texto("botao.desistir"), false, b -> onClose()));
        addRenderableWidget(new Botao(x + w - 88, y + h - 24, 80, 16, Produto.texto("botao.salvar"), false, b -> {
            PacketDistributor.sendToServer(new VitrinePayloads.Salvar(dados.vitrine(), nome, ativa, lugares));
            onClose();
        }));
    }

    private void virar(int passo) {
        pagina += passo;
        rebuildWidgets();
    }

    private void mover(int passo) {
        UUID troca = lugares.get(marcado);
        lugares.set(marcado, lugares.get(marcado + passo));
        lugares.set(marcado + passo, troca);
        marcado += passo;
        rebuildWidgets();
    }

    private void escolher(Linha l) {
        int onde = lugares.indexOf(l.id());
        if (onde < 0) {
            // Pokemon sempre em cima; item no lugar marcado ou no primeiro vago embaixo.
            if (l.pokemon()) onde = Vitrine.LUGAR_POKEMON;
            else if (marcado > Vitrine.LUGAR_POKEMON) onde = marcado;
            else onde = lugares.subList(1, Vitrine.LUGARES).indexOf(Vitrine.VAZIO) + 1;
            // Embaixo ja esta cheio: troca o ultimo.
            if (onde == 0 && !l.pokemon()) onde = Vitrine.LUGARES - 1;
            lugares.set(onde, l.id());
            // Proximo clique vai para o proximo lugar vago.
            marcado = -1;
        } else {
            marcado = onde;
        }
        rebuildWidgets();
    }

    private int lugarX(int i) {
        return i == Vitrine.LUGAR_POKEMON ? x + 10 : x + 10 + (i - 1) * CELULA;
    }

    private int lugarY(int i) {
        return i == Vitrine.LUGAR_POKEMON ? y + 50 : y + 50 + CELULA;
    }

    private int larguraLugar(int i) {
        return i == Vitrine.LUGAR_POKEMON ? 3 * CELULA - 2 : CELULA - 2;
    }

    private int lugarSob(double mx, double my) {
        for (int i = 0; i < Vitrine.LUGARES; i++) {
            int cx = lugarX(i);
            int cy = lugarY(i);
            int cw = larguraLugar(i);
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + CELULA - 2) return i;
        }
        return -1;
    }

    private int anuncioSob(double mx, double my) {
        if (mx < x + 142 || mx >= x + w - 8 || my < y + 38) return -1;
        int i = (int) ((my - y - 38) / LINHA);
        int indice = pagina * porPagina() + i;
        return i < porPagina() && indice < dados.disponiveis().size() ? indice : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int botao) {
        if (super.mouseClicked(mx, my, botao)) return true;
        int lugar = lugarSob(mx, my);
        if (lugar >= 0) {
            marcado = marcado == lugar ? -1 : lugar;
            rebuildWidgets();
            return true;
        }
        int a = anuncioSob(mx, my);
        if (a < 0) return false;
        escolher(dados.disponiveis().get(a));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
        renderTransparentBackground(g);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Cores.BORDA);
        g.fill(x, y, x + w, y + h, Cores.FUNDO);
        g.fill(x, y, x + w, y + 19, Cores.TOPO);
        g.fill(x, y + 19, x + w, y + 20, Cores.BORDA);
        g.drawString(font, title, x + 7, y + 6, Cores.BRANCO);
        g.fill(x + 7, y + 47, x + 131, y + 131, 0xFF61492C);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float parcial) {
        super.render(g, mx, my, parcial);
        Linha dica = null;
        int foco = lugarSob(mx, my);
        for (int i = 0; i < Vitrine.LUGARES; i++) {
            int cx = lugarX(i);
            int cy = lugarY(i);
            int cw = larguraLugar(i);
            g.fill(cx, cy, cx + cw, cy + CELULA - 2,
                    i == marcado ? Cores.SELECIONADO : i == foco ? Cores.LINHA_FOCO : Cores.LINHA);
            Linha l = linha(lugares.get(i));
            if (l == null) {
                g.drawCenteredString(font, Produto.texto(i == Vitrine.LUGAR_POKEMON ? "lugar_pokemon" : "lugar_item"),
                        cx + cw / 2, cy + 15, Cores.SUAVE);
                continue;
            }
            g.renderItem(l.item(), cx + cw / 2 - 8, cy + 6);
            String preco = font.plainSubstrByWidth(Produto.dinheiro(l.preco()), cw - 2);
            g.drawString(font, preco, cx + (cw - font.width(preco)) / 2, cy + 27, Cores.OURO);
            if (i == foco) dica = l;
        }
        if (!dados.podeTrocar()) {
            g.drawString(font, font.plainSubstrByWidth(dados.loja(), w - 152), x + 142, y + 26, Cores.OURO);
        }
        if (dados.disponiveis().isEmpty()) {
            g.drawWordWrap(font, Produto.texto("vazio.loja"), x + 142, y + 60, w - 152, Cores.SUAVE);
        }
        int sob = anuncioSob(mx, my);
        for (int i = 0; i < porPagina(); i++) {
            int indice = pagina * porPagina() + i;
            if (indice >= dados.disponiveis().size()) break;
            Linha l = dados.disponiveis().get(indice);
            int ly = y + 38 + i * LINHA;
            boolean exposto = lugares.contains(l.id());
            g.fill(x + 142, ly, x + w - 8, ly + LINHA - 2, exposto ? Cores.SELECIONADO
                    : indice == sob ? Cores.LINHA_FOCO : Cores.LINHA);
            g.renderItem(l.item(), x + 144, ly + 1);
            String preco = Produto.dinheiro(l.preco());
            int larguraPreco = font.width(preco);
            g.drawString(font, preco, x + w - 12 - larguraPreco, ly + 5, Cores.OURO);
            g.drawString(font, font.plainSubstrByWidth(l.item().getHoverName().getString(),
                    w - 142 - 40 - larguraPreco), x + 164, ly + 5, Cores.BRANCO);
            if (indice == sob && mx < x + 162) dica = l;
        }
        g.drawWordWrap(font, Produto.texto("ajuda.vitrine"), x + 10, y + 154, 122, Cores.SUAVE);
        if (dica != null) g.renderTooltip(font, dica.item(), mx, my);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
