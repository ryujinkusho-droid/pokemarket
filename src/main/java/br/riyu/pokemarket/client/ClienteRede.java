package br.riyu.pokemarket.client;

import br.riyu.pokemarket.network.EstadoPayload;
import net.minecraft.client.Minecraft;

public final class ClienteRede {
    private ClienteRede() {}

    public static void receber(EstadoPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TelaMercado tela) tela.atualizar(p);
        else if (p.abrir()) mc.setScreen(new TelaMercado(p));
    }
}
