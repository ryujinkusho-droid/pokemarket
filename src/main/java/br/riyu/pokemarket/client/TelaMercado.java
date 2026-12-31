package br.riyu.pokemarket.client;

import br.riyu.pokemarket.itemmarket.Categoria;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.itemmarket.Ordem;
import br.riyu.pokemarket.network.Aba;
import br.riyu.pokemarket.network.AcaoPayload;
import br.riyu.pokemarket.network.EstadoPayload;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import br.riyu.pokemarket.network.EstadoPayload.LinhaEstoque;
import br.riyu.pokemarket.network.Filtro;
import br.riyu.pokemarket.transactions.Registro;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tela do balcao. So mostra o que o servidor mandou e envia pedidos; nenhuma conta daqui vale como verdade. */
public class TelaMercado extends Screen {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final int ALTURA_LINHA = 22;

    private EstadoPayload estado;
    private Aba aba;
    private int x, y, w, h, topo, base;

    private String busca = "";
    /** Vendedor da vitrine clicada; vazio mostra todos. */
    private String loja;
    private Categoria categoria = Categoria.TODOS;
    private Ordem ordem = Ordem.RECENTES;
    private int pagina;
    private int rolagem;
    private int esperaBusca = -1;

    private Linha comprando;
    private LinhaEstoque vendendo;
    private String quantidade = "1";
    private String preco = "";
    private String destino = "";
    private String valor = "";
    private EditBox campoBusca;
    private UUID requisicao = UUID.randomUUID();

    TelaMercado(EstadoPayload estado) {
        super(Component.translatable("pokemarket.titulo"));
        this.estado = estado;
        this.aba = estado.aba();
        this.loja = estado.loja();
        this.comprando = primeiro(estado.destaque());
    }

    private static Linha primeiro(List<Linha> linhas) {
        return linhas.isEmpty() ? null : linhas.get(0);
    }

    void atualizar(EstadoPayload novo) {
        // Resposta atrasada de uma aba que o jogador ja trocou.
        if (!novo.abrir() && novo.aba() != aba) return;
        estado = novo;
        aba = novo.aba();
        pagina = novo.pagina();
        if (novo.abrir()) loja = novo.loja();
        requisicao = UUID.randomUUID();
        if (novo.resultado().ok() && !novo.resultado().chave().isEmpty()) {
            comprando = null;
            vendendo = null;
            quantidade = "1";
            preco = "";
            valor = "";
        } else if (comprando != null || novo.abrir()) {
            comprando = primeiro(novo.destaque());
        }
        boolean digitando = campoBusca != null && getFocused() == campoBusca;
        rebuildWidgets();
        if (digitando && campoBusca != null) setFocused(campoBusca);
    }

    // ---------- montagem ----------

