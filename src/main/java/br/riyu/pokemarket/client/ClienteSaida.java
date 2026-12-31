package br.riyu.pokemarket.client;

import br.riyu.pokemarket.PokeMarket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Ao sair do servidor, solta as imagens que vieram dele. */
@EventBusSubscriber(modid = PokeMarket.ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ClienteSaida {
    private ClienteSaida() {}

    @SubscribeEvent
    public static void aoSair(ClientPlayerNetworkEvent.LoggingOut evento) {
        ImagensCliente.esquecerTudo();
    }
}
