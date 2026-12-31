package br.riyu.pokemarket.economy;

import br.riyu.pokemarket.config.Regras;
import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.transactions.Registro;
import br.riyu.pokemarket.transactions.Resultado;
import java.util.UUID;

public final class Transferencias {
    private Transferencias() {}

    public static Resultado enviar(MercadoData dados, Regras regras, UUID de, String nomeDestino, long valor) {
        UUID para = dados.procurar(nomeDestino);
        if (para == null) return Resultado.erro("jogador_desconhecido");
        if (para.equals(de)) return Resultado.erro("para_si_mesmo");
        if (valor <= 0) return Resultado.erro("valor_invalido");
        if (dados.carteiras().saldo(de) < valor) return Resultado.erro("sem_saldo");
        if (!dados.carteiras().mover(de, para, valor, 0)) return Resultado.erro("limite_saldo");
        UUID id = UUID.randomUUID();
        dados.registrar(de, Registro.novo(id, Registro.Tipo.ENVIO, dados.nome(para), "", 0, -valor, 0), regras);
        dados.registrar(para, Registro.novo(id, Registro.Tipo.RECEBIMENTO, dados.nome(de), "", 0, valor, 0), regras);
        dados.setDirty();
        return Resultado.sucesso("enviado");
    }
}
