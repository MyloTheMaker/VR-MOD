package dev.herovr.bench;

import dev.herovr.ability.Abilities;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Tree;
import dev.herovr.gear.Upgrades;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The Upgrades page of the Hero's Bench: the tree of anything you wear or carry. Button = which one * STEP + which step of its tree. */
public class TreeMenu extends AbstractContainerMenu {
    /** Which one: a gear slot's number, or CARRIED + a place in your inventory. */
    public static final int CARRIED = 100, STEP = 1000, BENCH = 999, RESET = 998;

    private final ContainerLevelAccess access;
    private final Player player;
    /** The one to start with, or -1. */
    private final DataSlot first = DataSlot.standalone();

    public TreeMenu(int id, Inventory inv, ContainerLevelAccess access, int open) {
        super(ModContent.TREE_MENU.get(), id);
        this.access = access;
        this.player = inv.player;
        first.set(open);
        addDataSlot(first);
        // only so that your side knows what you have: nothing to click on
        for (int i = 0; i < 36; i++) addSlot(new Slot(inv, i, -10000, -10000) {
            @Override public boolean isActive() { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
            @Override public boolean mayPlace(ItemStack s) { return false; }
        });
    }

    public int first() { return first.get(); }

    /** Everything here with a tree: first what you wear. */
    public List<Integer> all() {
        List<Integer> out = new ArrayList<>();
        for (GearSlot s : GearSlot.values()) if (Tree.of(get(s.ordinal()).getItem()) != null) out.add(s.ordinal());
        for (int i = 0; i < 36; i++) if (Tree.of(get(CARRIED + i).getItem()) != null) out.add(CARRIED + i);
        return out;
    }

    public ItemStack get(int which) {
        if (which >= CARRIED) return which < CARRIED + 36 ? player.getInventory().items.get(which - CARRIED) : ItemStack.EMPTY;
        return which >= 0 && which < GearSlot.values().length ? Loadout.of(player).own(GearSlot.values()[which]) : ItemStack.EMPTY;
    }

    private void set(ServerPlayer p, int which, ItemStack s) {
        if (which >= CARRIED) { p.getInventory().items.set(which - CARRIED, s); p.getInventory().setChanged(); return; }
        Loadout l = Loadout.of(p);
        boolean on = l.isOn(Abilities.SUIT_UP);
        l = l.withGear(GearSlot.values()[which], s);
        Loadout.set(p, on && !l.isOn(Abilities.SUIT_UP) ? l.withOn(Abilities.SUIT_UP, true) : l);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0) return false;
        if (!(player instanceof ServerPlayer p)) return true;
        int which = id / STEP, step = id % STEP;
        if (step == BENCH) {
            access.execute((l, pos) -> p.openMenu(new net.minecraft.world.SimpleMenuProvider((i, inv, pl) -> new BenchMenu(i, inv, ContainerLevelAccess.create(l, pos)),
                net.minecraft.network.chat.Component.translatable("block.herovr.heros_bench"))));
            return true;
        }
        ItemStack s = get(which);
        Tree t = Tree.of(s.getItem());
        if (t == null) return false;
        List<String> has = Upgrades.has(s);
        if (step == RESET) { // half of what it cost comes back
            if (has.isEmpty()) return false;
            if (!p.hasInfiniteMaterials()) for (Tree.Node n : t.nodes) if (has.contains(n.id())) for (var c : t.cost(n).cost()) {
                ItemStack back = c.getItems()[0].copyWithCount(c.count() / 2);
                if (!back.isEmpty() && !p.getInventory().add(back)) p.drop(back, false);
            }
            ItemStack plain = s.copy();
            plain.remove(ModContent.UPGRADES.get());
            set(p, which, plain);
            sound(SoundEvents.GRINDSTONE_USE, 1f);
            return true;
        }
        if (step >= t.nodes.size()) return false;
        Tree.Node n = t.nodes.get(step);
        BenchRecipe cost = t.cost(n);
        if (!t.open(has, n) || !cost.canMake(p.getInventory())) return false;
        cost.pay(p.getInventory());
        set(p, which, Upgrades.with(s, n.id()));
        Awards.give(p, "upgrade");
        if (n.id().equals("mk3")) Awards.give(p, "mk3");
        sound(SoundEvents.SMITHING_TABLE_USE, 0.9f);
        sound(SoundEvents.BEACON_ACTIVATE, n.row() == 0 || n.row() == 4 ? 1.2f : 1.8f);
        return true;
    }

    private void sound(net.minecraft.sounds.SoundEvent s, float pitch) { access.execute((l, pos) -> l.playSound(null, pos, s, SoundSource.BLOCKS, 0.8f, pitch)); }

    @Override public ItemStack quickMoveStack(Player p, int slot) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) { return stillValid(access, p, ModContent.BENCH.get()); }
}
