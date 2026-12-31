package br.riyu.pokemarket.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Botao de madeira com borda de bronze; o selecionado fica no roxo da guilda. */
class Botao extends Button {
    private final boolean selecionado;

    Botao(int x, int y, int w, int h, Component texto, boolean selecionado, OnPress acao) {
        super(x, y, w, h, texto, acao, DEFAULT_NARRATION);
        this.selecionado = selecionado;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float parcial) {
        int fundo = !active ? 0xFF3A3029 : selecionado ? Cores.SELECIONADO
                : isHoveredOrFocused() ? Cores.LINHA_FOCO : Cores.BOTAO;
        g.fill(getX(), getY(), getX() + width, getY() + height, Cores.BORDA);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fundo);
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2,
                getY() + (height - 8) / 2, active ? Cores.BRANCO : 0xFF8C7B66);
    }
}
