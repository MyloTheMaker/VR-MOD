package dev.herovr.bench;

import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.ModContent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The bench: buttons 0 and up make things; from PAINT on, they color a part of what's in the slot. */
public class BenchMenu extends AbstractContainerMenu {
    /** PAINT + part * 100 + palette index. RESET = back to its own colors, SUITS = over to the Suits page. */
    public static final int PAINT = 10000, RESET = 9999, SUITS = 9998, UPGRADE = 9997;

    private final ContainerLevelAccess access;
    private final SimpleContainer box = new SimpleContainer(1);

    public BenchMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(ModContent.BENCH_MENU.get(), id);
        this.access = access;
        addSlot(new Slot(box, 0, 88, 24) {
            @Override public boolean mayPlace(ItemStack s) { return s.getItem() instanceof GearItem; }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 38 + c * 18, 132 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 38 + c * 18, 190));
    }

    public ItemStack painting() { return box.getItem(0); }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id == SUITS) {
            access.execute((l, pos) -> p.openMenu(new net.minecraft.world.SimpleMenuProvider((i, inv, pl) -> new dev.herovr.suit.SuitMenu(i, inv, ContainerLevelAccess.create(l, pos)),
                net.minecraft.network.chat.Component.translatable("container.herovr.suits"))));
            return true;
        }
        if (id == RESET || id >= PAINT) {
            ItemStack s = painting();
            if (!(s.getItem() instanceof GearItem)) return false;
            if (id == RESET) s.remove(ModContent.COLORS.get());
            else {
                int part = (id - PAINT) / 100, color = (id - PAINT) % 100;
                if (part >= GearColors.PARTS || color >= GearColors.COLUMNS * GearColors.ROWS) return false;
                s.set(ModContent.COLORS.get(), GearItem.colors(s).with(part, GearColors.palette(color)));
            }
            box.setChanged();
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) dev.herovr.gear.Awards.give(sp, "paint");
            access.execute((l, pos) -> l.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.7f, 1.2f));
            return true;
        }
        if (id == UPGRADE) { // over to the upgrade trees, with this one open
            ItemStack it = painting().copy();
            if (p.level().isClientSide) return true;
            access.execute((l, pos) -> {
                if (!it.isEmpty()) { box.setItem(0, ItemStack.EMPTY); if (!p.getInventory().add(it)) { p.drop(it, false); } }
                int at = -1;
                for (int i = 0; i < p.getInventory().items.size() && at < 0 ; i++) if (ItemStack.isSameItemSameComponents(p.getInventory().items.get(i), it)) at = TreeMenu.CARRIED + i;
                int open = at;
                p.openMenu(new net.minecraft.world.SimpleMenuProvider((i, inv, pl) -> new TreeMenu(i, inv, ContainerLevelAccess.create(l, pos), open), net.minecraft.network.chat.Component.translatable("container.herovr.upgrades")));
            });
            return true;
        }
        var all = BenchRecipe.all(p.level());
        if (id < 0 || id >= all.size()) return false;
        BenchRecipe r = all.get(id).value();
        if (!r.canMake(p.getInventory())) return false;
        if (!p.level().isClientSide) {
            r.pay(p.getInventory());
            ItemStack made = r.result().copy();
            if (!p.getInventory().add(made)) p.drop(made, false);
            access.execute((l, pos) -> l.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1f, 1.1f));
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (!(index == 0 ? moveItemStackTo(stack, 1, slots.size(), true) : moveItemStackTo(stack, 0, 1, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return before;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        access.execute((l, pos) -> clearContainer(p, box));
    }

    @Override public boolean stillValid(Player p) { return stillValid(access, p, ModContent.BENCH.get()); }
}
