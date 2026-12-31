package br.riyu.pokemarket.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Botao roxo; fica azul quando selecionado ou com o mouse em cima. */
class Botao extends Button {
    private final boolean selecionado;

    Botao(int x, int y, int w, int h, Component texto, boolean selecionado, OnPress acao) {
        super(x, y, w, h, texto, acao, DEFAULT_NARRATION);
        this.selecionado = selecionado;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float parcial) {
        int fundo = !active ? 0xFF4A4560 : selecionado || isHoveredOrFocused() ? Cores.AZUL : Cores.ROXO;
        g.fill(getX(), getY(), getX() + width, getY() + height, Cores.BORDA);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fundo);
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2,
                getY() + (height - 8) / 2, active ? Cores.BRANCO : 0xFF9A95AE);
    }
}
