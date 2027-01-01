package br.riyu.pokemarket.client;

import br.riyu.pokemarket.itemmarket.Categoria;
import br.riyu.pokemarket.itemmarket.FiltroProduto;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.itemmarket.Ordem;
import br.riyu.pokemarket.network.Aba;
import br.riyu.pokemarket.network.AcaoPayload;
import br.riyu.pokemarket.network.EstadoPayload;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import br.riyu.pokemarket.network.EstadoPayload.LinhaEstoque;
import br.riyu.pokemarket.network.Filtro;
import br.riyu.pokemarket.shops.ImagemPronta;
import br.riyu.pokemarket.shops.Permissao;
import br.riyu.pokemarket.shops.Ramo;
import br.riyu.pokemarket.transactions.Registro;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tela do balcao. So mostra o que o servidor mandou e envia pedidos; nenhuma conta daqui vale como verdade. */
public class TelaMercado extends Screen {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final int ALTURA_LINHA = 22;

    private EstadoPayload estado;
    private Aba aba;
    private int x, y, w, h, topo, base;

    private String busca = "";
    /** Id da loja da vitrine clicada; vazio mostra todas. */
    private String loja;
    private Categoria categoria = Categoria.TODOS;
    private Ordem ordem = Ordem.RECENTES;
    private FiltroProduto extra = FiltroProduto.NENHUM;
    private int pagina;
    private int rolagem;
    private int esperaBusca = -1;

    private Linha comprando;
    private Atributos.Pagina paginaDoGrafico = Atributos.Pagina.IVS;
    private LinhaEstoque vendendo;
    /** Anuncio com o preco sendo trocado. */
    private Linha reajustando;
    /** Funcionario selecionado na aba Loja. */
    private UUID funcionario;
    private String contratado = "";

    /** Telas dentro da aba Minhas Lojas. */
    private enum Modo { LISTA, DETALHE, CRIAR, CONFIRMAR, EXCLUIR, TRANSFERIR }

