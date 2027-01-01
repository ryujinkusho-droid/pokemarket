package br.riyu.pokemarket.client;

import br.riyu.pokemarket.network.BrasaoPayloads;
import br.riyu.pokemarket.network.EstadoPayload;
import br.riyu.pokemarket.network.LeilaoPayloads;
import br.riyu.pokemarket.network.VitrinePayloads;
import net.minecraft.client.Minecraft;

public final class ClienteRede {
    private ClienteRede() {}

    public static void receber(EstadoPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TelaMercado tela) tela.atualizar(p);
        else if (p.abrir()) mc.setScreen(new TelaMercado(p));
    }

    public static void leiloes(LeilaoPayloads.Estado p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TelaLeiloes tela) tela.atualizar(p);
        else if (p.abrir()) mc.setScreen(new TelaLeiloes(p));
    }

    public static void configurarVitrine(VitrinePayloads.Configurar p) {
        Minecraft.getInstance().setScreen(new TelaVitrine(p));
    }

    public static void verVitrine(VitrinePayloads.Ver p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TelaConsulta tela) tela.atualizar(p);
        else if (p.abrir()) mc.setScreen(new TelaConsulta(p));
    }

    public static void abrirBrasao(BrasaoPayloads.Abrir p) {
        Minecraft.getInstance().setScreen(new TelaBrasao(p));
    }

    public static void receberImagem(BrasaoPayloads.Imagem p) {
        ImagensCliente.receber(p);
    }
}
