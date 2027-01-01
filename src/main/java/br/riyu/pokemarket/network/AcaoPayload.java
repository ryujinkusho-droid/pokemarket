package br.riyu.pokemarket.network;

import br.riyu.pokemarket.PokeMarket;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Pedido do jogador. E so um pedido: preco, estoque, saldo e distancia sao conferidos no servidor.
 *
 * @param requisicao id unico do clique, para nunca executar duas vezes
 * @param alvo       anuncio, Pokemon, vitrine, funcionario ou loja, conforme o pedido
 * @param numero     quantidade (COMPRAR e ANUNCIAR) permissoes, ramo da loja ou 1 para aceitar a oferta
 * @param slot       posicao no estoque ou no time, ou o brasao pronto (CRIAR_LOJA)
 * @param valor      preco visto, preco pedido ou valor enviado
 * @param texto      id do item (ANUNCIAR) ou nome do jogador ou da loja
 */
public record AcaoPayload(UUID requisicao, Tipo tipo, UUID alvo, int numero, int slot, long valor, String texto,
                          Aba aba, Filtro filtro) implements CustomPacketPayload {
    public enum Tipo { CONSULTAR, COMPRAR, ANUNCIAR, CANCELAR, TRANSFERIR, ABRIR_ESTOQUE, ABRIR_BRASAO,
        ANUNCIAR_POKEMON, VER_ANUNCIO, VER_VITRINE, CONFIGURAR_VITRINE, ALTERNAR_VITRINE, EXCLUIR_VITRINE,
        TROCAR_LOJA_VITRINE, MUDAR_PRECO, ABRIR_LOJA, MOSTRAR_DONO, CONTRATAR, PERMISSOES, DEMITIR,
        MUDAR_RAMO, CRIAR_LOJA, GERENCIAR, USAR_BALCAO, EXCLUIR_LOJA, MANTER_LOJA, OFERECER_LOJA, RESPONDER_OFERTA,
        ABRIR_MERCADO }

    public static final UUID SEM_ALVO = new UUID(0, 0);
    public static final Type<AcaoPayload> TYPE = new Type<>(PokeMarket.id("acao"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AcaoPayload> CODEC =
            StreamCodec.of((b, p) -> p.escrever(b), AcaoPayload::ler);

    private void escrever(RegistryFriendlyByteBuf b) {
        b.writeUUID(requisicao);
        b.writeEnum(tipo);
        b.writeUUID(alvo);
        b.writeVarInt(numero);
        b.writeVarInt(slot);
        b.writeLong(valor);
        b.writeUtf(texto, 256);
        b.writeEnum(aba);
        filtro.escrever(b);
    }

    private static AcaoPayload ler(RegistryFriendlyByteBuf b) {
        return new AcaoPayload(b.readUUID(), b.readEnum(Tipo.class), b.readUUID(), b.readVarInt(), b.readVarInt(),
                b.readLong(), b.readUtf(256), b.readEnum(Aba.class), Filtro.ler(b));
    }

    @Override
    public Type<AcaoPayload> type() {
        return TYPE;
    }
}
