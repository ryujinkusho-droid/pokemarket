package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.UUID;

/** Funcionarios de uma loja. "comoDono" vale para o dono e para o admin no criativo. */
public final class Equipe {
    public static final int MAXIMO = 20;

    private Equipe() {}

    /** Entra sem nenhuma permissao; cada uma e dada depois. */
    public static Resultado adicionar(MercadoData dados, Loja loja, int minhas, boolean comoDono, String nome) {
        if (!comoDono && !Permissao.FUNCIONARIOS.em(minhas)) return Resultado.erro("sem_permissao_loja");
        UUID quem = dados.procurar(nome);
        if (quem == null) return Resultado.erro("jogador_desconhecido");
        if (quem.equals(loja.dono())) return Resultado.erro("ja_e_dono");
        if (loja.equipe().containsKey(quem)) return Resultado.erro("ja_trabalha_aqui");
        if (loja.equipe().size() >= MAXIMO) return Resultado.erro("equipe_cheia");
        dados.salvarLoja(loja.comFuncionario(quem, 0));
        return Resultado.sucesso("funcionario_entrou");
    }

    public static Resultado mudar(MercadoData dados, Loja loja, UUID autor, int minhas, boolean comoDono, UUID alvo,
                                  int novas) {
        if (!loja.equipe().containsKey(alvo)) return Resultado.erro("funcionario_sumiu");
        if (!pode(loja, autor, minhas, comoDono, alvo, loja.permissoes(alvo) ^ novas)) {
            return Resultado.erro("sem_permissao_loja");
        }
        dados.salvarLoja(loja.comFuncionario(alvo, novas & Permissao.TODAS));
        return Resultado.sucesso("permissoes_salvas");
    }

    public static Resultado remover(MercadoData dados, Loja loja, UUID autor, int minhas, boolean comoDono, UUID alvo) {
        if (!loja.equipe().containsKey(alvo)) return Resultado.erro("funcionario_sumiu");
        if (!pode(loja, autor, minhas, comoDono, alvo, loja.permissoes(alvo))) {
            return Resultado.erro("sem_permissao_loja");
        }
        dados.salvarLoja(loja.semFuncionario(alvo));
        return Resultado.sucesso("funcionario_saiu");
    }

    /** Um gerente so da ou tira o que ele mesmo tem, nunca mexe em outro gerente nem em si mesmo. */
    private static boolean pode(Loja loja, UUID autor, int minhas, boolean comoDono, UUID alvo, int mudadas) {
        if (comoDono) return true;
        return Permissao.FUNCIONARIOS.em(minhas) && !autor.equals(alvo)
                && !Permissao.FUNCIONARIOS.em(loja.permissoes(alvo))
                && (mudadas & ~(minhas & ~Permissao.FUNCIONARIOS.bit())) == 0;
    }
}
