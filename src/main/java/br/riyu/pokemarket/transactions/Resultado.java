package br.riyu.pokemarket.transactions;

/** Resposta de uma operacao. "chave" vira o texto pokemarket.msg.<chave> no idioma do jogador. */
public record Resultado(boolean ok, String chave) {
    public static final Resultado NADA = new Resultado(true, "");

    public static Resultado sucesso(String chave) {
        return new Resultado(true, chave);
    }

    public static Resultado erro(String chave) {
        return new Resultado(false, chave);
    }
}
