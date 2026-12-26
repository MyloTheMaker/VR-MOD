package dev.herovr.fabric;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

/** Small things NeoForge adds to the game's own classes; build.gradle points the shared code here. */
public final class Little {
    private Little() {}

    /** Only for tooltips, so only on a client. */
    public static boolean shift() { return Screen.hasShiftDown(); }

    public static int slots(ItemContainerContents c) { return c.items.size(); }
    public static ItemStack slot(ItemContainerContents c, int i) { return c.items.get(i).copy(); }

    public static <T extends Recipe<?>> RecipeType<T> recipeType(ResourceLocation id) {
        return new RecipeType<>() { @Override public String toString() { return id.toString(); } };
    }
}
