package br.riyu.pokemarket.transactions;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Uma linha do livro-caixa. Comprador e vendedor ficam com o mesmo id de transacao. */
public record Registro(UUID id, long momento, Tipo tipo, String outro, String item, int quantidade, long valor,
                       long taxa) {
    public enum Tipo { COMPRA, VENDA, ENVIO, RECEBIMENTO, ADMIN, CRIACAO, LANCE, LANCE_DEVOLVIDO, LEILAO_GANHO }

    public static Registro novo(UUID id, Tipo tipo, String outro, String item, int quantidade, long valor, long taxa) {
        return new Registro(id, System.currentTimeMillis(), tipo, outro, item, quantidade, valor, taxa);
    }

    public CompoundTag salvar() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putLong("Momento", momento);
        t.putString("Tipo", tipo.name());
        t.putString("Outro", outro);
        t.putString("Item", item);
        t.putInt("Quantidade", quantidade);
        t.putLong("Valor", valor);
        t.putLong("Taxa", taxa);
        return t;
    }

    public static Registro carregar(CompoundTag t) {
        Tipo tipo = Tipo.ADMIN;
        for (Tipo x : Tipo.values()) if (x.name().equals(t.getString("Tipo"))) tipo = x;
        return new Registro(t.getUUID("Id"), t.getLong("Momento"), tipo, t.getString("Outro"), t.getString("Item"),
                t.getInt("Quantidade"), t.getLong("Valor"), t.getLong("Taxa"));
    }

    public void escrever(RegistryFriendlyByteBuf b) {
        b.writeUUID(id);
        b.writeLong(momento);
        b.writeEnum(tipo);
        b.writeUtf(outro);
        b.writeUtf(item);
        b.writeVarInt(quantidade);
        b.writeLong(valor);
        b.writeLong(taxa);
    }

    public static Registro ler(RegistryFriendlyByteBuf b) {
        return new Registro(b.readUUID(), b.readLong(), b.readEnum(Tipo.class), b.readUtf(), b.readUtf(),
                b.readVarInt(), b.readLong(), b.readLong());
    }
}
