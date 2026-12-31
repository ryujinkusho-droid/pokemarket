package br.riyu.pokemarket;

import br.riyu.pokemarket.admin.ComandosAdmin;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.network.Rede;
import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.registry.Registros;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

@Mod(PokeMarket.ID)
public class PokeMarket {
    public static final String ID = "pokemarket";
    public static final Logger LOG = LogUtils.getLogger();

    public PokeMarket(IEventBus modBus, ModContainer container) {
        Registros.registrar(modBus);
        modBus.addListener(Rede::registrar);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        NeoForge.EVENT_BUS.addListener(ComandosAdmin::registrar);
        NeoForge.EVENT_BUS.addListener(this::aoEntrar);
        NeoForge.EVENT_BUS.addListener(this::aoSair);
    }

    public static ResourceLocation id(String caminho) {
        return ResourceLocation.fromNamespaceAndPath(ID, caminho);
    }

    private void aoEntrar(PlayerEvent.PlayerLoggedInEvent evento) {
        if (!(evento.getEntity() instanceof ServerPlayer jogador)) return;
        MercadoData dados = MercadoData.de(jogador.server);
        dados.conhecer(jogador.getUUID(), jogador.getGameProfile().getName(), Config.regras());
        int esperando = dados.entregas(jogador.getUUID()).size();
        if (esperando > 0) {
            jogador.sendSystemMessage(Component.translatable("pokemarket.msg.entregas_esperando", esperando));
        }
    }

    private void aoSair(PlayerEvent.PlayerLoggedOutEvent evento) {
        Sessoes.encerrar(evento.getEntity().getUUID());
    }
}
