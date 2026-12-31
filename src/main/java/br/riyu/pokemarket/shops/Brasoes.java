package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.network.BrasaoPayloads;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Regras do brasao das lojas. */
public final class Brasoes {
    private record Edicao(UUID loja, String dimensao, BlockPos perto) {}

    private static final Map<UUID, Edicao> EDITANDO = new HashMap<>();
    private static final Map<UUID, Long> ULTIMO_ENVIO = new HashMap<>();

    private Brasoes() {}

    public static void encerrar(UUID jogador) {
        EDITANDO.remove(jogador);
        ULTIMO_ENVIO.remove(jogador);
    }

    public static boolean podeEditar(ServerPlayer jogador, UUID dono) {
        return jogador.getUUID().equals(dono) || (jogador.isCreative() && jogador.hasPermissions(2));
    }

    /** Abre o editor a partir da placa ou do balcao em "perto". */
    public static void abrir(ServerPlayer jogador, Loja loja, BlockPos perto) {
        if (loja == null) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.sem_loja"), true);
        } else if (!podeEditar(jogador, loja.dono())) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.loja_de_outro",
                    MercadoData.de(jogador.server).nome(loja.dono())), true);
        } else if (loja.excluindo()) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.loja_encerrando"), true);
        } else {
            EDITANDO.put(jogador.getUUID(), new Edicao(loja.id(), dimensao(jogador), perto.immutable()));
            PacketDistributor.sendToPlayer(jogador,
                    new BrasaoPayloads.Abrir(loja.id(), loja.nome(), loja.brasao(), Config.permitirPng()));
        }
    }

    public static void receber(ServerPlayer jogador, BrasaoPayloads.Definir p) {
        Edicao e = EDITANDO.get(jogador.getUUID());
        if (e == null || !e.loja().equals(p.loja()) || !e.dimensao().equals(dimensao(jogador))
                || !jogador.canInteractWithBlock(e.perto(), 4.0)) {
            jogador.displayClientMessage(Component.translatable("pokemarket.msg.longe_placa"), true);
            return;
        }
        long agora = jogador.serverLevel().getGameTime();
        Long antes = ULTIMO_ENVIO.put(jogador.getUUID(), agora);
        if (antes != null && agora >= antes && agora - antes < 20) return;
        MercadoData dados = MercadoData.de(jogador.server);
        Loja loja = dados.loja(p.loja());
        Resultado r = loja == null || !podeEditar(jogador, loja.dono()) ? Resultado.erro("sem_permissao_loja")
                : loja.excluindo() ? Resultado.erro("loja_encerrando") : definir(dados, ImagensData.de(jogador.server), loja, p.pronta(), p.pontos(), Config.permitirPng());
        jogador.displayClientMessage(Component.translatable("pokemarket.msg." + r.chave()), true);
        if (r.ok()) {
            String nome = Lojas.arrumarNome(p.nome());
            if (!nome.equals(loja.nome())) {
                String erro = Lojas.erroNome(dados, nome, loja.id());
                if (erro == null) dados.salvarLoja(dados.loja(p.loja()).comNome(nome));
                else jogador.displayClientMessage(Component.translatable("pokemarket.msg." + erro), true);
            }
            PokeMarket.LOG.info("[pokemarket] {} mudou o brasao da loja {} para '{}'",
                    jogador.getGameProfile().getName(), p.loja(), dados.loja(p.loja()).brasao());
        }
    }

    /** "pontos" vazio usa a imagem pronta (ou nenhuma, se "pronta" tambem for vazio). */
    public static Resultado definir(MercadoData dados, ImagensData imagens, Loja loja, String pronta, byte[] pontos,
                                    boolean permitirPng) {
        String novo;
        if (pontos.length > 0) {
            if (!permitirPng) return Resultado.erro("png_desligado");
            novo = imagens.guardar(pontos);
            if (novo == null) return Resultado.erro("imagem_invalida");
        } else if (pronta.isEmpty() || pronta.equals(loja.brasao()) || ImagemPronta.porId(pronta) != null) {
            novo = pronta;
        } else {
            return Resultado.erro("imagem_invalida");
        }
        String antigo = loja.brasao();
        dados.salvarLoja(loja.comBrasao(novo));
        if (dados.lojas().stream().noneMatch(l -> l.brasao().equals(antigo))) imagens.apagar(antigo);
        return Resultado.sucesso(novo.isEmpty() ? "brasao_removido" : "brasao_salvo");
    }

    public static String dimensao(ServerPlayer jogador) {
        return jogador.level().dimension().location().toString();
    }
}
