package br.riyu.pokemarket;

import br.riyu.pokemarket.admin.ComandosAdmin;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.network.Rede;
import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.network.SessoesLeilao;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.BlocoVitrine;
import br.riyu.pokemarket.registry.Funcao;
import br.riyu.pokemarket.registry.Registros;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Lojas;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.shops.PlacaBlockEntity;
import com.mojang.logging.LogUtils;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(PokeMarket.ID)
public class PokeMarket {
    public static final String ID = "pokemarket";
    public static final Logger LOG = LogUtils.getLogger();
    /** O Cobblemon e opcional: sem ele, o mod funciona igual para itens. */
    public static final boolean COBBLEMON = ModList.get().isLoaded("cobblemon");

    public PokeMarket(IEventBus modBus, ModContainer container) {
        Registros.registrar(modBus);
        modBus.addListener(Rede::registrar);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        NeoForge.EVENT_BUS.addListener(ComandosAdmin::registrar);
        NeoForge.EVENT_BUS.addListener(this::aoEntrar);
        NeoForge.EVENT_BUS.addListener(this::aoSair);
        NeoForge.EVENT_BUS.addListener(this::aoQuebrar);
        NeoForge.EVENT_BUS.addListener(this::aoPassarTempo);
    }

    public static ResourceLocation id(String caminho) {
        return ResourceLocation.fromNamespaceAndPath(ID, caminho);
    }

    private void aoEntrar(PlayerEvent.PlayerLoggedInEvent evento) {
        if (!(evento.getEntity() instanceof ServerPlayer jogador)) return;
        MercadoData dados = MercadoData.de(jogador.server);
        dados.conhecer(jogador.getUUID(), jogador.getGameProfile().getName(), Config.regras());
        int esperando = dados.esperando(jogador.getUUID());
        if (esperando > 0) {
            jogador.sendSystemMessage(Component.translatable("pokemarket.msg.entregas_esperando", esperando));
        }
    }

    /** Balcao, vitrine e placa so podem ser quebradas pelo dono ou por um admin no criativo. */
    private void aoQuebrar(BlockEvent.BreakEvent evento) {
        if (!(evento.getPlayer() instanceof ServerPlayer jogador)) return;
        BlockPos pos = evento.getPos();
        if (evento.getState().getBlock() instanceof BlocoVitrine) pos = BlocoVitrine.base(evento.getState(), pos);
        BlockEntity be = evento.getLevel().getBlockEntity(pos);
        UUID dono = be instanceof PlacaBlockEntity placa ? placa.dono()
                : be instanceof MostruarioBlockEntity vitrine && !vitrine.quadro() ? vitrine.dono() : null;
        if (evento.getState().getBlock() instanceof BlocoMercado b && b.funcao == Funcao.BALCAO) {
            MercadoData dados = MercadoData.de(jogador.server);
            Loja loja = dados.lojaEm(Brasoes.dimensao(jogador), pos);
            dono = loja != null ? loja.dono() : dados.donoDoBalcao(Brasoes.dimensao(jogador), pos);
        }
        if (dono != null && !Brasoes.podeEditar(jogador, dono)) {
            evento.setCanceled(true);
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.sem_permissao_loja"), true);
        }
    }

    /** Conclui leiloes e exclusoes de loja cujo prazo acabou, inclusive com o servidor desligado. */
    private void aoPassarTempo(ServerTickEvent.Post evento) {
        MinecraftServer server = evento.getServer();
        if (server.getTickCount() % 20 == 0) SessoesLeilao.passarTempo(server);
        if (server.getTickCount() % 200 != 0) return;
        for (Loja l : Lojas.encerrarVencidas(MercadoData.de(server), ImagensData.de(server), System.currentTimeMillis())) {
            ServerPlayer dono = server.getPlayerList().getPlayer(l.dono());
            if (dono != null) dono.sendSystemMessage(Component.translatable("pokemarket.msg.loja_encerrada", l.nome()));
        }
    }

    private void aoSair(PlayerEvent.PlayerLoggedOutEvent evento) {
        Sessoes.encerrar(evento.getEntity().getUUID());
    }
}
