package br.riyu.pokemarket.admin;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.auction.Leiloes;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Lojas;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.transactions.Resultado;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /pokemarket saldo|adicionar|remover|removerbrasao|loja|leilao. Exige permissao de operador (nivel 2). */
public final class ComandosAdmin {
    private ComandosAdmin() {}

    public static void registrar(RegisterCommandsEvent evento) {
        evento.getDispatcher().register(Commands.literal("pokemarket").requires(s -> s.hasPermission(2))
                .then(Commands.literal("removerbrasao")
                        .then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                                .executes(ComandosAdmin::removerBrasao)))
                .then(Commands.literal("leilao")
                        .then(Commands.literal("listar").executes(ComandosAdmin::listarLeiloes))
                        .then(Commands.literal("cancelar")
                                .then(Commands.argument("codigo", StringArgumentType.word())
                                        .executes(ComandosAdmin::cancelarLeilao))))
                .then(Commands.literal("loja")
                        .then(Commands.literal("listar")
                                .then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                                        .executes(ComandosAdmin::listarLojas)))
                        .then(comNome("excluir")).then(comNome("cancelarexclusao")).then(comNome("encerrar")))
                .then(Commands.literal("saldo").then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                        .executes(ctx -> executar(ctx, 0))))
                .then(Commands.literal("adicionar").then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                        .then(Commands.argument("valor", LongArgumentType.longArg(1, 1_000_000_000_000L))
                                .executes(ctx -> executar(ctx, 1)))))
                .then(Commands.literal("remover").then(Commands.argument("jogador", GameProfileArgument.gameProfile())
                        .then(Commands.argument("valor", LongArgumentType.longArg(1, 1_000_000_000_000L))
                                .executes(ctx -> executar(ctx, -1))))));
    }

    private static int listarLeiloes(CommandContext<CommandSourceStack> ctx) {
        MercadoData dados = MercadoData.de(ctx.getSource().getServer());
        for (Leilao l : dados.leiloes()) {
            long minutos = Math.max(0, l.fim() - System.currentTimeMillis()) / 60_000;
            ctx.getSource().sendSuccess(() -> Component.translatable("pokemarket.cmd.leilao",
                    l.id().toString().substring(0, 8), Leiloes.nome(l.produto()), dados.nome(l.vendedor()), l.preco(),
                    l.lances(), minutos), false);
        }
        if (dados.leiloes().isEmpty()) ctx.getSource().sendFailure(Component.translatable("pokemarket.cmd.sem_leiloes"));
        return dados.leiloes().size();
    }

    /** Cancela mesmo com lances. O codigo sao as primeiras letras do id, como aparece em "listar". */
    private static int cancelarLeilao(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack fonte = ctx.getSource();
        MercadoData dados = MercadoData.de(fonte.getServer());
        String codigo = StringArgumentType.getString(ctx, "codigo");
        List<Leilao> achados = codigo.length() < 8 ? List.of()
                : dados.leiloes().stream().filter(l -> l.id().toString().startsWith(codigo)).toList();
        if (achados.size() != 1) {
            fonte.sendFailure(Component.translatable("pokemarket.cmd.sem_leiloes"));
            return 0;
        }
        Leiloes.cancelar(dados, Config.regrasLeilao(), Config.regras(), null, achados.get(0).id(), true,
                System.currentTimeMillis());
        PokeMarket.LOG.info("[pokemarket] admin {} cancelou o leilao {}", fonte.getTextName(), achados.get(0).id());
        fonte.sendSuccess(() -> Component.translatable("pokemarket.msg.leilao_cancelado"), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> comNome(String acao) {
        return Commands.literal(acao).then(Commands.argument("nome", StringArgumentType.greedyString())
                .executes(ctx -> mudarLoja(ctx, acao)));
    }

    /** "excluir" respeita o prazo de seguranca; "encerrar" conclui na hora. Os dois devolvem tudo ao dono. */
    private static int mudarLoja(CommandContext<CommandSourceStack> ctx, String acao) {
        CommandSourceStack fonte = ctx.getSource();
        MercadoData dados = MercadoData.de(fonte.getServer());
        Loja l = dados.lojaChamada(StringArgumentType.getString(ctx, "nome").strip());
        if (l == null) {
            fonte.sendFailure(Component.translatable("pokemarket.msg.loja_sumiu"));
            return 0;
        }
        Resultado r = switch (acao) {
            case "excluir" -> Lojas.pedirExclusao(dados, l, l.nome(),
                    System.currentTimeMillis() + Config.limites().horas() * 3_600_000L);
            case "cancelarexclusao" -> Lojas.cancelarExclusao(dados, l);
            default -> {
                Lojas.encerrar(dados, ImagensData.de(fonte.getServer()), l);
                yield Resultado.sucesso("loja_foi_encerrada");
            }
        };
        PokeMarket.LOG.info("[pokemarket] admin {} usou '{}' na loja '{}' ({}): {}", fonte.getTextName(), acao, l.nome(),
                l.id(), r.chave());
        Component texto = Component.translatable("pokemarket.msg." + r.chave());
        if (r.ok()) fonte.sendSuccess(() -> texto, true);
        else fonte.sendFailure(texto);
        return r.ok() ? 1 : 0;
    }

    private static int listarLojas(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        MercadoData dados = MercadoData.de(ctx.getSource().getServer());
        int n = 0;
        for (GameProfile perfil : GameProfileArgument.getGameProfiles(ctx, "jogador")) {
            for (Loja l : dados.lojasDe(perfil.getId())) {
                String onde = l.pos() == null ? "-" : l.pos().toShortString();
                ctx.getSource().sendSuccess(() -> Component.translatable("pokemarket.cmd.loja", l.nome(), onde,
                        dados.anunciosDa(l.id()).size(), dados.totais(l.id()).vendas()), false);
                n++;
            }
            for (Loja l : dados.encerradas()) {
                if (!l.dono().equals(perfil.getId())) continue;
                ctx.getSource().sendSuccess(() -> Component.translatable("pokemarket.cmd.loja_encerrada", l.nome(),
                        dados.totais(l.id()).vendas(), dados.totais(l.id()).faturamento()), false);
                n++;
            }
        }
        if (n == 0) ctx.getSource().sendFailure(Component.translatable("pokemarket.cmd.sem_lojas"));
        return n;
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
