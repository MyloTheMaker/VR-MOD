package dev.herovr.gear;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The gear screen's slots: one per {@link GearSlot}, then your inventory. */
public class GearMenu extends AbstractContainerMenu {
    public static final int GEAR = GearSlot.values().length;

    public GearMenu(int id, Inventory inv) {
        super(ModContent.GEAR_MENU.get(), id);
        SimpleContainer box = new SimpleContainer(GEAR);
        if (inv.player instanceof ServerPlayer sp) {
            Loadout l = Loadout.of(sp);
            for (GearSlot s : GearSlot.values()) box.setItem(s.ordinal(), l.own(s).copy());
            box.addListener(c -> save(sp, c));
        }
        for (GearSlot s : GearSlot.values()) addSlot(new Slot(box, s.ordinal(), x(s), y(s)) {
            @Override public boolean mayPlace(ItemStack stack) {
                if (!(stack.getItem() instanceof GearItem g) || g.type != s.type || g instanceof dev.herovr.norse.HammerItem || g instanceof dev.herovr.norse.ThunderArmor) return false; // you lift that one with your hand
                return s.side == null || !g.onlyOne() || !box.getItem(GearSlot.wrist(s.side.opposite()).ordinal()).is(g);
            }
            @Override public boolean mayPickup(Player who) { return !(getItem().getItem() instanceof dev.herovr.norse.ThunderArmor); }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 96 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 154));
    }

    // left and right wrists sit on their own sides; the back goes above the right wrist
    public static int x(GearSlot s) {
        return switch (s) { case LEFT_WRIST -> 44; case RIGHT_WRIST -> 116; case BACK -> 116; case TOME -> 44; default -> 80; };
    }

    public static int y(GearSlot s) {
        return switch (s) { case HEAD -> 20; case BACK, TOME -> 20; case SUIT -> 40; case BELT -> 60; case LEFT_WRIST, RIGHT_WRIST -> 50; };
    }

    private static void save(ServerPlayer p, Container c) {
        Loadout l = Loadout.of(p);
        boolean changed = false;
        for (GearSlot s : GearSlot.values()) {
            if (!ItemStack.matches(l.own(s), c.getItem(s.ordinal()))) {
                l = l.withGear(s, c.getItem(s.ordinal()));
                changed = true;
            }
        }
        if (changed) Loadout.set(p, l);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        boolean moved = index < GEAR ? moveItemStackTo(stack, GEAR, slots.size(), true) : moveItemStackTo(stack, 0, GEAR, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) { return player.isAlive(); }
}
