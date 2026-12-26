package dev.herovr.cosmic;

import dev.herovr.ability.Ability;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Gear with sockets for star cores. It has its own powers plus those of the cores in it. */
public class CoreDevice extends GearItem {
    public final int sockets;

    public CoreDevice(Properties p, GearSlot.Type type, GearColors look, int sockets, Ability... own) {
        super(p, type, look, own);
        this.sockets = sockets;
    }

    @Override
    public List<Ability> abilities(ItemStack stack) {
        List<Core> in = Core.in(stack);
        if (in.isEmpty()) return abilities;
        List<Ability> all = new ArrayList<>(abilities);
        for (Core c : in) all.addAll(c.powers());
        return all;
    }

    @Override public boolean onlyOne() { return this == ModContent.STORM_AXE.get() || super.onlyOne(); }

    public static boolean room(ItemStack s, Core c) { return s.getItem() instanceof CoreDevice d && Core.in(s).size() < d.sockets && !Core.in(s).contains(c); }

    public static boolean add(ItemStack s, Core c) {
        if (!room(s, c)) return false;
        List<Core> next = new ArrayList<>(Core.in(s));
        next.add(c);
        s.set(ModContent.CORES.get(), List.copyOf(next));
        return true;
    }

    /** Takes the last one out, or null. */
    public static Core pop(ItemStack s) {
        List<Core> now = Core.in(s);
        if (now.isEmpty()) return null;
        if (now.size() == 1) s.remove(ModContent.CORES.get()); else s.set(ModContent.CORES.get(), List.copyOf(now.subList(0, now.size() - 1)));
        return now.getLast();
    }

    /** All the different ones someone wears. */
    public static Set<Core> worn(Player p) {
        Set<Core> all = EnumSet.noneOf(Core.class);
        Loadout l = Loadout.of(p);
        for (GearSlot s : GearSlot.values()) all.addAll(Core.in(l.gear(s)));
        return all;
    }

    /** Like a bundle: right-click it with a core to put it in, with nothing to take the last one out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack me, ItemStack other, Slot slot, ClickAction click, Player p, SlotAccess cursor) {
        if (click != ClickAction.SECONDARY || !slot.allowModification(p)) return false;
        if (other.isEmpty()) {
            Core c = pop(me);
            if (c == null) return false;
            cursor.set(c.item());
            p.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 1.2f);
            return true;
        }
        if (!(other.getItem() instanceof CoreItem c)) return false;
        if (add(me, c.core)) { other.shrink(1); p.playSound(SoundEvents.END_PORTAL_FRAME_FILL, 0.8f, 1.2f); }
        return true;
    }

    /** Sneaking takes a core out; otherwise you put it on. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || Core.in(held).isEmpty()) return super.use(level, player, hand);
        if (!level.isClientSide) {
            Core c = pop(held);
            if (c != null && !player.getInventory().add(c.item())) player.drop(c.item(), false);
        }
        player.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 1.2f);
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tip, flag);
        List<Core> in = Core.in(stack);
        tip.add(Component.translatable("tooltip.herovr.sockets", in.size(), sockets).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (Core c : in) tip.add(Component.literal("  ").append(c.item().getHoverName()).withColor(c.color));
    }
}
