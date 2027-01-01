package br.riyu.pokemarket.auction;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.auction.LeilaoEncerrado.Motivo;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.itemmarket.AnuncioItem;
import br.riyu.pokemarket.itemmarket.MercadoItens;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.storage.Armazem;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Regras dos leiloes. Usa as mesmas carteiras, estoques e entregas do mercado. Roda so na thread do servidor: cada
 * operacao confere tudo, e so depois muda, sem nenhuma outra no meio. Dinheiro e produto estao sempre em um unico
 * lugar (jogador, loja, entrega ou leilao), e todos moram no mesmo arquivo.
 */
public final class Leiloes {
    private Leiloes() {}

    // ---------- criacao ----------

    /** Null se pode criar, ou o motivo. Nada foi reservado ainda. */
    public static String erroAoCriar(MercadoData dados, RegrasLeilao r, Loja loja, long inicial, long imediato,
                                     int horas) {
        if (loja.excluindo()) return "loja_encerrando";
        if (inicial < 1 || inicial > RegrasLeilao.TETO) return "lance_inicial_invalido";
        if (imediato != 0 && !r.imediato()) return "imediato_desligado";
        if (imediato != 0 && (imediato <= inicial || imediato > RegrasLeilao.TETO)) return "imediato_invalido";
        if (!r.horas().contains(horas)) return "duracao_invalida";
        long ativos = dados.leiloes().stream().filter(l -> l.vendedor().equals(loja.dono())).count();
        return ativos >= r.maxPorJogador() ? "muitos_leiloes" : null;
    }

    /** Tira do estoque da loja e publica. "itemEsperado" e o que o jogador via na tela. */
    public static Resultado criarItem(MercadoData dados, RegrasLeilao r, Loja loja, int slot, String itemEsperado,
                                      int quantidade, long inicial, long imediato, int horas, long agora) {
        if (!r.itens()) return Resultado.erro("leilao_itens_desligado");
        String erro = erroAoCriar(dados, r, loja, inicial, imediato, horas);
        if (erro != null) return Resultado.erro(erro);
        Container estoque = dados.estoque(loja.id());
        ItemStack noSlot = slot < 0 || slot >= estoque.getContainerSize() ? ItemStack.EMPTY : estoque.getItem(slot);
        if (noSlot.isEmpty() || !MercadoItens.idDe(noSlot).equals(itemEsperado)) return Resultado.erro("estoque_mudou");
        if (quantidade < 1 || quantidade > MercadoItens.MAX_QUANTIDADE) return Resultado.erro("quantidade_invalida");
        ItemStack modelo = noSlot.copyWithCount(1);
        if (!Armazem.retirar(estoque, modelo, quantidade)) return Resultado.erro("sem_estoque");
        publicar(dados, AnuncioItem.item(loja.dono(), loja.id(), modelo, quantidade, inicial), imediato, horas, agora);
        return Resultado.sucesso("leilao_criado");
    }

    /** O produto ja precisa ter sido retirado de onde estava. */
    public static void publicar(MercadoData dados, AnuncioItem produto, long imediato, int horas, long agora) {
        dados.salvarLeilao(Leilao.novo(produto, imediato, agora, horas));
        PokeMarket.LOG.info("[pokemarket] leilao {} criado por {}: {}x {}, inicial {}, imediato {}, {}h", produto.id(),
                dados.nome(produto.vendedor()), produto.quantidade(), nome(produto), produto.precoUnitario(), imediato,
                horas);
    }

    // ---------- lances e compra ----------

    private static String erroAoParticipar(MercadoData dados, Leilao l, UUID quem, long agora) {
        if (l == null || agora >= l.fim()) return "leilao_acabou";
        if (l.vendedor().equals(quem)) return "seu_leilao";
        Loja loja = dados.loja(l.produto().loja());
        return loja != null && loja.excluindo() ? "loja_encerrando" : null;
    }

