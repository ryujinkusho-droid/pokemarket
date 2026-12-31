package br.riyu.pokemarket.storage;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** Contas de estoque sobre qualquer container. */
public final class Armazem {
    private Armazem() {}

    public static int contar(Container c, ItemStack modelo) {
        int total = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, modelo)) total += s.getCount();
        }
        return total;
    }

    /** Retira exatamente "quantidade" ou nao mexe em nada. */
    public static boolean retirar(Container c, ItemStack modelo, int quantidade) {
        if (quantidade <= 0 || contar(c, modelo) < quantidade) return false;
        int falta = quantidade;
        for (int i = 0; i < c.getContainerSize() && falta > 0; i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, modelo)) continue;
            int n = Math.min(falta, s.getCount());
            c.setItem(i, n == s.getCount() ? ItemStack.EMPTY : s.copyWithCount(s.getCount() - n));
            falta -= n;
        }
        return true;
    }

    /** Guarda o que couber e devolve quanto sobrou. */
    public static int guardar(Container c, ItemStack modelo, int quantidade) {
        int falta = quantidade;
        int max = modelo.getMaxStackSize();
        for (int i = 0; i < c.getContainerSize() && falta > 0; i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, modelo) || s.getCount() >= max) continue;
            int n = Math.min(falta, max - s.getCount());
            c.setItem(i, s.copyWithCount(s.getCount() + n));
            falta -= n;
        }
        for (int i = 0; i < c.getContainerSize() && falta > 0; i++) {
            if (!c.getItem(i).isEmpty()) continue;
            int n = Math.min(falta, max);
            c.setItem(i, modelo.copyWithCount(n));
            falta -= n;
        }
        return falta;
    }
}
