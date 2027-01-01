package br.riyu.pokemarket.network;

import br.riyu.pokemarket.client.ClienteRede;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.Vitrines;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Rede {
    private Rede() {}

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        PayloadRegistrar r = evento.registrar("6");
        r.playToServer(AcaoPayload.TYPE, AcaoPayload.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer jogador) Sessoes.tratar(jogador, p);
        });
        // ClienteRede so e carregada quando o pacote chega, o que nunca acontece no servidor dedicado.
        r.playToClient(EstadoPayload.TYPE, EstadoPayload.CODEC, (p, ctx) -> ClienteRede.receber(p));

        r.playToServer(LeilaoPayloads.Pedido.TYPE, LeilaoPayloads.Pedido.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer jogador) SessoesLeilao.tratar(jogador, p);
        });
        r.playToClient(LeilaoPayloads.Estado.TYPE, LeilaoPayloads.Estado.CODEC, (p, ctx) -> ClienteRede.leiloes(p));
        r.playToClient(VitrinePayloads.Configurar.TYPE, VitrinePayloads.Configurar.CODEC,
                (p, ctx) -> ClienteRede.configurarVitrine(p));
        r.playToClient(VitrinePayloads.Ver.TYPE, VitrinePayloads.Ver.CODEC, (p, ctx) -> ClienteRede.verVitrine(p));
        r.playToServer(VitrinePayloads.Salvar.TYPE, VitrinePayloads.Salvar.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer jogador) Vitrines.salvar(jogador, p);
        });
        r.playToServer(BrasaoPayloads.Definir.TYPE, BrasaoPayloads.Definir.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer jogador) Brasoes.receber(jogador, p);
        });
        r.playToServer(BrasaoPayloads.Pedir.TYPE, BrasaoPayloads.Pedir.CODEC, (p, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer jogador)) return;
            byte[] pontos = ImagensData.de(jogador.server).ler(p.brasao());
            if (pontos != null) PacketDistributor.sendToPlayer(jogador, new BrasaoPayloads.Imagem(p.brasao(), pontos));
        });
        r.playToClient(BrasaoPayloads.Abrir.TYPE, BrasaoPayloads.Abrir.CODEC, (p, ctx) -> ClienteRede.abrirBrasao(p));
        r.playToClient(BrasaoPayloads.Imagem.TYPE, BrasaoPayloads.Imagem.CODEC,
                (p, ctx) -> ClienteRede.receberImagem(p));
    }
}
