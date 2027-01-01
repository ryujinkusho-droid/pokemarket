package br.riyu.pokemarket.client;

import br.riyu.pokemarket.network.EstadoPayload.Linha;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Paginas da ficha de um Pokemon: texto ou um grafico de hexagono, com um botao para cada. */
final class Atributos {
    enum Pagina {
        DADOS(0, 0, 0), IVS(0, 31, 0xA855C8), EVS(6, 252, 0xD8BE3C), ATRIBUTOS(12, 0, 0x4FB08A);

        private final int inicio;
        /** Valor que encosta na borda; 0 usa o maior do proprio Pokemon. */
        private final int maximo;
        private final int cor;

        Pagina(int inicio, int maximo, int cor) {
            this.inicio = inicio;
            this.maximo = maximo;
            this.cor = cor;
        }
    }

    /** Os numeros chegam na ordem PV, Atq, Def, AtE, DeE, Vel; no grafico, em sentido horario a partir de cima. */
    private static final int[] PONTAS = {0, 1, 2, 5, 4, 3};
    private static final String[] NOMES = {"pv", "atq", "def", "ate", "dee", "vel"};

    private Atributos() {}

    static boolean tem(Linha l) {
        return l != null && l.numeros().size() == 18;
    }

    static List<Botao> botoes(Font fonte, int x, int y, Pagina atual, boolean comDados, Consumer<Pagina> trocar) {
        List<Botao> botoes = new ArrayList<>();
        int bx = x;
        for (Pagina p : Pagina.values()) {
            if (p == Pagina.DADOS && !comDados) continue;
            Component nome = Produto.texto("pagina." + p.name().toLowerCase(Locale.ROOT));
            int largura = fonte.width(nome) + 8;
            botoes.add(new Botao(bx, y, largura, 13, nome, p == atual, b -> trocar.accept(p)));
            bx += largura + 2;
        }
        return botoes;
    }

    /** Ocupa a area dada: nomes em volta e, embaixo, o total. */
    static void desenhar(GuiGraphics g, Font fonte, Linha l, Pagina p, int x, int y, int largura, int altura) {
        int[] v = new int[6];
        int total = 0;
        int maior = 1;
        for (int i = 0; i < 6; i++) {
            v[i] = l.numeros().get(p.inicio + PONTAS[i]);
            total += v[i];
            maior = Math.max(maior, v[i]);
        }
        boolean curto = largura < 150;
        int maximo = p.maximo > 0 ? p.maximo : maior;
        double[] partes = new double[6];
        for (int i = 0; i < 6; i++) partes[i] = (double) v[i] / maximo;
        int raio = Math.max(12, Math.min((altura - 32) / 2, (int) ((largura / 2 - (curto ? 22 : 44)) / 0.87)));
        int cx = x + largura / 2;
        int cy = y + 11 + raio;
        Hexagono.desenhar(g::fill, cx, cy, raio, partes, p.cor);
        for (int i = 0; i < 6; i++) {
            Component nome = Produto.texto((curto ? "atributo.curto." : "atributo.") + NOMES[PONTAS[i]]);
            String valor = Integer.toString(v[i]);
            if (i == 0 || i == 3) {
                String linha = nome.getString() + " " + valor;
                g.drawString(fonte, linha, cx - fonte.width(linha) / 2, i == 0 ? cy - raio - 10 : cy + raio + 3, Cores.BRANCO);
                continue;
            }
            int meio = fonte.width(nome) / 2;
            int nx = (int) Hexagono.px(cx, raio, i) + (i < 3 ? meio + 3 : -meio - 3);
            int ny = (int) Hexagono.py(cy, raio, i) - 9;
            g.drawString(fonte, nome, nx - meio, ny, Cores.SUAVE);
            g.drawString(fonte, valor, nx - fonte.width(valor) / 2, ny + 10, Cores.BRANCO);
        }
        Component soma = p == Pagina.IVS ? Produto.texto("atributo.total", total, 186)
                : p == Pagina.EVS ? Produto.texto("atributo.total", total, 510) : Produto.texto("atributo.soma", total);
        g.drawString(fonte, soma, cx - fonte.width(soma) / 2, cy + raio + 13, Cores.OURO);
    }
}
