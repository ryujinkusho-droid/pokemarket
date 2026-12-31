package br.riyu.pokemarket.client;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.network.BrasaoPayloads;
import br.riyu.pokemarket.shops.ImagemPronta;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/** Texturas dos brasoes. As enviadas por jogadores sao pedidas ao servidor uma vez e ficam na memoria ate sair. */
final class ImagensCliente {
    /** Um quadrado dentro de uma textura, em pontos. */
    record Recorte(ResourceLocation textura, int u, int v, int lado, int larguraTotal, int alturaTotal) {}

    private static final ResourceLocation BIBLIOTECA = PokeMarket.id("textures/brasao/biblioteca.png");
    private static final long ESPERA_MS = 5000;
    private static final Map<String, Recorte> RECEBIDAS = new HashMap<>();
    private static final Map<String, Long> PEDIDAS = new HashMap<>();

    private ImagensCliente() {}

    /** Null se nao ha brasao ou se a imagem ainda esta vindo do servidor. */
    static Recorte de(String brasao) {
        ImagemPronta pronta = ImagemPronta.porId(brasao);
        if (pronta != null) {
            int i = pronta.ordinal();
            return new Recorte(BIBLIOTECA, i % ImagemPronta.COLUNAS * 16, i / ImagemPronta.COLUNAS * 16, 16,
                    ImagemPronta.COLUNAS * 16, ImagemPronta.LINHAS * 16);
        }
        if (!brasao.startsWith(ImagensData.PREFIXO)) return null;
        Recorte r = RECEBIDAS.get(brasao);
        if (r != null) return r;
        long agora = System.currentTimeMillis();
        if (agora - PEDIDAS.getOrDefault(brasao, 0L) > ESPERA_MS) {
            PEDIDAS.put(brasao, agora);
            PacketDistributor.sendToServer(new BrasaoPayloads.Pedir(brasao));
        }
        return null;
    }

    static void receber(BrasaoPayloads.Imagem p) {
        if (RECEBIDAS.containsKey(p.brasao()) || p.pontos().length != ImagensData.BYTES
                || !p.brasao().matches("png:[0-9a-f]{40}")) return;
        RECEBIDAS.put(p.brasao(), registrar("imagem/" + p.brasao().substring(ImagensData.PREFIXO.length()), p.pontos()));
    }

    /** Cria (ou troca) uma textura com esse nome a partir das cores. */
    static Recorte registrar(String nome, byte[] pontos) {
        NativeImage imagem = new NativeImage(ImagensData.LADO, ImagensData.LADO, false);
        ByteBuffer b = ByteBuffer.wrap(pontos);
        for (int y = 0; y < ImagensData.LADO; y++) {
            for (int x = 0; x < ImagensData.LADO; x++) imagem.setPixelRGBA(x, y, b.getInt());
        }
        ResourceLocation local = PokeMarket.id(nome);
        Minecraft.getInstance().getTextureManager().register(local, new DynamicTexture(imagem));
        return new Recorte(local, 0, 0, ImagensData.LADO, ImagensData.LADO, ImagensData.LADO);
    }

    static void esquecerTudo() {
        for (Recorte r : RECEBIDAS.values()) Minecraft.getInstance().getTextureManager().release(r.textura());
        RECEBIDAS.clear();
        PEDIDAS.clear();
    }

    static void desenhar(GuiGraphics g, Recorte r, int x, int y, int tamanho) {
        RenderSystem.enableBlend();
        g.blit(r.textura(), x, y, tamanho, tamanho, r.u(), r.v(), r.lado(), r.lado(), r.larguraTotal(),
                r.alturaTotal());
        RenderSystem.disableBlend();
    }
}
