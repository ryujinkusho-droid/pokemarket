package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.Registros;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Coloca o comerciante atras do balcao. Cada balcao tem no maximo um. */
public final class Contratacao {
    private Contratacao() {}

    public static void usarContrato(ServerPlayer jogador, BlockPos balcao, BlockState estado, ItemStack contrato) {
        Loja loja = MercadoData.de(jogador.server).lojaEm(Brasoes.dimensao(jogador), balcao);
        String erro = loja == null ? "balcao_sem_loja" : !Brasoes.podeEditar(jogador, loja.dono()) ? "sem_permissao_loja" : contratar(jogador.serverLevel(), balcao, estado, jogador.getUUID());
        if (erro == null) contrato.consume(1, jogador);
        jogador.displayClientMessage(Component.translatable(
                "pokemarket.msg." + (erro == null ? "contratado" : erro)), true);
    }

    /** Devolve null se deu certo, ou o motivo. */
    public static String contratar(ServerLevel mundo, BlockPos balcao, BlockState estado, UUID dono) {
        if (atendente(mundo, balcao) != null) return "ja_tem_comerciante";
        Direction frente = estado.getValue(BlocoMercado.FACING);
        BlockPos posto = balcao.relative(frente.getOpposite());
        if (!livre(mundo, posto) || !livre(mundo, posto.above())) return "sem_lugar";
        Comerciante c = Registros.COMERCIANTE.get().create(mundo);
        if (c == null) return "sem_lugar";
        c.assumirPosto(balcao, posto, frente, dono);
        return mundo.addFreshEntity(c) ? null : "sem_lugar";
    }

    public static Comerciante atendente(ServerLevel mundo, BlockPos balcao) {
        List<Comerciante> achados = mundo.getEntitiesOfClass(Comerciante.class, new AABB(balcao).inflate(2),
                c -> balcao.equals(c.balcao()));
        return achados.isEmpty() ? null : achados.get(0);
    }

    private static boolean livre(ServerLevel mundo, BlockPos pos) {
        return mundo.getBlockState(pos).getCollisionShape(mundo, pos).isEmpty();
    }
}
