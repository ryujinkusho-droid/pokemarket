package br.riyu.pokemarket.client;

import br.riyu.pokemarket.auction.LeilaoEncerrado.Motivo;
import br.riyu.pokemarket.itemmarket.Categoria;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.itemmarket.Ordem;
import br.riyu.pokemarket.network.AcaoPayload;
import br.riyu.pokemarket.network.EstadoPayload.LinhaEstoque;
import br.riyu.pokemarket.network.Filtro;
import br.riyu.pokemarket.network.LeilaoPayloads;
import br.riyu.pokemarket.network.LeilaoPayloads.Aba;
import br.riyu.pokemarket.network.LeilaoPayloads.Estado;
import br.riyu.pokemarket.network.LeilaoPayloads.LinhaFim;
import br.riyu.pokemarket.network.LeilaoPayloads.LinhaLeilao;
import br.riyu.pokemarket.network.LeilaoPayloads.Passado;
import br.riyu.pokemarket.network.LeilaoPayloads.Pedido;
import br.riyu.pokemarket.network.LeilaoPayloads.Tipo;
import br.riyu.pokemarket.network.LeilaoPayloads.Visao;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tela do Quadro de Leiloes. So desenha o que o servidor mandou; tempo, lance minimo e saldo sao conferidos la. */
public class TelaLeiloes extends Screen {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final int LINHA = 24;

    private Estado estado;
    private Aba aba;
    /** Quando o estado chegou, para contar o tempo entre uma resposta e outra. */
    private long recebido = System.currentTimeMillis();
    private int x, y, w, h, topo, base;
    private int pagina;
    private int relogio;
    private int esperaBusca = -1;
    private UUID requisicao = UUID.randomUUID();

    private String busca = "";
    private FiltroProduto extra = FiltroProduto.NENHUM;
    private LeilaoPayloads.Ordem ordem = LeilaoPayloads.Ordem.ACABANDO;
    private boolean soImediato;
    private boolean acabando;
    private Passado passado = Passado.TODOS;
    private EditBox campoBusca;

    /** Leilao aberto, ou null na lista. */
    private UUID visto;
    private Atributos.Pagina paginaDaFicha = Atributos.Pagina.DADOS;
    private LinhaFim encerrado;
    private String valor = "";
    /** Lance ou compra esperando o segundo clique; null se nenhum. */
    private Tipo confirmando;
    /** O que estava na tela no primeiro clique: se mudar, o servidor recusa. */
    private long valorConfirmado;

    private LinhaEstoque escolhido;
    private boolean revisando;
    private String quantidade = "1";
    private String inicial = "";
    private String imediato = "";
    private int duracao;

    TelaLeiloes(Estado estado) {
        super(Component.translatable("pokemarket.titulo.leiloes"));
        this.estado = estado;
        this.aba = estado.aba();
    }

    void atualizar(Estado novo) {
        if (!novo.abrir() && novo.aba() != aba) return;
        boolean acao = !novo.resultado().chave().isEmpty();
        int lancesAntes = detalhe() == null ? -1 : detalhe().lances();
        estado = novo;
        aba = novo.aba();
        recebido = System.currentTimeMillis();
        pagina = novo.pagina();
        if (acao) {
            requisicao = UUID.randomUUID();
            confirmando = null;
            revisando = false;
            if (novo.resultado().ok()) {
                valor = "";
                if (aba == Aba.CRIAR) {
                    escolhido = null;
                    inicial = "";
                    imediato = "";
                    quantidade = "1";
                }
            }
        }
        boolean fechou = false;
        if (visto != null && detalhe() == null && (acao || --tolerancia <= 0)) {
            visto = null;
            confirmando = null;
            fechou = true;
        }
        boolean mesmoDetalhe = detalhe() != null && detalhe().lances() == lancesAntes;
        // Atualizacao de rotina: nao mexe nos campos que o jogador pode estar preenchendo.
        if (!acao && !fechou && !remontar && !novo.abrir() && (mesmoDetalhe || aba == Aba.CRIAR)) return;
        remontar = false;
        boolean digitando = campoBusca != null && getFocused() == campoBusca;
        rebuildWidgets();
        if (digitando && campoBusca != null) setFocused(campoBusca);
    }

