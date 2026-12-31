package br.riyu.pokemarket.network;

import br.riyu.pokemarket.client.ClienteRede;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Rede {
    private Rede() {}

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        PayloadRegistrar r = evento.registrar("1");
        r.playToServer(AcaoPayload.TYPE, AcaoPayload.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer jogador) Sessoes.tratar(jogador, p);
        });
        // ClienteRede so e carregada quando o pacote chega, o que nunca acontece no servidor dedicado.
        r.playToClient(EstadoPayload.TYPE, EstadoPayload.CODEC, (p, ctx) -> ClienteRede.receber(p));
    }
}
