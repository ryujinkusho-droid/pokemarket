package br.riyu.pokemarket.admin;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.transactions.Registro;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /pokemarket saldo|adicionar|remover|removerbrasao. Exige permissao de operador (nivel 2). */
public final class ComandosAdmin {
    private ComandosAdmin() {}

    public static void registrar(RegisterCommandsEvent evento) {
        evento.getDispatcher().register(Commands.literal("pokemarket").requires(s -> s.hasPermission(2))
                .then(Commands.literal("removerbrasao")
                        .then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                                .executes(ComandosAdmin::removerBrasao)))
                .then(Commands.literal("saldo").then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                        .executes(ctx -> executar(ctx, 0))))
                .then(Commands.literal("adicionar").then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                        .then(Commands.argument("valor", LongArgumentType.longArg(1, 1_000_000_000_000L))
                                .executes(ctx -> executar(ctx, 1)))))
                .then(Commands.literal("remover").then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                        .then(Commands.argument("valor", LongArgumentType.longArg(1, 1_000_000_000_000L))
                                .executes(ctx -> executar(ctx, -1))))));
    }

    /** Tira a imagem de todas as lojas do jogador, para quando alguem usa algo improprio. */
    private static int removerBrasao(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        MercadoData dados = MercadoData.de(ctx.getSource().getServer());
        ImagensData imagens = ImagensData.de(ctx.getSource().getServer());
        int n = 0;
        for (GameProfile perfil : GameProfileArgument.getGameProfiles(ctx, "jogador")) {
            for (Loja l : List.copyOf(dados.lojas())) {
                if (!l.dono().equals(perfil.getId())) continue;
                Brasoes.definir(dados, imagens, l, "", new byte[0], true);
                n++;
            }
        }
        int total = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("pokemarket.cmd.brasao", total), true);
        return n;
    }

    private static int executar(CommandContext<CommandSourceStack> ctx, int sinal) throws CommandSyntaxException {
        CommandSourceStack fonte = ctx.getSource();
        MercadoData dados = MercadoData.de(fonte.getServer());
        Regras regras = Config.regras();
        int certos = 0;
        for (GameProfile perfil : GameProfileArgument.getGameProfiles(ctx, "jogador")) {
            UUID id = perfil.getId();
            dados.conhecer(id, perfil.getName(), regras);
            if (sinal != 0) {
                long valor = LongArgumentType.getLong(ctx, "valor");
                boolean ok = sinal > 0 ? dados.carteiras().creditar(id, valor) : dados.carteiras().debitar(id, valor);
                if (!ok) {
                    fonte.sendFailure(Component.translatable("pokemarket.cmd.falhou", perfil.getName(),
                            dados.carteiras().saldo(id)));
                    continue;
                }
                dados.registrar(id, Registro.novo(UUID.randomUUID(), Registro.Tipo.ADMIN, fonte.getTextName(), "", 0,
                        sinal * valor, 0), regras);
                PokeMarket.LOG.info("[pokemarket] admin {} alterou {} em {} PC", fonte.getTextName(),
                        perfil.getName(), sinal * valor);
            }
            long saldo = dados.carteiras().saldo(id);
            fonte.sendSuccess(() -> Component.translatable("pokemarket.cmd.saldo", perfil.getName(), saldo),
                    sinal != 0);
            certos++;
        }
        return certos;
    }
}
