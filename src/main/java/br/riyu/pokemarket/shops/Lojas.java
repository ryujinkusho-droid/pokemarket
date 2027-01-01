package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.Leilao;
import br.riyu.pokemarket.auction.Leiloes;
import br.riyu.pokemarket.config.Config;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.ImagensData;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Criar, transferir e excluir lojas. Cada operacao acontece inteira em um tick do servidor, e tudo que ela muda
 * mora no mesmo arquivo: se o servidor cair, o mundo volta para antes ou para depois dela, nunca para o meio.
 */
public final class Lojas {
    /** Opcoes do servidor para lojas. */
    public record Limites(boolean podeCriar, boolean podeTransferir, int maxLojas, long custo, int horas,
                          int maxVitrines) {
        public static final Limites PADRAO = new Limites(true, true, 3, 0, 24, 10);
    }

    public static final int MIN_NOME = 3;
    private static final Pattern NOME = Pattern.compile("[\\p{L}\\p{N} '&.,!-]+");

    private Lojas() {}

    // ---------- nome ----------

    public static String arrumarNome(String nome) {
        return nome.strip().replaceAll("\\s+", " ");
    }

    /** Null se o nome pode ser usado por "dela" (null para uma loja nova), ou o motivo. */
    public static String erroNome(MercadoData dados, String nome, UUID dela) {
        if (nome.length() < MIN_NOME || nome.length() > Loja.MAX_NOME) return "nome_tamanho";
        if (!NOME.matcher(nome).matches()) return "nome_proibido";
        Loja outra = dados.lojaChamada(nome);
        return outra == null || outra.id().equals(dela) ? null : "nome_repetido";
    }

    // ---------- criacao e balcao ----------

    /** A loja nasce vazia. "pos" null cria sem balcao. */
    public static Resultado criar(MercadoData dados, Regras regras, Limites limites, boolean admin, UUID dono,
                                  String pedido, Ramo ramo, String brasao, String dimensao, BlockPos pos) {
        if (!limites.podeCriar() && !admin) return Resultado.erro("criacao_desligada");
        if (dados.lojasDe(dono).size() >= limites.maxLojas()) return Resultado.erro("muitas_lojas");
        String nome = arrumarNome(pedido);
        String erro = erroNome(dados, nome, null);
        if (erro != null) return Resultado.erro(erro);
        if (limites.custo() > 0) {
            if (!dados.carteiras().debitar(dono, limites.custo())) return Resultado.erro("sem_saldo");
            dados.registrar(dono, Registro.novo(UUID.randomUUID(), Registro.Tipo.CRIACAO, nome, "", 0, -limites.custo(),
                    0), regras);
        }
        Loja l = Loja.nova(dono, nome, ramo, brasao);
        dados.salvarLoja(l);
        dados.adotar(l);
        if (pos != null) ligar(dados, l, dimensao, pos);
        PokeMarket.LOG.info("[pokemarket] {} criou a loja '{}' ({})", dados.nome(dono), nome, l.id());
        return Resultado.sucesso("loja_criada");
    }

    /** Passa a loja para este balcao. O balcao que ela usava fica livre. */
    public static Loja ligar(MercadoData dados, Loja loja, String dimensao, BlockPos pos) {
        if (loja.pos() != null) dados.balcaoLivre(loja.dimensao(), loja.pos(), loja.dono());
        dados.esquecerBalcao(dimensao, pos);
        Loja nova = loja.em(dimensao, pos.immutable());
        dados.salvarLoja(nova);
        return nova;
    }

    /** Se o dono tem uma unica loja sem balcao, e ela que volta aqui. Null quando ele ainda precisa escolher. */
    public static Loja balcaoColocado(MercadoData dados, UUID dono, String dimensao, BlockPos pos) {
        dados.balcaoLivre(dimensao, pos, dono);
        List<Loja> guardadas = dados.lojasDe(dono).stream().filter(l -> l.pos() == null && !l.excluindo()).toList();
        return guardadas.size() == 1 ? ligar(dados, guardadas.get(0), dimensao, pos) : null;
    }

    // ---------- exclusao ----------

    /** Primeira etapa: tudo para, mas nada sai do lugar, entao ainda da para voltar atras. */
    public static Resultado pedirExclusao(MercadoData dados, Loja loja, String nomeDigitado, long prazo) {
        if (loja.excluindo()) return Resultado.erro("loja_encerrando");
        if (!arrumarNome(nomeDigitado).equalsIgnoreCase(loja.nome())) return Resultado.erro("nome_nao_confere");
        // Quem deu lance tem um compromisso com o vendedor: o leilao precisa terminar antes.
        if (dados.leiloesDa(loja.id()).stream().anyMatch(l -> l.lances() > 0)) {
            return Resultado.erro("leilao_com_lances");
        }
        dados.salvarLoja(loja.comPrazo(prazo));
        PokeMarket.LOG.info("[pokemarket] exclusao da loja '{}' ({}) pedida", loja.nome(), loja.id());
        return Resultado.sucesso("exclusao_pedida");
    }

    public static Resultado cancelarExclusao(MercadoData dados, Loja loja) {
        if (!loja.excluindo()) return Resultado.erro("loja_sumiu");
        dados.salvarLoja(loja.comPrazo(0));
        PokeMarket.LOG.info("[pokemarket] exclusao da loja '{}' ({}) cancelada", loja.nome(), loja.id());
        return Resultado.sucesso("exclusao_cancelada");
    }