    /** Trocou de aba: a proxima resposta traz dados novos para desenhar. */
    private boolean remontar;
    /** Respostas sem o leilao aberto que ainda podem ser de um pedido feito antes do clique. */
    private int tolerancia;

    private LinhaLeilao detalhe() {
        LinhaLeilao l = estado.destaque().isEmpty() ? null : estado.destaque().get(0);
        return l != null && l.produto().id().equals(visto) ? l : null;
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
        int ax = x + 6;
        int letras = 0;
        for (Aba a : Aba.values()) letras += font.width(Produto.texto("leilao.aba." + nome(a)));
        int folga = Math.min(24, (w - 12 - letras) / Aba.values().length);
        for (Aba a : Aba.values()) {
            Component rotulo = Produto.texto("leilao.aba." + nome(a));
            int largura = font.width(rotulo) + folga;
            addRenderableWidget(new Botao(ax, y + 22, largura - 2, 16, rotulo, a == aba, b -> trocar(a)));
            ax += largura;
        }
        if (detalhe() != null) montarDetalhe(detalhe());
        else if (encerrado != null) voltar();
        else if (aba == Aba.CRIAR) montarCriacao();
        else if (aba == Aba.HISTORICO) montarHistorico();
        else montarLista();
    }

    private void trocar(Aba nova) {
        aba = nova;
        pagina = 0;
        visto = null;
        encerrado = null;
        confirmando = null;
        revisando = false;
        escolhido = null;
        remontar = true;
        rebuildWidgets();
        consultar();
    }

    private void voltar() {
        addRenderableWidget(new Botao(x + 8, base - 16, 80, 15, Produto.texto("botao.voltar"), false, b -> {
            visto = null;
            encerrado = null;
            confirmando = null;
            rebuildWidgets();
            consultar();
        }));
    }

    private int porPagina() {
        return Math.max(1, Math.min(20, (base - topo - 38) / LINHA));
    }

    private int linhaY(int i) {
        return topo + 20 + i * LINHA;
    }

    private void montarLista() {
        if (aba == Aba.ATIVOS) {
            campoBusca = campo(x + 6, topo, w - 234, 40, "busca_leilao", busca, s -> {
                if (s.equals(busca)) return;
                busca = s;
                pagina = 0;
                esperaBusca = 8;
            });
            addRenderableWidget(new Botao(x + w - 224, topo, 50, 16, Produto.texto("botao.filtros"),
                    !extra.equals(FiltroProduto.NENHUM), b -> minecraft.setScreen(new TelaFiltros(this, extra, f -> {
                extra = f;
                pagina = 0;
                consultar();
            }))));
            addRenderableWidget(new Botao(x + w - 172, topo, 46, 16, Produto.texto("so_imediato"), soImediato, b -> {
                soImediato = !soImediato;
                pagina = 0;
                consultar();
            }));
            addRenderableWidget(new Botao(x + w - 124, topo, 38, 16, Produto.texto("so_acabando"), acabando, b -> {
                acabando = !acabando;
                pagina = 0;
                consultar();
            }));
            addRenderableWidget(new Botao(x + w - 84, topo, 78, 16, Produto.texto("leilao.ordem." + nome(ordem)), false,
                    b -> {
                var todas = LeilaoPayloads.Ordem.values();
                ordem = todas[(ordem.ordinal() + 1) % todas.length];
                pagina = 0;
                consultar();
            }));
        }
        for (int i = 0; i < estado.linhas().size() && i < porPagina(); i++) {
            UUID id = estado.linhas().get(i).produto().id();
            addRenderableWidget(new Botao(x + w - 50, linhaY(i) + 4, 42, 14, Produto.texto("botao.ver"), false, b -> {
                visto = id;
                tolerancia = 3;
                valor = "";
                consultar();
            }));
        }
        paginador();
    }

