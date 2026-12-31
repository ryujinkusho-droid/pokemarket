package br.riyu.pokemarket.client;

import java.nio.ByteBuffer;

/** Encaixa uma imagem em um quadrado, centralizada e na mesma proporcao. As cores sao inteiros de 4 canais de 8 bits. */
final class Encaixe {
    private Encaixe() {}

    static byte[] encaixar(int[] cores, int largura, int altura, boolean pixelado, int lado) {
        int maior = Math.max(largura, altura);
        int w;
        int h;
        if (maior <= lado) {
            // Pixel art pequena cresce em multiplos inteiros, para todos os pixels ficarem do mesmo tamanho.
            int vezes = lado / maior;
            w = largura * vezes;
            h = altura * vezes;
        } else {
            w = Math.max(1, Math.round((float) largura * lado / maior));
            h = Math.max(1, Math.round((float) altura * lado / maior));
        }
        int x0 = (lado - w) / 2;
        int y0 = (lado - h) / 2;
        ByteBuffer saida = ByteBuffer.allocate(lado * lado * 4);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int cor = maior <= lado || pixelado
                        ? cores[(int) ((y + 0.5) * altura / h) * largura + (int) ((x + 0.5) * largura / w)]
                        : media(cores, largura, x * largura / w, y * altura / h,
                                Math.max(x * largura / w + 1, (x + 1) * largura / w),
                                Math.max(y * altura / h + 1, (y + 1) * altura / h));
                saida.putInt(((y0 + y) * lado + x0 + x) * 4, cor);
            }
        }
        return saida.array();
    }

    /** Media que pesa pela opacidade, para a borda transparente nao escurecer o desenho. */
    private static int media(int[] cores, int largura, int xa, int ya, int xb, int yb) {
        long a = 0;
        long c1 = 0;
        long c2 = 0;
        long c3 = 0;
        for (int y = ya; y < yb; y++) {
            for (int x = xa; x < xb; x++) {
                int c = cores[y * largura + x];
                int alfa = c >>> 24;
                a += alfa;
                c1 += (long) alfa * (c >> 16 & 255);
                c2 += (long) alfa * (c >> 8 & 255);
                c3 += (long) alfa * (c & 255);
            }
        }
        if (a == 0) return 0;
        int n = (xb - xa) * (yb - ya);
        return (int) (a / n) << 24 | (int) (c1 / a) << 16 | (int) (c2 / a) << 8 | (int) (c3 / a);
    }
}
