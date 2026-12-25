package dev.herovr.suit;

import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Suits page of the Hero's Bench. Put a suit in, and the slots beside it are what's merged into it: they are the
 * suit's own contents, so taking the suit out takes them along, and taking a piece out un-merges it.
 */
public class SuitMenu extends AbstractContainerMenu {
    public static final int PIECES = SuitData.SLOTS.size();
    /** Buttons: merge everything you're wearing, or back to the bench's first page. */
    public static final int MERGE_WORN = 1, BENCH = 2;

    private final ContainerLevelAccess access;
    private boolean busy;
    private final SimpleContainer pieces = new SimpleContainer(PIECES) {
        @Override public void setChanged() { super.setChanged(); if (!busy) save(); }
    };
    private final SimpleContainer box = new SimpleContainer(1) {
        @Override public void setChanged() { super.setChanged(); if (!busy) load(); }
    };

    public SuitMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(ModContent.SUIT_MENU.get(), id);
        this.access = access;
        addSlot(new Slot(box, 0, 10, 22) {
            @Override public boolean mayPlace(ItemStack s) { return s.getItem() instanceof SuitItem; }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int i = 0; i < PIECES; i++) {
            int n = i;
            addSlot(new Slot(pieces, i, x(SuitData.SLOTS.get(i)), y(SuitData.SLOTS.get(i))) {
                @Override public boolean mayPlace(ItemStack s) { return fits(SuitData.SLOTS.get(n), s); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 58 + c * 18, 142 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 58 + c * 18, 200));
    }

    private static int x(GearSlot s) { return switch (s) { case HEAD, LEFT_WRIST, TOME -> 40; default -> 128; }; }
    private static int y(GearSlot s) { return switch (s) { case HEAD, BACK -> 22; case LEFT_WRIST, RIGHT_WRIST -> 50; default -> 78; }; }

    public ItemStack suit() { return box.getItem(0); }
    private boolean hasSuit() { return suit().getItem() instanceof SuitItem; }

    private boolean fits(GearSlot slot, ItemStack s) {
        if (!hasSuit() || !(s.getItem() instanceof GearItem g) || g.type != slot.type) return false;
        return slot.side == null || !g.onlyOne() || !pieces.getItem(SuitData.SLOTS.indexOf(GearSlot.wrist(slot.side.opposite()))).is(g);
    }

    private void load() {
        busy = true;
        for (int i = 0; i < PIECES; i++) pieces.setItem(i, hasSuit() ? SuitItem.data(suit()).stack(SuitData.SLOTS.get(i)) : ItemStack.EMPTY);
        busy = false;
    }

    private void save() {
        if (!hasSuit()) return;
        NonNullList<ItemStack> all = NonNullList.withSize(PIECES, ItemStack.EMPTY);
        for (int i = 0; i < PIECES; i++) all.set(i, pieces.getItem(i).copy());
        suit().set(ModContent.SUIT_DATA.get(), SuitItem.data(suit()).withGear(all));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer p)) return false;
        if (id == BENCH) {
            access.execute((l, pos) -> p.openMenu(l.getBlockState(pos).getMenuProvider(l, pos)));
            return true;
        }
        return id == MERGE_WORN && mergeWorn(p);
    }

    /** Moves what you're wearing into the suit, wherever the suit has room for it. */
    public boolean mergeWorn(ServerPlayer p) {
        if (!hasSuit()) return false;
        boolean any = false;
        for (int i = 0; i < PIECES; i++) {
            GearSlot s = SuitData.SLOTS.get(i);
            ItemStack worn = Loadout.of(p).own(s);
            if (worn.isEmpty() || !pieces.getItem(i).isEmpty() || !fits(s, worn)) continue;
            pieces.setItem(i, worn.copy());
            Loadout.set(p, Loadout.of(p).withGear(s, ItemStack.EMPTY));
            any = true;
        }
        if (any) access.execute((l, pos) -> l.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1f, 1.3f));
        return any;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int own = 1 + PIECES;
        if (!(index < own ? moveItemStackTo(stack, own, slots.size(), true) : moveItemStackTo(stack, 0, own, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, before);
        return before;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        access.execute((l, pos) -> clearContainer(p, box)); // the pieces go with it
    }

    @Override public boolean stillValid(Player p) { return stillValid(access, p, ModContent.BENCH.get()); }

    /** Which gear slot a menu slot (1 and up) stands for. */
    public static GearSlot slot(int index) { return SuitData.SLOTS.get(index - 1); }
}
