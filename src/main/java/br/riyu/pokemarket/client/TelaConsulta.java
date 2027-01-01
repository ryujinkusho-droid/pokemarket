package br.riyu.pokemarket.client;

import br.riyu.pokemarket.itemmarket.Categoria;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.itemmarket.Ordem;
import br.riyu.pokemarket.network.Aba;
import br.riyu.pokemarket.network.AcaoPayload;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import br.riyu.pokemarket.network.Filtro;
import br.riyu.pokemarket.network.VitrinePayloads;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** O que o visitante ve ao clicar em uma vitrine: ficha dos produtos e o caminho para a compra. Nada sai daqui. */
public class TelaConsulta extends Screen {
    private static final int CELULA = 40;

    private VitrinePayloads.Ver dados;
    private UUID escolhido;
    private Atributos.Pagina paginaDaFicha = Atributos.Pagina.DADOS;
    private int x, y, w, h;
    private int relogio;

    TelaConsulta(VitrinePayloads.Ver dados) {
        super(Component.literal(dados.nome()));
        this.dados = dados;
        if (!dados.produtos().isEmpty()) escolhido = dados.produtos().get(0).id();
    }

    void atualizar(VitrinePayloads.Ver novo) {
        dados = novo;
        if (produto() == null) escolhido = novo.produtos().isEmpty() ? null : novo.produtos().get(0).id();
        rebuildWidgets();
    }

    private Linha produto() {
        return dados.produtos().stream().filter(l -> l.id().equals(escolhido)).findFirst().orElse(null);
    }

    @Override
    protected void init() {
        w = Math.min(330, width - 12);
        h = Math.min(220, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        Linha l = produto();
        Botao comprar = new Botao(x + w - 98, y + h - 24, 90, 16,
                Produto.texto(l != null && l.meu() ? "botao.seu" : "botao.comprar"), false, b -> pedir(
                AcaoPayload.Tipo.VER_ANUNCIO, escolhido));
        comprar.active = l != null && !l.meu();
        if (Atributos.tem(l)) {
            for (Botao b : Atributos.botoes(font, x + 102, y + 42 + Produto.ABAS, paginaDaFicha, true, p -> {
                paginaDaFicha = p;
                rebuildWidgets();
            })) addRenderableWidget(b);
        }
        addRenderableWidget(comprar);
        addRenderableWidget(new Botao(x + 8, y + h - 24, 84, 16, Produto.texto("botao.fechar"), false, b -> onClose()));
    }

    private void pedir(AcaoPayload.Tipo tipo, UUID alvo) {
        PacketDistributor.sendToServer(new AcaoPayload(UUID.randomUUID(), tipo, alvo, 0, 0, 0, "", Aba.MERCADO,
                new Filtro("", List.of(), "", Categoria.TODOS, Ordem.RECENTES, 0, 6, FiltroProduto.NENHUM)));
    }

    /** Preco, quantidade e produtos se atualizam sozinhos enquanto a tela esta aberta. */
    @Override
    public void tick() {
        if (++relogio % 30 == 0) pedir(AcaoPayload.Tipo.VER_VITRINE, AcaoPayload.SEM_ALVO);
    }

    private int sob(double mx, double my) {
        for (int i = 0; i < dados.produtos().size(); i++) {
            int cx = x + 10 + i % 2 * CELULA;
            int cy = y + 42 + i / 2 * CELULA;
            if (mx >= cx && mx < cx + CELULA - 4 && my >= cy && my < cy + CELULA - 4) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int botao) {
        if (super.mouseClicked(mx, my, botao)) return true;
        int i = sob(mx, my);
        if (i < 0) return false;
        escolhido = dados.produtos().get(i).id();
        rebuildWidgets();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
        renderTransparentBackground(g);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Cores.BORDA);
        g.fill(x, y, x + w, y + h, Cores.FUNDO);
        g.fill(x, y, x + w, y + 19, Cores.TOPO);
        g.fill(x, y + 19, x + w, y + 20, Cores.BORDA);
        g.drawString(font, dados.nome(), x + 7, y + 6, Cores.BRANCO);
        g.drawString(font, dados.loja(), x + 10, y + 26, Cores.OURO);
        g.fill(x + 94, y + 40, x + 95, y + h - 30, Cores.BORDA);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float parcial) {
        super.render(g, mx, my, parcial);
        int foco = sob(mx, my);
        for (int i = 0; i < dados.produtos().size(); i++) {
            Linha l = dados.produtos().get(i);
            int cx = x + 10 + i % 2 * CELULA;
            int cy = y + 42 + i / 2 * CELULA;
            g.fill(cx, cy, cx + CELULA - 4, cy + CELULA - 4, l.id().equals(escolhido) ? Cores.SELECIONADO
                    : i == foco ? Cores.LINHA_FOCO : Cores.LINHA);
            g.renderItem(l.item(), cx + 10, cy + 10);
        }
        Linha l = produto();
        if (l == null) g.drawCenteredString(font, Produto.texto("vazio.vitrine"), x + w / 2 + 45, y + 90, Cores.SUAVE);
        else Produto.desenharFicha(g, font, l, paginaDaFicha, x + 102, y + 42, w - 112, y + h - 28);
        if (foco >= 0) g.renderTooltip(font, dados.produtos().get(foco).item(), mx, my);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
