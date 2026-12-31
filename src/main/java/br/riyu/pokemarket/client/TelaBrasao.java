package br.riyu.pokemarket.client;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.network.BrasaoPayloads;
import br.riyu.pokemarket.shops.ImagemPronta;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Escolha do brasao da loja: biblioteca, PNG do computador, previa e salvar. */
public class TelaBrasao extends Screen {
    private static final int CELULA = 38;

    private final BrasaoPayloads.Abrir pedido;
    private int x, y, w, h;
    private ImagemPronta.Categoria categoria = ImagemPronta.Categoria.COMERCIO;
    /** Brasao atual ou imagem pronta escolhida; vazio e sem imagem. */
    private String escolhido;
    private Path arquivo;
    private boolean pixelado = true;
    private byte[] pontos = new byte[0];
    private ImagensCliente.Recorte previa;
    private String aviso = "";
    private String nome;

    TelaBrasao(BrasaoPayloads.Abrir pedido) {
        super(Component.translatable("pokemarket.titulo.brasao"));
        this.pedido = pedido;
        this.escolhido = pedido.brasao();
        this.nome = pedido.nome();
        ImagemPronta atual = ImagemPronta.porId(escolhido);
        if (atual != null) categoria = atual.categoria;
    }

    @Override
    protected void init() {
        w = Math.min(330, width - 12);
        h = Math.min(232, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        ImagemPronta.Categoria[] todas = ImagemPronta.Categoria.values();
        int largura = (w - 130) / 2;
        for (int i = 0; i < todas.length; i++) {
            ImagemPronta.Categoria c = todas[i];
            addRenderableWidget(new Botao(x + 8 + i % 2 * largura, y + 24 + i / 2 * 17, largura - 2, 15,
                    texto("colecao." + c.name().toLowerCase(Locale.ROOT)), c == categoria, b -> {
                categoria = c;
                rebuildWidgets();
            }));
        }
        if (pedido.permitirPng()) {
            addRenderableWidget(new Botao(x + 8, y + 142, largura - 2, 16, texto("botao.png"), false, b -> procurar()));
            Botao modo = new Botao(x + 8 + largura, y + 142, largura - 2, 16,
                    texto(pixelado ? "botao.pixelado" : "botao.suave"), false, b -> {
                pixelado = !pixelado;
                carregar();
                rebuildWidgets();
            });
            modo.active = arquivo != null;
            addRenderableWidget(modo);
        }
        EditBox campoNome = new EditBox(font, x + 78, y + h - 45, w - 86, 16, texto("nome_loja"));
        campoNome.setMaxLength(32);
        campoNome.setValue(nome);
        campoNome.setResponder(s -> nome = s);
        addRenderableWidget(campoNome);
        addRenderableWidget(new Botao(x + 8, y + h - 24, 80, 16, texto("botao.sem_imagem"), false, b -> escolher("")));
        addRenderableWidget(new Botao(x + w - 170, y + h - 24, 78, 16, texto("botao.desistir"), false, b -> onClose()));
        addRenderableWidget(new Botao(x + w - 88, y + h - 24, 80, 16, texto("botao.salvar"), false, b -> salvar()));
    }

    private void escolher(String brasao) {
        escolhido = brasao;
        arquivo = null;
        pontos = new byte[0];
        previa = null;
        aviso = "";
        rebuildWidgets();
    }

    private void salvar() {
        // Uma imagem PNG ja salva antes nao precisa ser enviada de novo.
        if (pontos.length > 0 || !escolhido.equals(pedido.brasao()) || !nome.equals(pedido.nome())) {
            PacketDistributor.sendToServer(new BrasaoPayloads.Definir(pedido.loja(), nome, escolhido, pontos));
        }
        onClose();
    }

    /** Janela de arquivos do proprio sistema. */
    private void procurar() {
        try (MemoryStack pilha = MemoryStack.stackPush()) {
            PointerBuffer filtro = pilha.mallocPointer(1);
            filtro.put(pilha.UTF8("*.png")).flip();
            String achado = TinyFileDialogs.tinyfd_openFileDialog("PNG", (CharSequence) null, filtro, "PNG", false);
            if (achado != null) usar(Path.of(achado));
        } catch (RuntimeException | LinkageError e) {
            PokeMarket.LOG.warn("[pokemarket] janela de arquivos indisponivel", e);
            aviso = "arraste";
        }
    }

    @Override
    public void onFilesDrop(List<Path> arquivos) {
        if (pedido.permitirPng() && !arquivos.isEmpty()) usar(arquivos.get(0));
    }

    private void usar(Path novo) {
        arquivo = novo;
        carregar();
        rebuildWidgets();
    }

    private void carregar() {
        try {
            pontos = LeitorPng.ler(arquivo, pixelado);
            previa = ImagensCliente.registrar("previa_brasao", pontos);
            escolhido = "";
            aviso = "";
        } catch (LeitorPng.Recusado e) {
            arquivo = null;
            aviso = e.getMessage();
        }
    }

    private List<ImagemPronta> daCategoria() {
        List<ImagemPronta> lista = new ArrayList<>();
        for (ImagemPronta i : ImagemPronta.values()) if (i.categoria == categoria) lista.add(i);
        return lista;
    }

    private int celulaX(int i) {
        return x + 8 + (w - 130 - 3 * CELULA) / 2 + i % 3 * CELULA;
    }

    private int celulaY(int i) {
        return y + 61 + i / 3 * CELULA;
    }

    private int sob(double mx, double my) {
        for (int i = 0; i < daCategoria().size(); i++) {
            if (mx >= celulaX(i) && mx < celulaX(i) + CELULA - 2 && my >= celulaY(i) && my < celulaY(i) + CELULA - 2) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int botao) {
        if (super.mouseClicked(mx, my, botao)) return true;
        int i = sob(mx, my);
        if (i < 0) return false;
        escolher(daCategoria().get(i).id());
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
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float parcial) {
        super.render(g, mx, my, parcial);
        List<ImagemPronta> lista = daCategoria();
        int foco = sob(mx, my);
        for (int i = 0; i < lista.size(); i++) {
            int cx = celulaX(i);
            int cy = celulaY(i);
            boolean marcado = lista.get(i).id().equals(escolhido) && pontos.length == 0;
            g.fill(cx, cy, cx + CELULA - 2, cy + CELULA - 2,
                    marcado ? Cores.SELECIONADO : i == foco ? Cores.LINHA_FOCO : Cores.LINHA);
            ImagensCliente.desenhar(g, ImagensCliente.de(lista.get(i).id()), cx + 2, cy + 2, 32);
        }
        g.drawString(font, texto("nome_loja"), x + 8, y + h - 41, Cores.BRANCO);
        // Previa da placa.
        int px = x + w - 112;
        int py = y + 26;
        g.drawCenteredString(font, texto("previa"), px + 52, py, Cores.SUAVE);
        g.fill(px, py + 12, px + 104, py + 116, 0xFF61492C);
        g.fill(px + 4, py + 16, px + 100, py + 112, 0xFF33200F);
        ImagensCliente.Recorte r = previa != null ? previa : ImagensCliente.de(escolhido);
        if (r != null) ImagensCliente.desenhar(g, r, px + 4, py + 16, 96);
        else g.drawCenteredString(font, texto("sem_imagem"), px + 52, py + 60, Cores.SUAVE);
        int ty = y + 162;
        if (!aviso.isEmpty()) g.drawWordWrap(font, texto("png." + aviso), x + 8, ty, w - 16, Cores.VERMELHO);
        else if (pedido.permitirPng()) g.drawWordWrap(font, texto("png.arraste"), x + 8, ty, w - 16, Cores.SUAVE);
    }

    private static Component texto(String chave) {
        return Component.translatable("pokemarket." + chave);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