    private void montarHistorico() {
        addRenderableWidget(new Botao(x + 6, topo, 150, 16, Produto.texto("passado." + nome(passado)), false, b -> {
            passado = Passado.values()[(passado.ordinal() + 1) % Passado.values().length];
            pagina = 0;
            consultar();
        }));
        for (int i = 0; i < estado.historico().size() && i < porPagina(); i++) {
            LinhaFim f = estado.historico().get(i);
            addRenderableWidget(new Botao(x + w - 50, linhaY(i) + 4, 42, 14, Produto.texto("botao.ver"), false, b -> {
                encerrado = f;
                rebuildWidgets();
            }));
        }
        paginador();
    }

    private void paginador() {
        Botao antes = new Botao(x + w / 2 - 50, base - 15, 16, 14, Component.literal("<"), false, b -> virar(-1));
        Botao depois = new Botao(x + w / 2 + 34, base - 15, 16, 14, Component.literal(">"), false, b -> virar(1));
        antes.active = estado.pagina() > 0;
        depois.active = estado.pagina() + 1 < estado.paginas();
        addRenderableWidget(antes);
        addRenderableWidget(depois);
    }

    private void virar(int passo) {
        pagina += passo;
        consultar();
    }

    private int direita() {
        return x + w / 2 + 6;
    }

    private void montarDetalhe(LinhaLeilao l) {
        voltar();
        if (Atributos.tem(l.produto())) {
            for (Botao b : Atributos.botoes(font, x + 8, topo + Produto.ABAS, paginaDaFicha, true, p -> {
                paginaDaFicha = p;
                rebuildWidgets();
            })) addRenderableWidget(b);
        }
        int dx = direita();
        int dw = w / 2 - 14;
        if (l.produto().meu() || aba == Aba.MEUS) {
            Botao cancelar = new Botao(dx, base - 16, dw, 15, Produto.texto("botao.cancelar_leilao"), false, b ->
                    pedir(Tipo.CANCELAR, visto, 0, 0, 0, 0, 0, ""));
            cancelar.active = l.lances() == 0;
            addRenderableWidget(cancelar);
            if (l.produto().meu()) return;
        }
        if (confirmando != null) {
            addRenderableWidget(new Botao(dx, topo + 96, dw, 18, Produto.texto("botao.confirmar_valor",
                    Produto.dinheiro(valorConfirmado)), true, b ->
                    pedir(confirmando, visto, 0, 0, valorConfirmado, 0, 0, "")));
            addRenderableWidget(new Botao(dx, topo + 118, dw, 15, Produto.texto("botao.desistir"), false, b -> {
                confirmando = null;
                rebuildWidgets();
            }));
            return;
        }
        campo(dx, topo + 96, dw - 76, 13, "lance", valor, s -> valor = s).setFilter(TelaLeiloes::numero);
        Botao lance = new Botao(dx + dw - 72, topo + 96, 72, 16, Produto.texto("botao.dar_lance"), false, b ->
                confirmar(Tipo.LANCE, valor.isEmpty() ? detalhe().minimo() : Long.parseLong(valor)));
        lance.active = !l.lidero();
        addRenderableWidget(lance);
        if (l.imediato() > 0) {
            addRenderableWidget(new Botao(dx, topo + 116, dw, 16, Produto.texto("botao.comprar_agora",
                    Produto.dinheiro(l.imediato())), false, b -> confirmar(Tipo.COMPRAR, l.imediato())));
        }
    }

    private void confirmar(Tipo tipo, long quanto) {
        confirmando = tipo;
        valorConfirmado = quanto;
        rebuildWidgets();
    }