    public static Resultado lance(MercadoData dados, RegrasLeilao r, Regras regras, UUID quem, UUID id, long valor,
                                  long agora) {
        Leilao l = dados.leilao(id);
        String erro = erroAoParticipar(dados, l, quem, agora);
        if (erro != null) return Resultado.erro(erro);
        if (quem.equals(l.lider())) return Resultado.erro("ja_lidera");
        if (valor < l.minimo(r.minimoPorcento())) return Resultado.erro("lance_baixo");
        if (valor > RegrasLeilao.TETO) return Resultado.erro("valor_invalido");
        if (l.imediato() > 0 && valor >= l.imediato()) return Resultado.erro("lance_paga_imediato");
        if (!dados.carteiras().debitar(quem, valor)) return Resultado.erro("sem_saldo");
        devolverLance(dados, regras, l);
        long fim = l.fim() - agora <= RegrasLeilao.ULTIMO_MINUTO ? l.fim() + r.extensaoMs() : l.fim();
        dados.salvarLeilao(l.comLance(quem, valor, fim));
        dados.registrar(quem, Registro.novo(UUID.randomUUID(), Registro.Tipo.LANCE, "", nome(l.produto()),
                l.produto().quantidade(), -valor, 0), regras);
        PokeMarket.LOG.info("[pokemarket] leilao {}: {} deu {} PC{}", id, dados.nome(quem), valor,
                fim == l.fim() ? "" : ", tempo estendido");
        return Resultado.sucesso("lance_dado");
    }

    public static Resultado comprar(MercadoData dados, RegrasLeilao r, Regras regras, UUID quem, UUID id,
                                    long precoVisto, long agora) {
        Leilao l = dados.leilao(id);
        String erro = erroAoParticipar(dados, l, quem, agora);
        if (erro != null) return Resultado.erro(erro);
        if (l.imediato() <= 0 || !r.imediato()) return Resultado.erro("sem_imediato");
        if (l.imediato() != precoVisto) return Resultado.erro("preco_mudou");
        // Quem lidera paga so a diferenca: o lance dele volta antes.
        long meu = quem.equals(l.lider()) ? l.lance() : 0;
        if (dados.carteiras().saldo(quem) + meu < l.imediato()) return Resultado.erro("sem_saldo");
        devolverLance(dados, regras, l);
        if (!dados.carteiras().debitar(quem, l.imediato())) throw new IllegalStateException("saldo mudou no meio da compra");
        dados.registrar(quem, Registro.novo(id, Registro.Tipo.COMPRA, dados.nomeLoja(l.produto()), nome(l.produto()),
                l.produto().quantidade(), -l.imediato(), 0), regras);
        concluir(dados, r, regras, l, quem, l.imediato(), Motivo.IMEDIATA, agora);
        return Resultado.sucesso("leilao_comprado");
    }

    /** Devolve o dinheiro reservado do lider, se houver. Quem chama precisa salvar ou remover o leilao em seguida. */
    private static void devolverLance(MercadoData dados, Regras regras, Leilao l) {
        if (l.lider() == null) return;
        dados.carteiras().devolver(l.lider(), l.lance());
        dados.registrar(l.lider(), Registro.novo(UUID.randomUUID(), Registro.Tipo.LANCE_DEVOLVIDO, "",
                nome(l.produto()), l.produto().quantidade(), l.lance(), 0), regras);
    }

    // ---------- encerramento ----------

    /** O dinheiro do vencedor ja saiu da carteira dele. O leilao deixa de existir aqui, entao so acontece uma vez. */
    private static LeilaoEncerrado concluir(MercadoData dados, RegrasLeilao r, Regras regras, Leilao l, UUID vencedor,
                                            long valor, Motivo motivo, long agora) {
        AnuncioItem p = l.produto();
        long taxa = valor * r.taxaPorcento() / 100;
        dados.removerLeilao(l.id());
        dados.carteiras().devolver(p.vendedor(), valor - taxa);
        dados.entregarAnuncio(vencedor, p, p.quantidade());
        dados.registrarVenda(p, Registro.novo(l.id(), Registro.Tipo.VENDA, dados.nome(vencedor), nome(p), p.quantidade(),
                valor - taxa, taxa), regras);
        return arquivar(dados, r, l, vencedor, valor, taxa, motivo, agora);
    }

