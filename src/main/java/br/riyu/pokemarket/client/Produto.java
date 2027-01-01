package br.riyu.pokemarket.client;

import br.riyu.pokemarket.itemmarket.Categoria;
import br.riyu.pokemarket.network.EstadoPayload.Linha;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;

/** Ficha de um produto, usada na consulta da vitrine. */
final class Produto {
    private Produto() {}

    static Component texto(String chave, Object... args) {
        return Component.translatable("pokemarket." + chave, args);
    }

    static String dinheiro(long v) {
        return String.format(Locale.GERMANY, "%,d", v);
    }

    static Component categoria(Linha l) {
        Categoria c = l.pokemon() ? Categoria.POKEMON : Categoria.de(l.item());
        return texto("categoria." + c.name().toLowerCase(Locale.ROOT));
    }

    /** Onde ficam os botoes de pagina, abaixo da imagem. */
    static final int ABAS = 39;

    /** Dados comerciais e a descricao que o proprio jogo daria ao passar o mouse, ou um grafico do Pokemon. */
    static void desenharFicha(GuiGraphics g, Font fonte, Linha l, Atributos.Pagina pagina, int x, int y, int largura,
                              int fundo) {
        g.fill(x, y, x + 36, y + 36, Cores.LINHA);
        g.pose().pushPose();
        g.pose().translate(x + 2, y + 2, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(l.item(), 0, 0);
        g.pose().popPose();
        int ly = y;
        for (FormattedCharSequence s : fonte.split(l.item().getHoverName(), largura - 42)) {
            if (ly > y + 10) break;
            g.drawString(fonte, s, x + 42, ly, Cores.BRANCO);
            ly += 10;
        }
        g.drawString(fonte, texto("preco_curto", dinheiro(l.preco())), x + 42, y + 26, Cores.OURO);
        boolean grafico = Atributos.tem(l);
        if (grafico && pagina != Atributos.Pagina.DADOS) {
            Atributos.desenhar(g, fonte, l, pagina, x, y + ABAS + 15, largura, fundo - y - ABAS - 15);
            return;
        }
        List<Component> linhas = new ArrayList<>();
        linhas.add(texto("disponivel", l.quantidade()));
        linhas.add(texto("estabelecimento", l.loja()));
        if (!l.vendedor().isEmpty()) linhas.add(texto("vendedor", l.vendedor()));
        linhas.add(texto("categoria_e", categoria(l)));
        if (!l.pokemon()) {
            linhas.add(texto("raridade_e", texto("raridade." + l.item().getRarity().name().toLowerCase(Locale.ROOT))));
        }
        ly = y + (grafico ? ABAS + 17 : 41);
        for (Component c : linhas) ly = quebrar(g, fonte, c, x, ly, largura, fundo, Cores.SUAVE);
        ly += 3;
        List<Component> descricao = Screen.getTooltipFromItem(Minecraft.getInstance(), l.item());
        for (int i = 1; i < descricao.size(); i++) {
            // IVs e EVs ja tem pagina propria.
            if (grafico && descricao.get(i).getContents() instanceof TranslatableContents t
                    && (t.getKey().equals("pokemarket.pokemon.ivs") || t.getKey().equals("pokemarket.pokemon.evs"))) continue;
            ly = quebrar(g, fonte, descricao.get(i), x, ly, largura, fundo, Cores.BRANCO);
        }
    }

    private static int quebrar(GuiGraphics g, Font fonte, Component c, int x, int y, int largura, int fundo, int cor) {
        for (FormattedCharSequence s : fonte.split(c, largura)) {
            if (y + 9 > fundo) return y;
            g.drawString(fonte, s, x, y, cor);
            y += 10;
        }
        return y;
    }
}