    private void montarCriacao() {
        if (estado.variasLojas() && !revisando) {
            addRenderableWidget(new Botao(x + w - 96, topo - 4, 90, 14, Produto.texto("botao.trocar_loja"), false, b -> {
                escolhido = null;
                remontar = true;
                pedir(Tipo.TROCAR_LOJA, AcaoPayload.SEM_ALVO, 0, 0, 0, 0, 0, "");
            }));
        }
        if (estado.loja().isEmpty()) return;
        int cy = base - 58;
        if (revisando) {
            addRenderableWidget(new Botao(x + 10, base - 22, 90, 18, Produto.texto("botao.voltar"), false, b -> {
                revisando = false;
                rebuildWidgets();
            }));
            addRenderableWidget(new Botao(x + w - 110, base - 22, 100, 18, Produto.texto("botao.publicar"), false, b ->
                    publicar()));
            return;
        }
        EditBox qtd = campo(x + 70, cy, 40, 4, "quantidade", quantidade, s -> quantidade = s);
        qtd.setFilter(TelaLeiloes::numero);
        qtd.setEditable(escolhido == null || !escolhido.ehPokemon());
        campo(x + 200, cy, w - 210, 13, "lance", inicial, s -> inicial = s).setFilter(TelaLeiloes::numero);
        if (estado.permiteImediato()) {
            campo(x + 200, cy + 20, w - 210, 13, "opcional", imediato, s -> imediato = s).setFilter(TelaLeiloes::numero);
        }
        addRenderableWidget(new Botao(x + 8, cy + 20, 102, 16, Produto.texto("duracao", horas()), false, b -> {
            duracao = (duracao + 1) % Math.max(1, estado.horas().size());
            rebuildWidgets();
        }));
        Botao continuar = new Botao(x + w - 98, cy + 41, 90, 16, Produto.texto("botao.continuar"), false, b -> {
            if (inicial.isEmpty() || quantidade.isEmpty()) return;
            revisando = true;
            rebuildWidgets();
        });
        continuar.active = escolhido != null;
        addRenderableWidget(continuar);
    }

    private int horas() {
        return estado.horas().isEmpty() ? 0 : estado.horas().get(duracao % estado.horas().size());
    }

    private void publicar() {
        long imediatoPedido = ler(imediato);
        if (escolhido.ehPokemon()) {
            pedir(Tipo.CRIAR_POKEMON, escolhido.pokemon(), escolhido.slot(), 1, ler(inicial), imediatoPedido, horas(), "");
        } else {
            pedir(Tipo.CRIAR_ITEM, AcaoPayload.SEM_ALVO, escolhido.slot(), (int) ler(quantidade), ler(inicial),
                    imediatoPedido, horas(), MercadoItens.idDe(escolhido.item()));
        }
    }

    private EditBox campo(int cx, int cy, int largura, int max, String dica, String atual, Consumer<String> aoMudar) {
        EditBox e = new EditBox(font, cx, cy, largura, 16, Produto.texto("campo." + dica));
        e.setMaxLength(max);
        e.setValue(atual);
        e.setHint(Produto.texto("campo." + dica));
        e.setResponder(aoMudar);
        return addRenderableWidget(e);
    }

    // ---------- pedidos ----------

    private void consultar() {
        esperaBusca = -1;
        pedir(Tipo.CONSULTAR, visto == null ? AcaoPayload.SEM_ALVO : visto, 0, 0, 0, 0, 0, "");
    }

    private void pedir(Tipo tipo, UUID alvo, int slot, int qtd, long quanto, long imediatoPedido, int horas, String item) {
        Filtro f = new Filtro(busca, TelaMercado.itensComNome(busca), "", Categoria.TODOS, Ordem.RECENTES, pagina,
                porPagina(), extra);
        PacketDistributor.sendToServer(new Pedido(requisicao, tipo, alvo, slot, qtd, quanto, imediatoPedido, horas, item,
                aba, new Visao(f, ordem, soImediato, acabando, passado)));
    }

    /** Pergunta de novo a cada 2 segundos, para todos verem o mesmo lance e o mesmo tempo. */
    @Override
    public void tick() {
        if (++relogio == 1 || relogio % 40 == 0 && aba != Aba.HISTORICO && !revisando) consultar();
        if (esperaBusca > 0 && --esperaBusca == 0) consultar();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int botao) {
        if (super.mouseClicked(mx, my, botao)) return true;
        int i = estoqueSob(mx, my);
        if (i < 0) return false;
        escolhido = estado.estoque().get(i);
        quantidade = Integer.toString(escolhido.total());
        rebuildWidgets();
        return true;
    }

    private int estoqueSob(double mx, double my) {
        if (aba != Aba.CRIAR || revisando) return -1;
        for (int i = 0; i < estado.estoque().size(); i++) {
            int cx = celulaX(i);
            int cy = celulaY(i);
            if (cy + 18 > base - 76) break;
            if (mx >= cx && mx < cx + 18 && my >= cy && my < cy + 18) return i;
        }
        return -1;
    }