    private Modo modo = Modo.LISTA;
    private UUID lojaVista;
    private String nomeNovo = "";
    private Ramo ramoNovo = Ramo.GERAL;
    private int brasaoNovo;
    private String digitado = "";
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
        this.loja = estado.filtro();
        this.comprando = primeiro(estado.destaque());
    }

    private static Linha primeiro(List<Linha> linhas) {
        return linhas.isEmpty() ? null : linhas.get(0);
    }

    void atualizar(EstadoPayload novo) {
        // Resposta atrasada de uma aba que o jogador ja trocou.
        // Se a permissao acabou, o servidor manda de volta para o mercado.
        if (!novo.abrir() && novo.aba() != aba && aba.visivel(novo.permissoes())) return;
        estado = novo;
        aba = novo.aba();
        pagina = novo.pagina();
        if (novo.abrir()) loja = novo.filtro();
        requisicao = UUID.randomUUID();
        if (novo.resultado().ok() && !novo.resultado().chave().isEmpty()) {
            comprando = null;
            vendendo = null;
            reajustando = null;
            contratado = "";
            nomeNovo = "";
            digitado = "";
            modo = modo == Modo.EXCLUIR || modo == Modo.TRANSFERIR || modo == Modo.DETALHE ? Modo.DETALHE : Modo.LISTA;
            quantidade = "1";
            preco = "";
            valor = "";
        } else if (comprando != null || novo.abrir()) {
            comprando = primeiro(novo.destaque());
        }
        if (!novo.resultado().ok() && modo == Modo.CONFIRMAR) modo = Modo.CRIAR;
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

        // Cada aba tem a largura do proprio nome, e so aparecem as que este jogador pode usar.
        List<Aba> abas = Arrays.stream(Aba.values()).filter(a -> a.visivel(estado.permissoes())).toList();
        int letras = abas.stream().mapToInt(a -> font.width(texto("aba." + nome(a)))).sum();
        int folga = Math.min(24, (w - 12 - letras) / abas.size());
        int ax = x + 6;
        for (Aba alvo : abas) {
            Component rotulo = texto("aba." + nome(alvo));
            int largura = font.width(rotulo) + folga;
            addRenderableWidget(new Botao(ax, y + 22, largura - 2, 16, rotulo, alvo == aba, b -> trocarAba(alvo)));
            ax += largura;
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
            case LOJA -> montarLoja();
            case LOJAS -> montarLojas();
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
        addRenderableWidget(new Botao(x + w - 76, base - 15, 70, 14, texto("botao.filtros"),
                !extra.equals(FiltroProduto.NENHUM), b -> minecraft.setScreen(new TelaFiltros(this, extra, f -> {
            extra = f;
            pagina = 0;
            consultar();
        }))));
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

    /** Em janelas estreitas nao ha lugar ao lado do preco, e o grafico fica de fora. */
    private boolean comGrafico() {
        return w >= 340 && Atributos.tem(comprando);
    }

    private void montarCompra() {
        if (comGrafico()) {
            for (Botao b : Atributos.botoes(font, x + 212, topo + 30, paginaDoGrafico, false, p -> {
                paginaDoGrafico = p;
                rebuildWidgets();
            })) addRenderableWidget(b);
        }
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
        anunciar.active = vendendo != null && tem(Permissao.ANUNCIOS);
        addRenderableWidget(anunciar);
        if (tem(Permissao.ESTOQUE)) addRenderableWidget(new Botao(x + w - 110, base - 59, 104, 16, texto("botao.estoque"), false, b ->
                pedir(AcaoPayload.Tipo.ABRIR_ESTOQUE, AcaoPayload.SEM_ALVO, 0, 0, 0, "")));
    }

    private boolean tem(Permissao p) {
        return p.em(estado.permissoes());
    }

    private void montarAnuncios() {
        if (reajustando != null) {
            campo(x + 90, topo + 72, 80, preco, 10, "preco", s -> preco = s).setFilter(TelaMercado::numero);
            addRenderableWidget(new Botao(x + 10, base - 22, 90, 18, texto("botao.voltar"), false, b -> {
                reajustando = null;
                rebuildWidgets();
            }));
            addRenderableWidget(new Botao(x + w - 110, base - 22, 100, 18, texto("botao.salvar"), false, b ->
                    pedir(AcaoPayload.Tipo.MUDAR_PRECO, reajustando.id(), 0, 0, ler(preco), "")));
            return;
        }
        int visiveis = linhasVisiveis(ALTURA_LINHA, 18);
        montarRolagem(estado.meus().size(), visiveis);
        for (int i = 0; i < visiveis && i + rolagem < estado.meus().size(); i++) {
            Linha l = estado.meus().get(i + rolagem);
            if (tem(Permissao.ANUNCIOS)) {
                addRenderableWidget(new Botao(x + w - 68, linhaY(i, 0) + 3, 58, 14, texto("botao.cancelar"), false,
                        b -> pedir(AcaoPayload.Tipo.CANCELAR, l.id(), 0, 0, 0, "")));
            }
            if (tem(Permissao.PRECOS)) {
                addRenderableWidget(new Botao(x + w - 112, linhaY(i, 0) + 3, 42, 14, texto("botao.preco"), false, b -> {
                    reajustando = l;
                    preco = Long.toString(l.preco());
                    rebuildWidgets();
                }));
            }
        }
    }

    // Aba Loja: a identidade em cima, a equipe embaixo (nomes a esquerda, permissoes a direita).
    private static final int EQUIPE_VISIVEL = 5;

    private void montarLoja() {
        EstadoPayload.DadosLoja l = estado.loja();
        int terco = (w - 20) / 3;
        Botao brasao = new Botao(x + w - 112, topo - 1, 104, 16, texto("botao.brasao"), false, b ->
                pedir(AcaoPayload.Tipo.ABRIR_BRASAO, AcaoPayload.SEM_ALVO, 0, 0, 0, ""));
        Botao aberta = new Botao(x + 8, topo + 20, terco, 16, texto(l.aberta() ? "loja_aberta" : "loja_fechada"),
                l.aberta(), b -> pedir(AcaoPayload.Tipo.ABRIR_LOJA, AcaoPayload.SEM_ALVO, 0, 0, 0, ""));
        Botao dono = new Botao(x + 10 + terco, topo + 20, terco, 16,
                texto(l.donoVisivel() ? "dono_visivel" : "dono_oculto"), l.donoVisivel(), b ->
                pedir(AcaoPayload.Tipo.MOSTRAR_DONO, AcaoPayload.SEM_ALVO, 0, 0, 0, ""));
        Ramo seguinte = proximo(l.ramo(), Ramo.values());
        Botao ramo = new Botao(x + 12 + 2 * terco, topo + 20, terco, 16, texto("ramo." + nome(l.ramo())), false, b ->
                pedir(AcaoPayload.Tipo.MUDAR_RAMO, AcaoPayload.SEM_ALVO, seguinte.ordinal(), 0, 0, ""));
        for (Botao b : List.of(brasao, aberta, dono, ramo)) {
            b.active = l.souDono();
            addRenderableWidget(b);
        }
        campo(x + 70, topo + 42, w - 148, contratado, 16, "funcionario", s -> contratado = s);
        addRenderableWidget(new Botao(x + w - 74, topo + 42, 66, 16, texto("botao.adicionar"), false, b ->
                pedir(AcaoPayload.Tipo.CONTRATAR, AcaoPayload.SEM_ALVO, 0, 0, 0, contratado.trim())));

        List<EstadoPayload.Funcionario> equipe = l.equipe();
        montarRolagem(equipe.size(), EQUIPE_VISIVEL);
        int coluna = (w - 20) / 3;
        for (int i = 0; i < EQUIPE_VISIVEL && i + rolagem < equipe.size(); i++) {
            EstadoPayload.Funcionario f = equipe.get(i + rolagem);
            addRenderableWidget(new Botao(x + 8, topo + 63 + i * 17, coluna, 15, cortar(Component.literal(f.nome()),
                    coluna - 6), f.id().equals(funcionario), b -> {
                funcionario = f.id();
                rebuildWidgets();
            }));
        }
        EstadoPayload.Funcionario f = escolhido();
        if (f == null) return;
        Permissao[] todas = Permissao.values();
        for (int i = 0; i < todas.length; i++) {
            Permissao p = todas[i];
            boolean ligada = p.em(f.permissoes());
            Botao b = new Botao(x + 12 + coluna + i % 2 * coluna, topo + 63 + i / 2 * 17, coluna - 2, 15,
                    texto("permissao." + nome(p)), ligada, z -> pedir(AcaoPayload.Tipo.PERMISSOES, f.id(),
                    f.permissoes() ^ p.bit(), 0, 0, ""));
            b.active = l.souDono() || (tem(p) && p != Permissao.FUNCIONARIOS);
            addRenderableWidget(b);
        }
        addRenderableWidget(new Botao(x + 12 + coluna, topo + 118, 2 * coluna - 2, 15, texto("botao.demitir"), false,
                b -> pedir(AcaoPayload.Tipo.DEMITIR, f.id(), 0, 0, 0, "")));
    }

    // Aba Minhas Lojas.

    private EstadoPayload.LinhaLoja vista() {
        return estado.minhas().lojas().stream().filter(l -> l.id().equals(lojaVista)
                && l.situacao() != EstadoPayload.Situacao.OFERTA).findFirst().orElse(null);
    }

    private void ir(Modo novo) {
        modo = novo;
        digitado = "";
        rebuildWidgets();
    }

    private void montarLojas() {
        // A resposta do servidor ainda nao chegou.
        if (estado.minhas() == null) return;
        if ((modo == Modo.DETALHE || modo == Modo.EXCLUIR || modo == Modo.TRANSFERIR) && vista() == null) {
            modo = Modo.LISTA;
        }
        switch (modo) {
            case LISTA -> montarListaDeLojas();
            case DETALHE -> montarDetalhe(vista());
            case CRIAR -> montarCriacao();
            case CONFIRMAR -> rodapeDeModo(Modo.CRIAR, texto("botao.criar_loja"), b ->
                    pedir(AcaoPayload.Tipo.CRIAR_LOJA, AcaoPayload.SEM_ALVO, ramoNovo.ordinal(), brasaoNovo, 0,
                            nomeNovo.trim()));
            case EXCLUIR -> {
                String nome = vista().nome();
                Botao excluir = rodapeDeModo(Modo.DETALHE, texto("botao.excluir_loja"), b ->
                        pedir(AcaoPayload.Tipo.EXCLUIR_LOJA, lojaVista, 0, 0, 0, digitado));
                excluir.active = digitado.trim().equalsIgnoreCase(nome);
                campo(x + 10, base - 44, w - 20, digitado, 32, "nome_loja", s -> {
                    digitado = s;
                    excluir.active = s.trim().equalsIgnoreCase(nome);
                });
            }
            case TRANSFERIR -> {
                campo(x + 10, base - 44, w - 20, digitado, 16, "funcionario", s -> digitado = s);
                rodapeDeModo(Modo.DETALHE, texto("botao.oferecer"), b -> {
                    if (!digitado.isBlank()) pedir(AcaoPayload.Tipo.OFERECER_LOJA, lojaVista, 0, 0, 0, digitado.trim());
                });
            }
        }
    }

    private Botao rodapeDeModo(Modo volta, Component acao, Button.OnPress aoConfirmar) {
        addRenderableWidget(new Botao(x + 10, base - 22, 90, 18, texto("botao.voltar"), false, b -> ir(volta)));
        return addRenderableWidget(new Botao(x + w - 110, base - 22, 100, 18, acao, false, aoConfirmar));
    }

    private void montarListaDeLojas() {
        EstadoPayload.MinhasLojas m = estado.minhas();
        int visiveis = linhasVisiveis(ALTURA_LINHA, 32);
        montarRolagem(m.lojas().size(), visiveis);
        for (int i = 0; i < visiveis && i + rolagem < m.lojas().size(); i++) {
            EstadoPayload.LinhaLoja l = m.lojas().get(i + rolagem);
            int ly = linhaY(i, 13) + 3;
            if (l.situacao() == EstadoPayload.Situacao.OFERTA) {
                addRenderableWidget(new Botao(x + w - 128, ly, 58, 14, texto("botao.aceitar"), false, b ->
                        pedir(AcaoPayload.Tipo.RESPONDER_OFERTA, l.id(), 1, 0, 0, "")));
                addRenderableWidget(new Botao(x + w - 68, ly, 58, 14, texto("botao.recusar"), false, b ->
                        pedir(AcaoPayload.Tipo.RESPONDER_OFERTA, l.id(), 0, 0, 0, "")));
            } else {
                addRenderableWidget(new Botao(x + w - 68, ly, 58, 14, texto("botao.ver"), false, b -> {
                    lojaVista = l.id();
                    ir(Modo.DETALHE);
                }));
            }
        }
        Botao criar = new Botao(x + 6, base - 15, 90, 14, texto("botao.criar_loja"), false, b -> ir(Modo.CRIAR));
        criar.active = m.podeCriar() && minhasLojas() < m.maximo();
        addRenderableWidget(criar);
    }

    private long minhasLojas() {
        return estado.minhas().lojas().stream().filter(l -> l.situacao() != EstadoPayload.Situacao.OFERTA).count();
    }

    private void montarDetalhe(EstadoPayload.LinhaLoja l) {
        addRenderableWidget(new Botao(x + 6, base - 15, 90, 14, texto("botao.voltar"), false, b -> ir(Modo.LISTA)));
        if (l.situacao() == EstadoPayload.Situacao.ENCERRANDO) {
            acaoDaLoja(0, 0, 2, "botao.manter_loja", b -> pedir(AcaoPayload.Tipo.MANTER_LOJA, l.id(), 0, 0, 0, ""));
            acaoDaLoja(1, 0, 2, "aba.livro", b -> gerenciar(l, Aba.LIVRO));
            return;
        }
        acaoDaLoja(0, 0, 2, "botao.gerenciar", b -> gerenciar(l, Aba.LOJA));
        acaoDaLoja(1, 0, 1, "aba.vitrines", b -> gerenciar(l, Aba.VITRINES));
        acaoDaLoja(1, 1, 1, "aba.anuncios", b -> gerenciar(l, Aba.ANUNCIOS));
        acaoDaLoja(2, 0, 1, "permissao.estoque", b -> gerenciar(l, Aba.VENDER));
        acaoDaLoja(2, 1, 1, "aba.livro", b -> gerenciar(l, Aba.LIVRO));
        acaoDaLoja(3, 0, 2, "botao.brasao", b -> {
            gerenciar(l, Aba.LOJA);
            pedir(AcaoPayload.Tipo.ABRIR_BRASAO, AcaoPayload.SEM_ALVO, 0, 0, 0, "");
        });
        acaoDaLoja(4, 0, 2, "botao.usar_balcao", b -> pedir(AcaoPayload.Tipo.USAR_BALCAO, l.id(), 0, 0, 0, ""))
                .active = estado.minhas().balcaoLivre();
        if (l.outro().isEmpty()) {
            acaoDaLoja(5, 0, 2, "botao.transferir", b -> ir(Modo.TRANSFERIR)).active = estado.minhas().podeTransferir();
        } else {
            acaoDaLoja(5, 0, 2, "botao.retirar_oferta", b -> pedir(AcaoPayload.Tipo.OFERECER_LOJA, l.id(), 0, 0, 0, ""));
        }
        acaoDaLoja(6, 0, 2, "botao.excluir_loja", b -> ir(Modo.EXCLUIR));
    }

    private Botao acaoDaLoja(int linha, int coluna, int colunas, String chave, Button.OnPress acao) {
        return addRenderableWidget(new Botao(x + w - 150 + coluna * 72, topo + linha * 18, colunas * 72 - 2, 16,
                texto(chave), false, acao));
    }

    /** A aba so muda quando o servidor responder com os dados dessa loja. */
    private void gerenciar(EstadoPayload.LinhaLoja l, Aba destino) {
        pedir(destino, AcaoPayload.Tipo.GERENCIAR, l.id(), 0, 0, 0, "");
    }

    private void montarCriacao() {
        campo(x + 90, topo + 14, w - 100, nomeNovo, 32, "nome_loja", s -> nomeNovo = s);
        addRenderableWidget(new Botao(x + 90, topo + 36, 120, 16, texto("ramo." + nome(ramoNovo)), false, b -> {
            ramoNovo = proximo(ramoNovo, Ramo.values());
            rebuildWidgets();
        }));
        int total = ImagemPronta.values().length;
        addRenderableWidget(new Botao(x + 90, topo + 72, 18, 16, Component.literal("<"), false, b -> {
            brasaoNovo = (brasaoNovo + total - 1) % total;
            rebuildWidgets();
        }));
        addRenderableWidget(new Botao(x + 166, topo + 72, 18, 16, Component.literal(">"), false, b -> {
            brasaoNovo = (brasaoNovo + 1) % total;
            rebuildWidgets();
        }));
        rodapeDeModo(Modo.LISTA, texto("botao.continuar"), b -> {
            if (nomeNovo.trim().length() >= 3) ir(Modo.CONFIRMAR);
        });
    }

    private void desenharAviso(GuiGraphics g, String chave, Object... args) {
        g.drawWordWrap(font, texto(chave, args), x + 10, topo + 16, w - 20, Cores.BRANCO);
    }

    private ItemStack desenharLojas(GuiGraphics g) {
        EstadoPayload.MinhasLojas m = estado.minhas();
        if (m == null) return ItemStack.EMPTY;
        switch (modo) {
            case LISTA -> desenharListaDeLojas(g, m);
            case DETALHE -> desenharDetalhe(g, vista());
            case CRIAR -> {
                g.drawString(font, texto("criar_titulo"), x + 10, topo, Cores.OURO);
                g.drawString(font, texto("nome_loja"), x + 10, topo + 18, Cores.BRANCO);
                g.drawString(font, texto("ramo_titulo"), x + 10, topo + 40, Cores.BRANCO);
                g.drawString(font, texto("brasao_titulo"), x + 10, topo + 76, Cores.BRANCO);
                g.fill(x + 112, topo + 56, x + 162, topo + 106, Cores.LINHA);
                ImagensCliente.desenhar(g, ImagensCliente.de(ImagemPronta.values()[brasaoNovo].id()), x + 113, topo + 57, 48);
                g.drawString(font, m.custo() == 0 ? texto("criar_gratis") : texto("criar_custo", dinheiro(m.custo())),
                        x + 10, topo + 114, m.custo() <= estado.saldo() ? Cores.OURO : Cores.VERMELHO);
            }
            case CONFIRMAR -> {
                g.drawString(font, texto("criar_confirmar"), x + 10, topo, Cores.OURO);
                desenharAviso(g, m.balcaoLivre() ? "criar_aqui" : "criar_sem_balcao", nomeNovo.trim(),
                        texto("ramo." + nome(ramoNovo)), dinheiro(m.custo()));
            }
            case EXCLUIR -> {
                g.drawString(font, cortar(texto("excluir_titulo", vista().nome()), w - 20), x + 10, topo, Cores.VERMELHO);
                desenharAviso(g, "excluir_aviso", m.horas());
            }
            case TRANSFERIR -> {
                g.drawString(font, cortar(texto("transferir_titulo", vista().nome()), w - 20), x + 10, topo, Cores.OURO);
                desenharAviso(g, "transferir_aviso");
            }
        }
        return ItemStack.EMPTY;
    }

    private void desenharListaDeLojas(GuiGraphics g, EstadoPayload.MinhasLojas m) {
        g.drawString(font, texto("minhas_lojas", minhasLojas(), m.maximo()), x + 8, topo, Cores.OURO);
        if (m.balcaoLivre()) {
            Component livre = texto("balcao_livre");
            g.drawString(font, livre, x + w - 8 - font.width(livre), topo, Cores.VERDE);
        }
        if (m.lojas().isEmpty()) vazio(g, "vazio.lojas");
        for (int i = 0; i + rolagem < m.lojas().size() && i < linhasVisiveis(ALTURA_LINHA, 32); i++) {
            EstadoPayload.LinhaLoja l = m.lojas().get(i + rolagem);
            int ly = linhaY(i, 13);
            boolean oferta = l.situacao() == EstadoPayload.Situacao.OFERTA;
            int livre = w - (oferta ? 144 : 86);
            g.fill(x + 6, ly, x + w - 6, ly + 20, Cores.LINHA);
            g.drawString(font, cortar(Component.literal(l.nome()), livre), x + 10, ly + 2, Cores.BRANCO);
            Component resumo = oferta ? texto("oferta_de", l.outro())
                    : texto("resumo_loja", situacao(l), l.anuncios(), l.vitrines());
            g.drawString(font, cortar(resumo, livre), x + 10, ly + 11, Cores.SUAVE);
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
    }

    private Component situacao(EstadoPayload.LinhaLoja l) {
        long minutos = l.falta() / 60_000;
        return texto("situacao." + nome(l.situacao()), minutos / 60, minutos % 60);
    }

    private void desenharDetalhe(GuiGraphics g, EstadoPayload.LinhaLoja l) {
        if (l == null) return;
        int largura = w - 166;
        int ly = topo;
        for (FormattedCharSequence s : font.split(Component.literal(l.nome()), largura)) {
            g.drawString(font, s, x + 8, ly, Cores.OURO);
            ly += 10;
        }
        ly += 4;
        List<Component> linhas = new ArrayList<>(List.of(texto("ramo." + nome(l.ramo())), situacao(l),
                texto("loja_anuncios", l.anuncios()), texto("loja_vitrines", l.vitrines()),
                texto("loja_funcionarios", l.funcionarios())));
        if (l.criadaEm() > 0) {
            linhas.add(texto("loja_criada", DIA.format(Instant.ofEpochMilli(l.criadaEm()).atZone(ZoneId.systemDefault()))));
        }
        if (!l.outro().isEmpty()) linhas.add(texto("oferecida_a", l.outro()));
        for (Component c : linhas) {
            for (FormattedCharSequence s : font.split(c, largura)) {
                g.drawString(font, s, x + 8, ly, Cores.BRANCO);
                ly += 11;
            }
        }
    }

    private EstadoPayload.Funcionario escolhido() {
        return estado.loja().equipe().stream().filter(f -> f.id().equals(funcionario)).findFirst().orElse(null);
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
        reajustando = null;
        modo = Modo.LISTA;
        preco = "";
        rebuildWidgets();
        consultar();
    }

    private void consultar() {
        esperaBusca = -1;
        pedir(AcaoPayload.Tipo.CONSULTAR, comprando == null ? AcaoPayload.SEM_ALVO : comprando.id(), 0, 0, 0, "");
    }

    /** O id so muda quando a resposta chega: apertar o botao varias vezes conta como um pedido. */
    private void pedir(AcaoPayload.Tipo tipo, UUID alvo, int numero, int slot, long valorPedido, String texto) {
        pedir(aba, tipo, alvo, numero, slot, valorPedido, texto);
    }

    private void pedir(Aba resposta, AcaoPayload.Tipo tipo, UUID alvo, int numero, int slot, long valorPedido,
                       String texto) {
        PacketDistributor.sendToServer(new AcaoPayload(requisicao, tipo, alvo, numero, slot, valorPedido, texto, resposta,
                new Filtro(busca, itensComNome(busca), loja, categoria, ordem, pagina, porPagina(), extra)));
    }

    static List<Integer> itensComNome(String busca) {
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
        Component nomeTela = aba == Aba.MERCADO && !loja.isEmpty() ? Component.literal(estado.nomeFiltro())
                : aba != Aba.MERCADO && aba != Aba.CARTEIRA && aba != Aba.LOJAS && estado.loja() != null
                ? Component.literal(estado.loja().nome()) : title;
        g.drawString(font, cortar(nomeTela, w / 2), x + 7, y + 6, Cores.BRANCO);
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
            case LOJA -> desenharLoja(g);
            case LOJAS -> desenharLojas(g);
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
        int limite = comGrafico() ? 154 : w - 62;
        g.fill(x + 8, topo, x + 44, topo + 36, Cores.LINHA);
        g.pose().pushPose();
        g.pose().translate(x + 10, topo + 2, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(l.item(), 0, 0);
        g.pose().popPose();
        g.drawString(font, cortar(l.item().getHoverName(), w - 62), x + 52, topo + 2, Cores.BRANCO);
        g.drawString(font, cortar(texto("estabelecimento", l.loja()), limite), x + 52, topo + 14, Cores.SUAVE);
        g.drawString(font, texto("disponivel", l.quantidade()), x + 52, topo + 26, Cores.SUAVE);
        if (!l.vendedor().isEmpty()) g.drawString(font, cortar(texto("vendedor", l.vendedor()), limite), x + 52, topo + 38, Cores.SUAVE);
        g.drawString(font, texto("preco_unidade", dinheiro(l.preco())), x + 10, topo + 54, Cores.OURO);
        g.drawString(font, texto("campo.quantidade"), x + 10, topo + 76, Cores.BRANCO);
        long total = ler(quantidade) * l.preco();
        g.drawString(font, texto("total", dinheiro(total)), x + 10, topo + 98,
                total <= estado.saldo() ? Cores.VERDE : Cores.VERMELHO);
        if (comGrafico()) {
            Atributos.desenhar(g, font, l, paginaDoGrafico, x + 212, topo + 46, w - 220, base - 24 - topo - 46);
        }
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
        if (reajustando != null) return desenharReajuste(g);
        ItemStack dica = ItemStack.EMPTY;
        if (estado.meus().isEmpty()) vazio(g, "vazio.anuncios");
        for (int i = 0; i + rolagem < estado.meus().size() && i < linhasVisiveis(ALTURA_LINHA, 18); i++) {
            Linha l = estado.meus().get(i + rolagem);
            if (desenharLinha(g, l, linhaY(i, 0), 116, mx, my)) dica = l.item();
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return dica;
    }

    private ItemStack desenharReajuste(GuiGraphics g) {
        Linha l = reajustando;
        g.renderItem(l.item(), x + 10, topo + 4);
        g.drawString(font, cortar(l.item().getHoverName(), w - 44), x + 32, topo + 8, Cores.BRANCO);
        g.drawString(font, texto("preco_unidade", dinheiro(l.preco())), x + 10, topo + 48, Cores.OURO);
        g.drawString(font, texto("preco_novo"), x + 10, topo + 76, Cores.BRANCO);
        return ItemStack.EMPTY;
    }

    private ItemStack desenharLoja(GuiGraphics g) {
        EstadoPayload.DadosLoja l = estado.loja();
        g.drawString(font, cortar(texto("dono_e", l.dono()), w - 126), x + 8, topo + 3, Cores.OURO);
        g.drawString(font, texto("equipe"), x + 8, topo + 46, Cores.BRANCO);
        if (l.equipe().isEmpty()) {
            g.drawWordWrap(font, texto("vazio.equipe"), x + 8, topo + 68, w - 16, Cores.SUAVE);
        } else if (escolhido() == null) {
            g.drawWordWrap(font, texto("escolha_funcionario"), x + 14 + (w - 20) / 3, topo + 66, (w - 20) / 3 * 2 - 4,
                    Cores.SUAVE);
        }
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return ItemStack.EMPTY;
    }

    private ItemStack desenharVitrines(GuiGraphics g, int mx, int my) {
        ItemStack dica = ItemStack.EMPTY;
        g.drawString(font, texto("minhas_vitrines", estado.vitrinesUsadas(), estado.maxVitrines()), x + 8, topo,
                Cores.OURO);
        if (estado.vitrines().isEmpty()) vazio(g, "vazio.vitrines");
        for (int i = 0; i + rolagem < estado.vitrines().size() && i < linhasVisiveis(ALTURA_LINHA, 32); i++) {
            EstadoPayload.LinhaVitrine v = estado.vitrines().get(i + rolagem);
            int ly = linhaY(i, 13);
            g.fill(x + 6, ly, x + w - 6, ly + 20, Cores.LINHA);
            int livre = w - 202;
            g.drawString(font, cortar(Component.literal(v.nome()), livre), x + 10, ly + 2,
                    v.colocada() && v.ativa() ? Cores.VERDE : Cores.BRANCO);
            Component local = v.colocada() ? Component.literal(v.local()) : texto("vitrine_guardada", v.local());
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
        // As ultimas compras e transferencias do proprio jogador.
        desenharRegistros(g, 0, Math.max(0, (base - topo - 126) / 12), topo + 126);
        return ItemStack.EMPTY;
    }

    private ItemStack desenharLivro(GuiGraphics g) {
        g.drawString(font, texto("totais", dinheiro(estado.totais().faturamento()), dinheiro(estado.totais().taxas()),
                estado.totais().vendas()), x + 8, topo - 3, Cores.OURO);
        if (estado.historico().isEmpty()) vazio(g, "vazio.livro");
        desenharRegistros(g, rolagem, linhasVisiveis(12, 26), topo + 10);
        g.drawCenteredString(font, rodape, x + w / 2, base - 12, Cores.BRANCO);
        return ItemStack.EMPTY;
    }

    private void desenharRegistros(GuiGraphics g, int primeiro, int quantos, int cima) {
        List<Registro> linhas = estado.historico();
        for (int i = 0; i + primeiro < linhas.size() && i < quantos; i++) {
            Registro r = linhas.get(i + primeiro);
            int ly = cima + i * 12;
            g.drawString(font, DATA.format(Instant.ofEpochMilli(r.momento()).atZone(ZoneId.systemDefault())), x + 8, ly,
                    Cores.SUAVE);
            String sinal = (r.valor() > 0 ? "+" : "") + dinheiro(r.valor());
            int largura = font.width(sinal);
            g.drawString(font, sinal, x + w - 8 - largura, ly, r.valor() >= 0 ? Cores.VERDE : Cores.VERMELHO);
            Component oque = texto("registro." + nome(r.tipo()), r.outro(), r.quantidade(), nomeItem(r.item()));
            g.drawString(font, cortar(oque, w - 90 - largura), x + 76, ly, Cores.BRANCO);
        }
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