    /** Segunda etapa, sem volta: devolve tudo ao dono, solta os vinculos e arquiva a loja com o historico. */
    public static void encerrar(MercadoData dados, ImagensData imagens, Loja loja) {
        int devolvidos = 0;
        // Os produtos voltam para o estoque, que e devolvido logo abaixo; lances, so no caso do comando de admin.
        for (Leilao l : dados.leiloesDa(loja.id())) {
            Leiloes.cancelar(dados, Config.regrasLeilao(), Config.regras(), loja, l.id(), true, System.currentTimeMillis());
        }
        for (AnuncioItem a : dados.anunciosDa(loja.id())) {
            dados.removerAnuncio(a.id());
            dados.entregarAnuncio(a.vendedor(), a, a.quantidade());
            devolvidos += a.quantidade();
        }
        SimpleContainer estoque = dados.estoque(loja.id());
        for (int i = 0; i < estoque.getContainerSize(); i++) {
            ItemStack s = estoque.getItem(i);
            if (s.isEmpty()) continue;
            estoque.setItem(i, ItemStack.EMPTY);
            dados.entregar(loja.dono(), s, s.getCount());
            devolvidos += s.getCount();
        }
        for (Vitrine v : dados.vitrinesDaLoja(loja.id())) {
            // As guardadas somem e liberam o limite; as que estao no mundo ficam vazias, prontas para outra loja.
            if (v.colocada()) {
                dados.salvarVitrine(v.em(null, v.dimensao(), v.pos()).com(v.nome(), v.ativa(), Vitrine.SEM_PRODUTOS));
            } else {
                dados.excluirVitrine(v.id());
            }
        }
        if (loja.pos() != null) dados.balcaoLivre(loja.dimensao(), loja.pos(), loja.dono());
        dados.arquivar(loja.encerrada(System.currentTimeMillis()));
        if (dados.lojas().stream().noneMatch(l -> l.brasao().equals(loja.brasao()))) imagens.apagar(loja.brasao());
        PokeMarket.LOG.info("[pokemarket] loja '{}' ({}) de {} encerrada, {} produtos devolvidos", loja.nome(), loja.id(),
                dados.nome(loja.dono()), devolvidos);
    }

    /** Devolve as lojas encerradas agora. */
    public static List<Loja> encerrarVencidas(MercadoData dados, ImagensData imagens, long agora) {
        List<Loja> vencidas = new ArrayList<>();
        for (Loja l : dados.lojas()) if (l.excluindo() && l.prazo() <= agora) vencidas.add(l);
        for (Loja l : vencidas) encerrar(dados, imagens, l);
        return vencidas;
    }

    // ---------- transferencia ----------

    /** Nome vazio retira a oferta. */
    public static Resultado oferecer(MercadoData dados, Limites limites, Loja loja, String nomeJogador) {
        if (loja.excluindo()) return Resultado.erro("loja_encerrando");
        if (nomeJogador.isBlank()) {
            dados.salvarLoja(loja.comOferta(null));
            return Resultado.sucesso("oferta_retirada");
        }
        if (!limites.podeTransferir()) return Resultado.erro("transferencia_desligada");
        if (!dados.leiloesDa(loja.id()).isEmpty()) return Resultado.erro("leilao_ativo");
        UUID para = dados.procurar(nomeJogador.strip());
        if (para == null) return Resultado.erro("jogador_desconhecido");
        if (para.equals(loja.dono())) return Resultado.erro("ja_e_dono");
        dados.salvarLoja(loja.comOferta(para));
        PokeMarket.LOG.info("[pokemarket] loja '{}' ({}) oferecida a {}", loja.nome(), loja.id(), dados.nome(para));
        return Resultado.sucesso("oferta_enviada");
    }

    public static Resultado recusar(MercadoData dados, Loja loja, UUID quem) {
        if (!quem.equals(loja.ofertaPara())) return Resultado.erro("oferta_sumiu");
        dados.salvarLoja(loja.comOferta(null));
        return Resultado.sucesso("oferta_recusada");
    }

    /**
     * A mesma loja troca de dono, com estoque, itens anunciados, equipe, vitrines e historico. Os Pokemon anunciados
     * sao do antigo dono, entao voltam para ele.
     */
    public static Resultado aceitar(MercadoData dados, Limites limites, Loja loja, UUID quem) {
        if (loja.excluindo() || !quem.equals(loja.ofertaPara())) return Resultado.erro("oferta_sumiu");
        if (!limites.podeTransferir()) return Resultado.erro("transferencia_desligada");
        if (!dados.leiloesDa(loja.id()).isEmpty()) return Resultado.erro("leilao_ativo");
        if (dados.lojasDe(quem).size() >= limites.maxLojas()) return Resultado.erro("muitas_lojas");
        List<Vitrine> vitrines = dados.vitrinesDaLoja(loja.id());
        if (!vitrines.isEmpty() && dados.vitrinesDe(quem).size() + vitrines.size() > limites.maxVitrines()) {
            return Resultado.erro("vitrines_demais");
        }
        UUID antigo = loja.dono();
        for (AnuncioItem a : dados.anunciosDa(loja.id())) {
            if (a.ehPokemon()) {
                dados.removerAnuncio(a.id());
                dados.entregarAnuncio(a.vendedor(), a, 1);
            } else {
                dados.salvarAnuncio(a.deVendedor(quem));
            }
        }
        // Le de novo: retirar um Pokemon anunciado tambem mudou a vitrine dele.
        for (Vitrine v : dados.vitrinesDaLoja(loja.id())) dados.salvarVitrine(v.comDono(quem));
        dados.salvarLoja(loja.comDono(quem));
        PokeMarket.LOG.info("[pokemarket] loja '{}' ({}) passou de {} para {}", loja.nome(), loja.id(),
                dados.nome(antigo), dados.nome(quem));
        return Resultado.sucesso("loja_recebida");
    }
}