    @Override
    protected void init() {
        w = Math.min(360, width - 12);
        h = Math.min(236, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        topo = y + 44;
        base = y + h - 18;
        campoBusca = null;

        Aba[] abas = Aba.values();
        int largura = (w - 12) / abas.length;
        for (int i = 0; i < abas.length; i++) {
            Aba alvo = abas[i];
            addRenderableWidget(new Botao(x + 6 + i * largura, y + 22, largura - 2, 16, texto("aba." + nome(alvo)),
                    alvo == aba, b -> trocarAba(alvo)));
        }
        switch (aba) {
            case MERCADO -> {
                if (comprando == null) montarCatalogo();
                else montarCompra();
            }
            case VENDER -> montarVenda();
            case ANUNCIOS -> montarAnuncios();
            case CARTEIRA -> montarCarteira();
            case LIVRO -> montarRolagem(estado.historico().size(), linhasVisiveis(12, 26));
            case VITRINES -> montarVitrines();
        }
    }

    private int linhasVisiveis(int alturaLinha, int reservado) {
        return Math.max(1, (base - topo - reservado) / alturaLinha);
    }

    private int porPagina() {
        return Math.min(20, linhasVisiveis(ALTURA_LINHA, 38));
    }

    private void montarCatalogo() {
        campoBusca = campo(x + 6, topo, w - 172, busca, Filtro.MAX_BUSCA, "busca", s -> {
            if (s.equals(busca)) return;
            busca = s;
            pagina = 0;
            esperaBusca = 8;
        });
        addRenderableWidget(new Botao(x + w - 162, topo, 76, 16, texto("categoria." + nome(categoria)), false, b -> {
            categoria = proximo(categoria, Categoria.values());
            pagina = 0;
            consultar();
        }));
        addRenderableWidget(new Botao(x + w - 82, topo, 76, 16, texto("ordem." + nome(ordem)), false, b -> {
            ordem = proximo(ordem, Ordem.values());
            pagina = 0;
            consultar();
        }));
        if (!loja.isEmpty()) {
            addRenderableWidget(new Botao(x + 6, base - 15, 90, 14, texto("botao.ver_todos"), false, b -> {
                loja = "";
                pagina = 0;
                consultar();
            }));
        }
        List<Linha> linhas = estado.catalogo();
        for (int i = 0; i < linhas.size() && i < porPagina(); i++) {
            Linha l = linhas.get(i);
            Botao b = new Botao(x + w - 62, linhaY(i, 20) + 3, 52, 14, texto(l.meu() ? "botao.seu" : "botao.ver"),
                    false, z -> {
                comprando = l;
                quantidade = "1";
                rebuildWidgets();
            });
            b.active = !l.meu();
            addRenderableWidget(b);
        }
        paginador(estado.pagina(), estado.paginas(), p -> {
            pagina = p;
            consultar();
        });
    }

    private void montarCompra() {
        campo(x + 90, topo + 72, 60, quantidade, 4, "quantidade", s -> quantidade = s).setFilter(TelaMercado::numero);
        addRenderableWidget(new Botao(x + 154, topo + 72, 50, 16, texto("botao.maximo"), false, b -> {
            long cabe = comprando.preco() <= 0 ? 1 : estado.saldo() / comprando.preco();
            quantidade = Long.toString(Math.max(1, Math.min(comprando.quantidade(), cabe)));
            rebuildWidgets();
        }));
        addRenderableWidget(new Botao(x + 10, base - 22, 90, 18, texto("botao.voltar"), false, b -> {
            comprando = null;
            rebuildWidgets();
        }));
        addRenderableWidget(new Botao(x + w - 110, base - 22, 100, 18, texto("botao.comprar"), false, b ->
                pedir(AcaoPayload.Tipo.COMPRAR, comprando.id(), (int) ler(quantidade), 0, comprando.preco(), "")));
    }

    private void montarVenda() {
        int cy = base - 40;
        EditBox campoQuantidade = campo(x + 70, cy, 60, quantidade, 4, "quantidade", s -> quantidade = s);
        campoQuantidade.setFilter(TelaMercado::numero);
        campoQuantidade.setEditable(vendendo == null || !vendendo.ehPokemon());
        campo(x + 180, cy, 80, preco, 10, "preco", s -> preco = s).setFilter(TelaMercado::numero);
        Botao anunciar = new Botao(x + w - 90, cy, 84, 16, texto("botao.anunciar"), false, b -> {
            if (vendendo.ehPokemon()) {
                pedir(AcaoPayload.Tipo.ANUNCIAR_POKEMON, vendendo.pokemon(), 1, vendendo.slot(), ler(preco), "");
            } else {
                pedir(AcaoPayload.Tipo.ANUNCIAR, AcaoPayload.SEM_ALVO, (int) ler(quantidade), vendendo.slot(),
                        ler(preco), MercadoItens.idDe(vendendo.item()));
            }
        });
        anunciar.active = vendendo != null;
        addRenderableWidget(anunciar);
        addRenderableWidget(new Botao(x + w - 110, base - 59, 104, 16, texto("botao.estoque"), false, b ->
                pedir(AcaoPayload.Tipo.ABRIR_ESTOQUE, AcaoPayload.SEM_ALVO, 0, 0, 0, "")));
    }

    private void montarAnuncios() {
        int visiveis = linhasVisiveis(ALTURA_LINHA, 18);
        montarRolagem(estado.meus().size(), visiveis);
        addRenderableWidget(new Botao(x + 6, base - 15, 90, 14, texto("botao.brasao"), false, b ->
                pedir(AcaoPayload.Tipo.ABRIR_BRASAO, AcaoPayload.SEM_ALVO, 0, 0, 0, "")));
        for (int i = 0; i < visiveis && i + rolagem < estado.meus().size(); i++) {
            Linha l = estado.meus().get(i + rolagem);
            addRenderableWidget(new Botao(x + w - 72, linhaY(i, 0) + 3, 62, 14, texto("botao.cancelar"), false, b ->
                    pedir(AcaoPayload.Tipo.CANCELAR, l.id(), 0, 0, 0, "")));
        }
    }

    private void montarVitrines() {
        int visiveis = linhasVisiveis(ALTURA_LINHA, 32);
        montarRolagem(estado.vitrines().size(), visiveis);
        for (int i = 0; i < visiveis && i + rolagem < estado.vitrines().size(); i++) {
            EstadoPayload.LinhaVitrine v = estado.vitrines().get(i + rolagem);
            int ly = linhaY(i, 13) + 3;
            addRenderableWidget(new Botao(x + w - 72, ly, 62, 14, texto("botao.configurar"), false, b ->
                    pedir(AcaoPayload.Tipo.CONFIGURAR_VITRINE, v.id(), 0, 0, 0, "")));
            addRenderableWidget(new Botao(x + w - 132, ly, 58, 14, texto(!v.colocada() ? "botao.excluir"
                    : v.ativa() ? "botao.desativar" : "botao.ativar"), false, b -> pedir(v.colocada()
                    ? AcaoPayload.Tipo.ALTERNAR_VITRINE : AcaoPayload.Tipo.EXCLUIR_VITRINE, v.id(), 0, 0, 0, "")));
        }
    }

    private void montarCarteira() {
        campo(x + 90, topo + 58, 130, destino, 16, "destino", s -> destino = s);
        campo(x + 90, topo + 80, 130, valor, 15, "valor", s -> valor = s).setFilter(TelaMercado::numero);
        addRenderableWidget(new Botao(x + 90, topo + 102, 130, 18, texto("botao.enviar"), false, b ->
                pedir(AcaoPayload.Tipo.TRANSFERIR, AcaoPayload.SEM_ALVO, 0, 0, ler(valor), destino.trim())));
    }

    private void montarRolagem(int total, int visiveis) {
        rolagem = Math.max(0, Math.min(rolagem, total - 1));
        int paginas = Math.max(1, (total + visiveis - 1) / visiveis);
        paginador(rolagem / visiveis, paginas, p -> {
            rolagem = p * visiveis;
            rebuildWidgets();
        });
        rolagem = rolagem / visiveis * visiveis;
    }

    private void paginador(int atual, int total, java.util.function.IntConsumer ir) {
        Botao antes = new Botao(x + w / 2 - 50, base - 15, 16, 14, Component.literal("<"), false, b -> ir.accept(atual - 1));
        Botao depois = new Botao(x + w / 2 + 34, base - 15, 16, 14, Component.literal(">"), false, b -> ir.accept(atual + 1));
        antes.active = atual > 0;
        depois.active = atual + 1 < total;
        addRenderableWidget(antes);
        addRenderableWidget(depois);
        rodape = Component.literal((atual + 1) + " / " + total);
    }

    private Component rodape = Component.empty();

    private EditBox campo(int cx, int cy, int largura, String atual, int max, String dica,
                          java.util.function.Consumer<String> aoMudar) {
        EditBox e = new EditBox(font, cx, cy, largura, 16, texto("campo." + dica));
        e.setMaxLength(max);
        e.setValue(atual);
        e.setHint(texto("campo." + dica));
        e.setResponder(aoMudar);
        addRenderableWidget(e);
        return e;
    }

    // ---------- pedidos ----------

    private void trocarAba(Aba nova) {
        aba = nova;
        rolagem = 0;
        comprando = null;
        vendendo = null;
        rebuildWidgets();
        consultar();
    }

    private void consultar() {
        esperaBusca = -1;
        pedir(AcaoPayload.Tipo.CONSULTAR, comprando == null ? AcaoPayload.SEM_ALVO : comprando.id(), 0, 0, 0, "");
    }

    /** O id so muda quando a resposta chega: apertar o botao varias vezes conta como um pedido. */
    private void pedir(AcaoPayload.Tipo tipo, UUID alvo, int numero, int slot, long valorPedido, String texto) {
        PacketDistributor.sendToServer(new AcaoPayload(requisicao, tipo, alvo, numero, slot, valorPedido, texto, aba,
                new Filtro(busca, itensComNome(busca), loja, categoria, ordem, pagina, porPagina())));
    }

    private static List<Integer> itensComNome(String busca) {
        String t = busca.trim().toLowerCase(Locale.ROOT);
        List<Integer> achados = new ArrayList<>();
        if (t.isEmpty()) return achados;
        for (Item item : BuiltInRegistries.ITEM) {
            if (item.getDescription().getString().toLowerCase(Locale.ROOT).contains(t)) {
                achados.add(Item.getId(item));
                if (achados.size() >= Filtro.MAX_ITENS) break;
            }
        }
        return achados;
    }

    private boolean primeiraConsulta = true;

    @Override
    public void tick() {
        // A primeira pagina vem com um tamanho padrao; pede de novo no tamanho desta janela.
        if (primeiraConsulta && estado.resultado().chave().isEmpty()) {
            primeiraConsulta = false;
            consultar();
        }
        if (esperaBusca > 0 && --esperaBusca == 0) consultar();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int botao) {
        if (super.mouseClicked(mx, my, botao)) return true;
        if (aba != Aba.VENDER) return false;
        int i = indiceEstoque(mx, my);
        if (i < 0) return false;
        vendendo = estado.estoque().get(i);
        quantidade = Integer.toString(vendendo.total());
        rebuildWidgets();
        return true;
    }

    // ---------- desenho ----------

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
        renderTransparentBackground(g);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Cores.BORDA);
        g.fill(x, y, x + w, y + h, Cores.FUNDO);
        g.fill(x, y, x + w, y + 19, Cores.TOPO);
        for (int cx : new int[] {x + 2, x + w - 4}) {
            for (int cy : new int[] {y + 2, y + h - 4}) g.fill(cx, cy, cx + 2, cy + 2, Cores.FERRO);
        }
        g.fill(x, y + 19, x + w, y + 20, Cores.BORDA);
        Component nomeTela = aba == Aba.MERCADO && !loja.isEmpty() ? texto("loja_de", loja) : title;
        g.drawString(font, nomeTela, x + 7, y + 6, Cores.BRANCO);
        Component saldo = texto("saldo", dinheiro(estado.saldo()));
        g.drawString(font, saldo, x + w - 7 - font.width(saldo), y + 6, Cores.OURO);
        if (aba == Aba.MERCADO && comprando == null) {
            for (int i = 0; i < estado.catalogo().size() && i < porPagina(); i++) faixa(g, linhaY(i, 20), mx, my);
        } else if (aba == Aba.ANUNCIOS) {
            for (int i = 0; i + rolagem < estado.meus().size() && i < linhasVisiveis(ALTURA_LINHA, 18); i++) {
                faixa(g, linhaY(i, 0), mx, my);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float parcial) {
        super.render(g, mx, my, parcial);
        ItemStack dica = switch (aba) {
            case MERCADO -> comprando == null ? desenharCatalogo(g, mx, my) : desenharCompra(g, mx, my);
            case VENDER -> desenharVenda(g, mx, my);
            case ANUNCIOS -> desenharAnuncios(g, mx, my);
            case CARTEIRA -> desenharCarteira(g);
            case LIVRO -> desenharLivro(g);
            case VITRINES -> desenharVitrines(g, mx, my);
        };
        if (!estado.resultado().chave().isEmpty()) {
            g.drawString(font, texto("msg." + estado.resultado().chave()), x + 7, y + h - 13,
                    estado.resultado().ok() ? Cores.VERDE : Cores.VERMELHO);
        } else if (estado.entregas() > 0) {
            g.drawString(font, texto("entregas", estado.entregas()), x + 7, y + h - 13, Cores.SUAVE);
        }
        if (!dica.isEmpty()) g.renderTooltip(font, dica, mx, my);
    }

    private ItemStack desenharCatalogo(GuiGraphics g, int mx, int my) {
        ItemStack dica = ItemStack.EMPTY;
        if (estado.catalogo().isEmpty()) vazio(g, "vazio.mercado");
        for (int i = 0; i < estado.catalogo().size() && i < porPagina(); i++) {
            Linha l = estado.catalogo().get(i);
            if (desenharLinha(g, l, linhaY(i, 20), 66, mx, my)) dica = l.item();
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return dica;
    }

    private ItemStack desenharCompra(GuiGraphics g, int mx, int my) {
        Linha l = comprando;
        g.fill(x + 8, topo, x + 44, topo + 36, Cores.LINHA);
        g.pose().pushPose();
        g.pose().translate(x + 10, topo + 2, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(l.item(), 0, 0);
        g.pose().popPose();
        g.drawString(font, cortar(l.item().getHoverName(), w - 62), x + 52, topo + 2, Cores.BRANCO);
        g.drawString(font, texto("estabelecimento", l.loja()), x + 52, topo + 14, Cores.SUAVE);
        g.drawString(font, texto("disponivel", l.quantidade()), x + 52, topo + 26, Cores.SUAVE);
        g.drawString(font, texto("preco_unidade", dinheiro(l.preco())), x + 10, topo + 48, Cores.OURO);
        g.drawString(font, texto("campo.quantidade"), x + 10, topo + 76, Cores.BRANCO);
        long total = ler(quantidade) * l.preco();
        g.drawString(font, texto("total", dinheiro(total)), x + 10, topo + 98,
                total <= estado.saldo() ? Cores.VERDE : Cores.VERMELHO);
        return dentro(mx, my, x + 8, topo, 36, 36) ? l.item() : ItemStack.EMPTY;
    }

    private ItemStack desenharVenda(GuiGraphics g, int mx, int my) {
        if (estado.estoque().isEmpty()) vazio(g, "vazio.estoque");
        for (int i = 0; i < estado.estoque().size(); i++) {
            LinhaEstoque l = estado.estoque().get(i);
            int cx = x + 8 + i % colunas() * 20;
            int cy = topo + i / colunas() * 20;
            if (cy + 18 > base - 62) break;
            boolean marcado = vendendo != null && vendendo.slot() == l.slot()
                    && vendendo.pokemon().equals(l.pokemon());
            g.fill(cx, cy, cx + 18, cy + 18, marcado ? Cores.SELECIONADO
                    : l.ehPokemon() ? Cores.LINHA_FOCO : Cores.LINHA);
            g.renderItem(l.item(), cx + 1, cy + 1);
            g.renderItemDecorations(font, l.item(), cx + 1, cy + 1, l.total() > 1 ? curto(l.total()) : null);
        }
        int cy = base - 40;
        g.drawString(font, vendendo == null ? texto("escolha_item") : cortar(vendendo.item().getHoverName(), w - 130),
                x + 8, cy - 13, vendendo == null ? Cores.SUAVE : Cores.BRANCO);
        g.drawString(font, texto("campo.quantidade"), x + 8, cy + 4, Cores.BRANCO);
        g.drawString(font, texto("campo.preco"), x + 138, cy + 4, Cores.BRANCO);
        long total = ler(quantidade) * ler(preco);
        long recebe = total - total * estado.taxa() / 100;
        g.drawString(font, texto("voce_recebe", dinheiro(recebe), estado.taxa()), x + 8, cy + 22, Cores.OURO);
        int i = indiceEstoque(mx, my);
        return i < 0 ? ItemStack.EMPTY : estado.estoque().get(i).item();
    }

    private ItemStack desenharAnuncios(GuiGraphics g, int mx, int my) {
        ItemStack dica = ItemStack.EMPTY;
        if (estado.meus().isEmpty()) vazio(g, "vazio.anuncios");
        for (int i = 0; i + rolagem < estado.meus().size() && i < linhasVisiveis(ALTURA_LINHA, 18); i++) {
            Linha l = estado.meus().get(i + rolagem);
            if (desenharLinha(g, l, linhaY(i, 0), 76, mx, my)) dica = l.item();
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return dica;
    }

    private ItemStack desenharVitrines(GuiGraphics g, int mx, int my) {
        ItemStack dica = ItemStack.EMPTY;
        g.drawString(font, texto("minhas_vitrines", estado.vitrines().size(), estado.maxVitrines()), x + 8, topo,
                Cores.OURO);
        if (estado.vitrines().isEmpty()) vazio(g, "vazio.vitrines");
        for (int i = 0; i + rolagem < estado.vitrines().size() && i < linhasVisiveis(ALTURA_LINHA, 32); i++) {
            EstadoPayload.LinhaVitrine v = estado.vitrines().get(i + rolagem);
            int ly = linhaY(i, 13);
            g.fill(x + 6, ly, x + w - 6, ly + 20, Cores.LINHA);
            int livre = w - 202;
            g.drawString(font, cortar(Component.literal(v.nome()), livre), x + 10, ly + 2,
                    v.colocada() && v.ativa() ? Cores.VERDE : Cores.BRANCO);
            Component local = v.colocada() ? Component.literal(v.local()) : texto("vitrine_guardada");
            g.drawString(font, cortar(local, livre), x + 10, ly + 11, Cores.SUAVE);
            for (int j = 0; j < v.previa().size() && j < 3; j++) {
                int cx = x + w - 188 + j * 18;
                g.renderItem(v.previa().get(j), cx, ly + 2);
                if (dentro(mx, my, cx, ly + 2, 16, 16)) dica = v.previa().get(j);
            }
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return dica;
    }

    private ItemStack desenharCarteira(GuiGraphics g) {
        g.fill(x + 8, topo, x + w - 8, topo + 30, Cores.LINHA);
        g.drawCenteredString(font, texto("saldo", dinheiro(estado.saldo())), x + w / 2, topo + 11, Cores.OURO);
        g.drawString(font, texto("enviar_titulo"), x + 10, topo + 42, Cores.BRANCO);
        g.drawString(font, texto("campo.destino"), x + 10, topo + 62, Cores.SUAVE);
        g.drawString(font, texto("campo.valor"), x + 10, topo + 84, Cores.SUAVE);
        return ItemStack.EMPTY;
    }

    private ItemStack desenharLivro(GuiGraphics g) {
        g.drawString(font, texto("totais", dinheiro(estado.totais().faturamento()), dinheiro(estado.totais().taxas()),
                estado.totais().vendas()), x + 8, topo - 3, Cores.OURO);
        List<Registro> linhas = estado.historico();
        if (linhas.isEmpty()) vazio(g, "vazio.livro");
        for (int i = 0; i + rolagem < linhas.size() && i < linhasVisiveis(12, 26); i++) {
            Registro r = linhas.get(i + rolagem);
            int ly = topo + 10 + i * 12;
            g.drawString(font, DATA.format(Instant.ofEpochMilli(r.momento()).atZone(ZoneId.systemDefault())), x + 8, ly,
                    Cores.SUAVE);
            String sinal = (r.valor() > 0 ? "+" : "") + dinheiro(r.valor());
            int largura = font.width(sinal);
            g.drawString(font, sinal, x + w - 8 - largura, ly, r.valor() >= 0 ? Cores.VERDE : Cores.VERMELHO);
            Component oque = texto("registro." + nome(r.tipo()), r.outro(), r.quantidade(), nomeItem(r.item()));
            g.drawString(font, cortar(oque, w - 90 - largura), x + 76, ly, Cores.BRANCO);
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return ItemStack.EMPTY;
    }

    /** Devolve true se o mouse esta sobre o icone. */
    private boolean desenharLinha(GuiGraphics g, Linha l, int ly, int reservado, int mx, int my) {
        g.renderItem(l.item(), x + 9, ly + 2);
        Component valorTexto = texto("preco_curto", dinheiro(l.preco()));
        int larguraValor = font.width(valorTexto);
        int direita = x + w - reservado - 4;
        g.drawString(font, cortar(l.item().getHoverName(), direita - larguraValor - x - 36), x + 30, ly + 2, Cores.BRANCO);
        g.drawString(font, texto("linha_info", l.quantidade(), l.loja()), x + 30, ly + 11, Cores.SUAVE);
        g.drawString(font, valorTexto, direita - larguraValor, ly + 6, Cores.OURO);
        return dentro(mx, my, x + 9, ly + 2, 16, 16);
    }

    private void faixa(GuiGraphics g, int ly, int mx, int my) {
        g.fill(x + 6, ly, x + w - 6, ly + 20, dentro(mx, my, x + 6, ly, w - 12, 20) ? Cores.LINHA_FOCO : Cores.LINHA);
    }

    private void vazio(GuiGraphics g, String chave) {
        g.drawCenteredString(font, texto(chave), x + w / 2, topo + 40, Cores.SUAVE);
    }

    // ---------- utilidades ----------

    private int linhaY(int i, int acima) {
        return topo + acima + i * ALTURA_LINHA;
    }

    private int colunas() {
        return Math.max(1, (w - 16) / 20);
    }

    private int indiceEstoque(double mx, double my) {
        for (int i = 0; i < estado.estoque().size(); i++) {
            int cx = x + 8 + i % colunas() * 20;
            int cy = topo + i / colunas() * 20;
            if (cy + 18 > base - 62) break;
            if (dentro(mx, my, cx, cy, 18, 18)) return i;
        }
        return -1;
    }

    private static boolean dentro(double mx, double my, int ax, int ay, int aw, int ah) {
        return mx >= ax && mx < ax + aw && my >= ay && my < ay + ah;
    }

    private Component cortar(Component c, int largura) {
        if (font.width(c) <= largura) return c;
        return Component.literal(font.plainSubstrByWidth(c.getString(), Math.max(0, largura - 8)) + "...");
    }

    private static Component nomeItem(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (id.isEmpty() || rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return Component.literal(id);
        return BuiltInRegistries.ITEM.get(rl).getDescription();
    }

    private static Component texto(String chave, Object... args) {
        return Component.translatable("pokemarket." + chave, args);
    }

    private static String nome(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    private static String dinheiro(long v) {
        return String.format(Locale.GERMANY, "%,d", v);
    }

    private static String curto(int n) {
        return n < 1000 ? Integer.toString(n) : n / 1000 + "k";
    }

    private static boolean numero(String s) {
        return s.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    private static long ler(String s) {
        return s.isEmpty() ? 0 : Long.parseLong(s);
    }

    private static <T extends Enum<T>> T proximo(T atual, T[] todos) {
        return todos[(atual.ordinal() + 1) % todos.length];
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