    private static LeilaoEncerrado semVencedor(MercadoData dados, RegrasLeilao r, Leilao l, Motivo motivo, long agora) {
        AnuncioItem p = l.produto();
        dados.removerLeilao(l.id());
        Loja loja = dados.loja(p.loja());
        if (p.ehPokemon() || loja == null) {
            dados.entregarAnuncio(p.vendedor(), p, p.quantidade());
        } else {
            dados.entregar(p.vendedor(), p.modelo(), Armazem.guardar(dados.estoque(loja.id()), p.modelo(), p.quantidade()));
        }
        return arquivar(dados, r, l, null, 0, 0, motivo, agora);
    }

    private static LeilaoEncerrado arquivar(MercadoData dados, RegrasLeilao r, Leilao l, UUID vencedor, long valor,
                                            long taxa, Motivo motivo, long agora) {
        AnuncioItem p = l.produto();
        LeilaoEncerrado e = new LeilaoEncerrado(l.id(), p.modelo(), p.quantidade(), nome(p), p.vendedor(),
                dados.nomeLoja(p), vencedor, valor, taxa, agora, l.lances(), l.extensoes(), motivo, l.participantes());
        dados.arquivarLeilao(e, r.maxHistorico());
        PokeMarket.LOG.info("[pokemarket] leilao {} encerrado ({}): {}x {}, vencedor {}, {} PC, taxa {}", l.id(), motivo,
                p.quantidade(), nome(p), vencedor == null ? "-" : dados.nome(vencedor), valor, taxa);
        return e;
    }

    /** Encerra o que ja passou da hora, mesmo que tenha passado com o servidor desligado. */
    public static List<LeilaoEncerrado> encerrarVencidos(MercadoData dados, RegrasLeilao r, Regras regras, long agora) {
        List<LeilaoEncerrado> fechados = new ArrayList<>();
        for (Leilao l : List.copyOf(dados.leiloes())) {
            if (agora < l.fim()) continue;
            if (l.lider() == null) {
                fechados.add(semVencedor(dados, r, l, Motivo.SEM_LANCES, agora));
                continue;
            }
            dados.registrar(l.lider(), Registro.novo(l.id(), Registro.Tipo.LEILAO_GANHO, "", nome(l.produto()),
                    l.produto().quantidade(), 0, 0), regras);
            fechados.add(concluir(dados, r, regras, l, l.lider(), l.lance(), Motivo.VENDA, agora));
        }
        return fechados;
    }

    /** O vendedor so cancela sem lances. O admin cancela sempre, e o lider recebe o dinheiro de volta. */
    public static Resultado cancelar(MercadoData dados, RegrasLeilao r, Regras regras, Loja loja, UUID id,
                                     boolean admin, long agora) {
        Leilao l = dados.leilao(id);
        if (l == null) return Resultado.erro("leilao_acabou");
        if (!admin) {
            if (loja == null || !loja.id().equals(l.produto().loja())) return Resultado.erro("sem_permissao_loja");
            if (l.lances() > 0) return Resultado.erro("leilao_com_lances");
        }
        devolverLance(dados, regras, l);
        semVencedor(dados, r, l, admin ? Motivo.CANCELADO_ADMIN : Motivo.CANCELADO, agora);
        return Resultado.sucesso("leilao_cancelado");
    }

    public static String nome(AnuncioItem p) {
        return p.ehPokemon() ? p.rotulo() : MercadoItens.idDe(p.modelo());
    }
}
