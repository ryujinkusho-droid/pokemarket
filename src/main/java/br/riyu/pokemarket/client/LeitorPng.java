package br.riyu.pokemarket.client;

import br.riyu.pokemarket.data.ImagensData;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Transforma um PNG do computador do jogador em 64x64 cores, sem distorcer e mantendo a transparencia. */
final class LeitorPng {
    static final int MAX_BYTES = 4 * 1024 * 1024;
    static final int MAX_LADO = 2048;
    private static final long ASSINATURA = 0x89504E470D0A1A0AL;

    /** A mensagem e a chave do texto de erro. */
    static final class Recusado extends Exception {
        Recusado(String chave) {
            super(chave);
        }
    }

    private LeitorPng() {}

    static byte[] ler(Path arquivo, boolean pixelado) throws Recusado {
        try {
            if (!Files.isRegularFile(arquivo)) throw new Recusado("png_ilegivel");
            if (Files.size(arquivo) > MAX_BYTES) throw new Recusado("png_grande");
            byte[] dados = Files.readAllBytes(arquivo);
            // Confere tipo e medidas no cabecalho, antes de descompactar qualquer coisa.
            if (dados.length < 33 || ByteBuffer.wrap(dados).getLong() != ASSINATURA) throw new Recusado("nao_e_png");
            int largura = ByteBuffer.wrap(dados).getInt(16);
            int altura = ByteBuffer.wrap(dados).getInt(20);
            if (largura < 1 || altura < 1) throw new Recusado("png_ilegivel");
            if (largura > MAX_LADO || altura > MAX_LADO) throw new Recusado("png_dimensoes");
            try (NativeImage imagem = NativeImage.read(new ByteArrayInputStream(dados))) {
                int[] cores = new int[imagem.getWidth() * imagem.getHeight()];
                for (int y = 0; y < imagem.getHeight(); y++) {
                    for (int x = 0; x < imagem.getWidth(); x++) {
                        cores[y * imagem.getWidth() + x] = imagem.getPixelRGBA(x, y);
                    }
                }
                return Encaixe.encaixar(cores, imagem.getWidth(), imagem.getHeight(), pixelado, ImagensData.LADO);
            }
        } catch (IOException | RuntimeException e) {
            throw new Recusado("png_ilegivel");
        }
    }
}
