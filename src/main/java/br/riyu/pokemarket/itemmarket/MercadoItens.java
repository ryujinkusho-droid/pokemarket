package br.riyu.pokemarket.itemmarket;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.storage.Armazem;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Regras do mercado de itens. Roda so na thread do servidor. Toda operacao valida tudo primeiro e so depois
 * altera; dinheiro, anuncios e entregas moram no mesmo arquivo, entao sao salvos juntos.
 */
public final class MercadoItens {
    public static final int MAX_QUANTIDADE = 54 * 64;

    private MercadoItens() {}

    /** "itemEsperado" e o id que o jogador via na tela: se o estoque mudou, a operacao e recusada. */
    public static Resultado anunciar(MercadoData dados, Regras regras, Loja loja, int slot,
                                     String itemEsperado, int quantidade, long preco) {
        Container estoque = dados.estoque(loja.id());
        if (slot < 0 || slot >= estoque.getContainerSize()) return Resultado.erro("estoque_mudou");
        ItemStack noSlot = estoque.getItem(slot);
        if (noSlot.isEmpty() || !idDe(noSlot).equals(itemEsperado)) return Resultado.erro("estoque_mudou");
        if (preco < 1 || preco > regras.precoMaximo()) return Resultado.erro("preco_invalido");
        if (quantidade < 1 || quantidade > MAX_QUANTIDADE) return Resultado.erro("quantidade_invalida");
        long ativos = dados.anuncios().stream().filter(a -> a.vendedor().equals(loja.dono())).count();
        if (ativos >= regras.maxAnuncios()) return Resultado.erro("muitos_anuncios");
        ItemStack modelo = noSlot.copyWithCount(1);
        if (!Armazem.retirar(estoque, modelo, quantidade)) return Resultado.erro("sem_estoque");
        dados.salvarAnuncio(AnuncioItem.item(loja.dono(), loja.id(), modelo, quantidade, preco));
        return Resultado.sucesso("anunciado");
    }

    /** Quem esta olhando o preco antigo tem a compra recusada (ver comprar). */
    public static Resultado mudarPreco(MercadoData dados, Regras regras, Loja loja, UUID idAnuncio, long preco) {
        AnuncioItem a = dados.anuncio(idAnuncio);
        if (a == null) return Resultado.erro("anuncio_sumiu");
        if (!loja.id().equals(a.loja())) return Resultado.erro("sem_permissao");
        if (preco < 1 || preco > regras.precoMaximo()) return Resultado.erro("preco_invalido");
        dados.salvarAnuncio(a.comPreco(preco));
        return Resultado.sucesso("preco_salvo");
    }

    /** Volta para o estoque da loja. O que nao couber, e os Pokemon, vai para a Caixa de Entregas do dono. */
    public static Resultado cancelar(MercadoData dados, Loja loja, UUID idAnuncio) {
        AnuncioItem a = dados.anuncio(idAnuncio);
        if (a == null) return Resultado.erro("anuncio_sumiu");
        if (!loja.id().equals(a.loja())) return Resultado.erro("sem_permissao");
        dados.removerAnuncio(idAnuncio);
        if (a.ehPokemon()) {
            dados.entregarAnuncio(a.vendedor(), a, 1);
            return Resultado.sucesso("cancelado_pokemon");
        }
        int sobra = Armazem.guardar(dados.estoque(loja.id()), a.modelo(), a.quantidade());
        dados.entregar(a.vendedor(), a.modelo(), sobra);
        return Resultado.sucesso(sobra > 0 ? "cancelado_caixa" : "cancelado");
    }

    /** "precoVisto" impede pagar um valor diferente do que estava na tela. */
    public static Resultado comprar(MercadoData dados, Regras regras, UUID comprador, UUID idAnuncio,
                                    int quantidade, long precoVisto) {
        AnuncioItem a = dados.anuncio(idAnuncio);
        if (a == null) return Resultado.erro("anuncio_sumiu");
        if (!dados.aVenda(a)) return Resultado.erro("loja_fechada");
        if (a.vendedor().equals(comprador)) return Resultado.erro("seu_anuncio");
        if (a.precoUnitario() != precoVisto) return Resultado.erro("preco_mudou");
        if (quantidade < 1) return Resultado.erro("quantidade_invalida");
        if (quantidade > a.quantidade()) return Resultado.erro("sem_estoque");
        long total = a.precoUnitario() * quantidade; // no maximo 1e9 * 3456: cabe com folga em long
        long taxa = total * regras.taxaPorcento() / 100;
        if (dados.carteiras().saldo(comprador) < total) return Resultado.erro("sem_saldo");
        if (!dados.carteiras().mover(comprador, a.vendedor(), total, taxa)) return Resultado.erro("limite_saldo");

        if (quantidade == a.quantidade()) dados.removerAnuncio(idAnuncio);
        else dados.salvarAnuncio(a.comQuantidade(a.quantidade() - quantidade));
        dados.entregarAnuncio(comprador, a, quantidade);

        UUID transacao = UUID.randomUUID();
        String item = a.ehPokemon() ? a.rotulo() : idDe(a.modelo());
        dados.registrar(comprador, Registro.novo(transacao, Registro.Tipo.COMPRA, dados.nomeLoja(a), item,
                quantidade, -total, 0), regras);
        dados.registrarVenda(a, Registro.novo(transacao, Registro.Tipo.VENDA, dados.nome(comprador), item,
                quantidade, total - taxa, taxa), regras);
        PokeMarket.LOG.info("[pokemarket] {} {} comprou {}x {} de {} por {} PC (taxa {})", transacao,
                dados.nome(comprador), quantidade, item, dados.nome(a.vendedor()), total, taxa);
        return Resultado.sucesso("comprado");
    }

    public static String idDe(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }
}
