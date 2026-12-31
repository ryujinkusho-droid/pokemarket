package br.riyu.pokemarket.shops;

import net.minecraft.server.level.ServerPlayer;

/** O que um funcionario pode fazer em UMA loja. O dono pode tudo na loja dele; nome, brasao e Pokemon sao so dele. */
public enum Permissao {
    VITRINES, ESTOQUE, PRECOS, ANUNCIOS, RELATORIOS, FUNCIONARIOS;

    public static final int TODAS = (1 << values().length) - 1;

    public int bit() {
        return 1 << ordinal();
    }

    public boolean em(int mascara) {
        return (mascara & bit()) != 0;
    }

    /** Permissoes do jogador nesta loja; 0 para visitantes. Admin no criativo pode tudo. */
    public static int de(ServerPlayer jogador, Loja loja) {
        if (loja == null) return 0;
        int minhas = Brasoes.podeEditar(jogador, loja.dono()) ? TODAS : loja.permissoes(jogador.getUUID());
        // Sendo excluida, so da para olhar o livro-caixa.
        return loja.excluindo() ? minhas & RELATORIOS.bit() : minhas;
    }

    public boolean tem(ServerPlayer jogador, Loja loja) {
        return em(de(jogador, loja));
    }
}
