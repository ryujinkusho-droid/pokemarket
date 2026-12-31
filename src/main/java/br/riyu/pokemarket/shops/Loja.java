package br.riyu.pokemarket.shops;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * Um estabelecimento, criado junto com o balcao. O brasao pertence a ele, nao ao jogador: quem tem dois balcoes
 * tem duas lojas, cada uma com o seu. Sem balcao ("pos" null), a loja espera o dono montar outro.
 *
 * @param brasao vazio, o id de uma imagem da biblioteca, ou "png:" seguido do codigo da imagem enviada
 */
public record Loja(UUID id, UUID dono, String nome, String dimensao, BlockPos pos, String brasao) {
    public static final int MAX_NOME = 32;

    public Loja em(String novaDimensao, BlockPos novaPos) {
        return new Loja(id, dono, nome, novaDimensao, novaPos, brasao);
    }

    public Loja comBrasao(String novo) {
        return new Loja(id, dono, nome, dimensao, pos, novo);
    }

    public Loja comNome(String novo) {
        return new Loja(id, dono, novo, dimensao, pos, brasao);
    }

    /** Tira codigos de cor e caracteres invisiveis. */
    public static String limparNome(String nome, int maximo) {
        String limpo = nome.replaceAll("[\\p{Cntrl}\u00a7]", "").trim();
        return limpo.length() > maximo ? limpo.substring(0, maximo).trim() : limpo;
    }

    public CompoundTag salvar() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putUUID("Dono", dono);
        t.putString("Nome", nome);
        t.putString("Dimensao", dimensao);
        if (pos != null) t.putLong("Pos", pos.asLong());
        t.putString("Brasao", brasao);
        return t;
    }

    public static Loja carregar(CompoundTag t) {
        return new Loja(t.getUUID("Id"), t.getUUID("Dono"), t.getString("Nome"), t.getString("Dimensao"),
                t.contains("Pos") ? BlockPos.of(t.getLong("Pos")) : null, t.getString("Brasao"));
    }
}
