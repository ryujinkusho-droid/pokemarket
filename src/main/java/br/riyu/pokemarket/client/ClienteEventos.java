package br.riyu.pokemarket.client;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.registry.Registros;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = PokeMarket.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClienteEventos {
    private ClienteEventos() {}

    @SubscribeEvent
    public static void desenhistas(EntityRenderersEvent.RegisterRenderers evento) {
        evento.registerEntityRenderer(Registros.COMERCIANTE.get(), ComercianteRenderer::new);
        evento.registerBlockEntityRenderer(Registros.MOSTRUARIO.get(), MostruarioRenderer::new);
        evento.registerBlockEntityRenderer(Registros.PLACA_BE.get(), PlacaRenderer::new);
    }
}