    private int celulaX(int i) {
        return x + 8 + i % ((w - 16) / 20) * 20;
    }

    private int celulaY(int i) {
        return topo + 12 + i / ((w - 16) / 20) * 20;
    }

    // ---------- desenho ----------

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
        renderTransparentBackground(g);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Cores.BORDA);
        g.fill(x, y, x + w, y + h, Cores.FUNDO);
        g.fill(x, y, x + w, y + 19, Cores.TOPO);
        g.fill(x, y + 19, x + w, y + 20, Cores.BORDA);
        g.drawString(font, title, x + 7, y + 6, Cores.BRANCO);
        Component saldo = Produto.texto("saldo", Produto.dinheiro(estado.saldo()));
        g.drawString(font, saldo, x + w - 7 - font.width(saldo), y + 6, Cores.OURO);
        if (detalhe() != null || encerrado != null || aba == Aba.CRIAR) return;
        int n = aba == Aba.HISTORICO ? estado.historico().size() : estado.linhas().size();
        for (int i = 0; i < n && i < porPagina(); i++) {
            g.fill(x + 6, linhaY(i), x + w - 6, linhaY(i) + LINHA - 2, Cores.LINHA);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float parcial) {
        super.render(g, mx, my, parcial);
        ItemStack dica = ItemStack.EMPTY;
        if (detalhe() != null) desenharDetalhe(g, detalhe());
        else if (encerrado != null) desenharEncerrado(g, encerrado);
        else if (aba == Aba.CRIAR) dica = desenharCriacao(g, mx, my);
        else if (aba == Aba.HISTORICO) desenharHistorico(g);
        else dica = desenharLista(g, mx, my);
        if (!estado.resultado().chave().isEmpty()) {
            g.drawString(font, Produto.texto("msg." + estado.resultado().chave()), x + 7, y + h - 13,
                    estado.resultado().ok() ? Cores.VERDE : Cores.VERMELHO);
        }
        if (!dica.isEmpty()) g.renderTooltip(font, dica, mx, my);
    }

    private String falta(LinhaLeilao l) {
        return Tempo.curto(l.falta() - (System.currentTimeMillis() - recebido));
    }

    private void vazio(GuiGraphics g, String chave) {
        g.drawCenteredString(font, Produto.texto(chave), x + w / 2, topo + 50, Cores.SUAVE);
    }

    private void numeroDaPagina(GuiGraphics g) {
        g.drawCenteredString(font, estado.pagina() + 1 + " / " + estado.paginas(), x + w / 2, base - 12, Cores.BRANCO);
    }

    private ItemStack desenharLista(GuiGraphics g, int mx, int my) {
        ItemStack dica = ItemStack.EMPTY;
        if (aba != Aba.ATIVOS) g.drawString(font, Produto.texto("leilao.titulo." + nome(aba)), x + 8, topo + 4, Cores.OURO);
        if (estado.linhas().isEmpty()) vazio(g, "vazio.leiloes");
        for (int i = 0; i < estado.linhas().size() && i < porPagina(); i++) {
            LinhaLeilao l = estado.linhas().get(i);
            int ly = linhaY(i);
            g.renderItem(l.produto().item(), x + 9, ly + 3);
            g.renderItemDecorations(font, l.produto().item(), x + 9, ly + 3,
                    l.produto().quantidade() > 1 ? Integer.toString(l.produto().quantidade()) : null);
            String tempo = falta(l);
            int larguraTempo = font.width(tempo);
            g.drawString(font, tempo, x + w - 56 - larguraTempo, ly + 7, Cores.SUAVE);
            int livre = w - 96 - larguraTempo;
            g.drawString(font, cortar(l.produto().item().getHoverName().getString(), livre), x + 30, ly + 2, Cores.BRANCO);
            Component preco = Produto.texto(l.lidero() ? "leilao.linha_lidero" : l.lances() == 0 ? "leilao.linha_inicial"
                    : "leilao.linha_lance", Produto.dinheiro(l.produto().preco()), l.lances(), l.produto().loja());
            g.drawString(font, cortar(preco.getString(), livre), x + 30, ly + 12, l.lidero() ? Cores.VERDE : Cores.OURO);
            if (mx >= x + 9 && mx < x + 25 && my >= ly + 3 && my < ly + 19) dica = l.produto().item();
        }
        numeroDaPagina(g);
        return dica;
    }

    private void desenharDetalhe(GuiGraphics g, LinhaLeilao l) {
        Produto.desenharFicha(g, font, l.produto(), paginaDaFicha, x + 8, topo, w / 2 - 14, base - 20);
        int dx = direita();
        g.fill(dx - 7, topo, dx - 6, base - 20, Cores.BORDA);
        Component[] linhas = {Produto.texto("leilao.falta", falta(l)),
                Produto.texto(l.lances() == 0 ? "leilao.inicial" : "leilao.atual", Produto.dinheiro(l.produto().preco())),
                Produto.texto("leilao.minimo", Produto.dinheiro(l.minimo())), Produto.texto("leilao.lances", l.lances()),
                l.imediato() > 0 ? Produto.texto("leilao.imediato", Produto.dinheiro(l.imediato())) : Component.empty(),
                l.extensoes() > 0 ? Produto.texto("leilao.extensoes", l.extensoes()) : Component.empty()};
        for (int i = 0; i < linhas.length; i++) {
            g.drawString(font, linhas[i], dx, topo + 2 + i * 12, i == 0 ? Cores.BRANCO : i < 3 ? Cores.OURO : Cores.SUAVE);
        }
        if (l.lidero()) g.drawString(font, Produto.texto("leilao.lidero"), dx, topo + 78, Cores.VERDE);
        else if (confirmando != null) {
            g.drawWordWrap(font, Produto.texto(confirmando == Tipo.LANCE ? "leilao.confirma_lance"
                    : "leilao.confirma_compra"), dx, topo + 74, w / 2 - 14, Cores.BRANCO);
        }
    }

    private ItemStack desenharCriacao(GuiGraphics g, int mx, int my) {
        if (estado.loja().isEmpty()) {
            g.drawWordWrap(font, Produto.texto("vazio.sem_loja"), x + 20, topo + 40, w - 40, Cores.SUAVE);
            return ItemStack.EMPTY;
        }
        if (revisando) {
            g.renderItem(escolhido.item(), x + 10, topo + 2);
            g.drawString(font, cortar(escolhido.item().getHoverName().getString(), w - 44), x + 32, topo + 6, Cores.OURO);
            long imediatoPedido = ler(imediato);
            g.drawWordWrap(font, Produto.texto(imediatoPedido > 0 ? "leilao.revisao_imediato" : "leilao.revisao",
                    quantidade, Produto.dinheiro(ler(inicial)), horas(), estado.taxa(), estado.loja(),
                    Produto.dinheiro(imediatoPedido)), x + 10, topo + 26, w - 20, Cores.BRANCO);
            return ItemStack.EMPTY;
        }
        g.drawString(font, cortar(Produto.texto("leilao.da_loja", estado.loja()).getString(), w - 110), x + 8, topo, Cores.SUAVE);
        if (estado.estoque().isEmpty()) vazio(g, "vazio.leilao_estoque");
        for (int i = 0; i < estado.estoque().size(); i++) {
            LinhaEstoque l = estado.estoque().get(i);
            int cx = celulaX(i);
            int cy = celulaY(i);
            if (cy + 18 > base - 76) break;
            boolean marcado = escolhido != null && escolhido.slot() == l.slot() && escolhido.pokemon().equals(l.pokemon());
            g.fill(cx, cy, cx + 18, cy + 18, marcado ? Cores.SELECIONADO : l.ehPokemon() ? Cores.LINHA_FOCO : Cores.LINHA);
            g.renderItem(l.item(), cx + 1, cy + 1);
            g.renderItemDecorations(font, l.item(), cx + 1, cy + 1, l.total() > 1 ? Integer.toString(l.total()) : null);
        }
        int cy = base - 58;
        g.drawString(font, escolhido == null ? Produto.texto("escolha_item")
                : Component.literal(cortar(escolhido.item().getHoverName().getString(), w - 20)), x + 8, cy - 13,
                escolhido == null ? Cores.SUAVE : Cores.BRANCO);
        g.drawString(font, Produto.texto("campo.quantidade"), x + 8, cy + 4, Cores.BRANCO);
        g.drawString(font, Produto.texto("leilao.campo_inicial"), x + 118, cy + 4, Cores.BRANCO);
        if (estado.permiteImediato()) {
            g.drawString(font, Produto.texto("leilao.campo_imediato"), x + 118, cy + 24, Cores.BRANCO);
        }
        int i = estoqueSob(mx, my);
        return i < 0 ? ItemStack.EMPTY : estado.estoque().get(i).item();
    }

    private static Component nomeDe(LinhaFim f) {
        return f.imagem().isEmpty() ? Component.literal(f.nome()) : f.imagem().getHoverName();
    }

    private void desenharHistorico(GuiGraphics g) {
        if (estado.historico().isEmpty()) vazio(g, "vazio.historico_leilao");
        for (int i = 0; i < estado.historico().size() && i < porPagina(); i++) {
            LinhaFim f = estado.historico().get(i);
            int ly = linhaY(i);
            g.renderItem(f.imagem(), x + 9, ly + 3);
            String quando = quando(f);
            int largura = font.width(quando);
            g.drawString(font, quando, x + w - 56 - largura, ly + 7, Cores.SUAVE);
            int livre = w - 96 - largura;
            g.drawString(font, cortar(nomeDe(f).getString(), livre), x + 30, ly + 2, Cores.BRANCO);
            Component fim = f.vencedor().isEmpty() ? Produto.texto("motivo." + nome(f.motivo()))
                    : Produto.texto("leilao.vendido", f.vencedor(), Produto.dinheiro(f.valor()));
            g.drawString(font, cortar(fim.getString(), livre), x + 30, ly + 12,
                    f.vencedor().isEmpty() ? Cores.SUAVE : Cores.OURO);
        }
        numeroDaPagina(g);
    }

    private static String quando(LinhaFim f) {
        return DATA.format(Instant.ofEpochMilli(f.quando()).atZone(ZoneId.systemDefault()));
    }

    private void desenharEncerrado(GuiGraphics g, LinhaFim f) {
        g.renderItem(f.imagem(), x + 10, topo + 2);
        g.drawString(font, cortar(nomeDe(f).getString() + " x" + f.quantidade(), w - 44), x + 32, topo + 6, Cores.OURO);
        boolean vendeu = f.motivo() == Motivo.VENDA || f.motivo() == Motivo.IMEDIATA;
        List<Component> linhas = vendeu ? List.of(Produto.texto("motivo." + nome(f.motivo())), Produto.texto("fim.loja", f.loja()),
                Produto.texto("fim.vencedor", f.vencedor()), Produto.texto("fim.valor", Produto.dinheiro(f.valor())),
                Produto.texto("fim.taxa", Produto.dinheiro(f.taxa())),
                Produto.texto("fim.recebido", Produto.dinheiro(f.valor() - f.taxa())),
                Produto.texto("leilao.lances", f.lances()), Produto.texto("leilao.extensoes", f.extensoes()),
                Produto.texto("fim.quando", quando(f)))
                : List.of(Produto.texto("motivo." + nome(f.motivo())), Produto.texto("fim.loja", f.loja()),
                Produto.texto("leilao.lances", f.lances()), Produto.texto("fim.quando", quando(f)));
        for (int i = 0; i < linhas.size(); i++) {
            g.drawString(font, cortar(linhas.get(i).getString(), w - 20), x + 10, topo + 28 + i * 12, Cores.BRANCO);
        }
    }

    // ---------- utilidades ----------

    private String cortar(String s, int largura) {
        return font.width(s) <= largura ? s : font.plainSubstrByWidth(s, Math.max(0, largura - 8)) + "...";
    }

    private static String nome(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    private static boolean numero(String s) {
        return s.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    private static long ler(String s) {
        return s.isEmpty() ? 0 : Long.parseLong(s);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
