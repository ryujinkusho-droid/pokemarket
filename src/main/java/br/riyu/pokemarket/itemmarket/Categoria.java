package br.riyu.pokemarket.itemmarket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;

public enum Categoria {
    TODOS, BLOCOS, FERRAMENTAS, COMBATE, COMIDA, POKEMON, COBBLEMON, OUTROS;

    public static Categoria de(ItemStack s) {
        if (BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("cobblemon")) return COBBLEMON;
        if (s.has(DataComponents.FOOD)) return COMIDA;
        if (s.getItem() instanceof SwordItem || s.getItem() instanceof ArmorItem
                || s.getItem() instanceof ProjectileWeaponItem || s.getItem() instanceof ShieldItem) return COMBATE;
        if (s.has(DataComponents.TOOL)) return FERRAMENTAS;
        if (s.getItem() instanceof BlockItem) return BLOCOS;
        return OUTROS;
    }
}
