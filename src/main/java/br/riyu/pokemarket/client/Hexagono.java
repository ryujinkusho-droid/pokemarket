package br.riyu.pokemarket.client;

import java.util.Arrays;

/** Contas e pintura do grafico de atributos. Nao conhece o Minecraft: so pinta retangulos pelo Pincel. */
final class Hexagono {
    interface Pincel {
        void pintar(int x0, int y0, int x1, int y1, int cor);
    }

    private static final int FUNDO = 0xFF3A2A1C;
    private static final int ANEL = 0xFF7A5C3A;
    /** Mesmo com tudo zero sobra um pontinho no meio, para o grafico nao parecer quebrado. */
    private static final double MENOR = 0.08;

    private Hexagono() {}

    /** Ponta i em sentido horario, comecando por cima. */
    static double px(double cx, double raio, int i) {
        return cx + raio * Math.sin(Math.PI / 3 * i);
    }

    static double py(double cy, double raio, int i) {
        return cy - raio * Math.cos(Math.PI / 3 * i);
    }

    /** "partes" vai de 0 a 1 em cada ponta. */
    static void desenhar(Pincel p, int cx, int cy, int raio, double[] partes, int cor) {
        double[] cheio = {1, 1, 1, 1, 1, 1};
        preencher(p, cx, cy, raio, cheio, FUNDO);
        for (int i = 1; i <= 4; i++) contorno(p, cx, cy, raio * i / 4.0, cheio, ANEL);
        double[] valores = new double[6];
        for (int i = 0; i < 6; i++) valores[i] = Math.max(MENOR, Math.min(1, partes[i]));
        preencher(p, cx, cy, raio, valores, cor & 0xFFFFFF | 0xB0000000);
        contorno(p, cx, cy, raio, valores, cor | 0xFF000000);
    }

    private static void preencher(Pincel p, int cx, int cy, double raio, double[] partes, int cor) {
        for (int y = (int) (cy - raio); y <= cy + raio; y++) {
            double meio = y + 0.5;
            double[] cortes = new double[6];
            int n = 0;
            for (int i = 0; i < 6; i++) {
                int j = (i + 1) % 6;
                double y0 = py(cy, raio * partes[i], i);
                double y1 = py(cy, raio * partes[j], j);
                if (y0 <= meio == y1 <= meio) continue;
                double x0 = px(cx, raio * partes[i], i);
                cortes[n++] = x0 + (px(cx, raio * partes[j], j) - x0) * (meio - y0) / (y1 - y0);
            }
            Arrays.sort(cortes, 0, n);
            for (int i = 0; i + 1 < n; i += 2) {
                int a = (int) Math.round(cortes[i]);
                int b = (int) Math.round(cortes[i + 1]);
                if (b > a) p.pintar(a, y, b, y + 1, cor);
            }
        }
    }

    private static void contorno(Pincel p, int cx, int cy, double raio, double[] partes, int cor) {
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            double x0 = px(cx, raio * partes[i], i);
            double y0 = py(cy, raio * partes[i], i);
            double dx = px(cx, raio * partes[j], j) - x0;
            double dy = py(cy, raio * partes[j], j) - y0;
            int passos = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy))));
            for (int k = 0; k < passos; k++) {
                int x = (int) Math.floor(x0 + dx * k / passos + 1e-6);
                int y = (int) Math.floor(y0 + dy * k / passos + 1e-6);
                p.pintar(x, y, x + 1, y + 1, cor);
            }
        }
    }
}
