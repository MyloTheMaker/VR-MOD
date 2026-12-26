package dev.herovr.gear;

import dev.herovr.ability.Ability;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Something you wear in a gear slot. It gives its wearer a list of abilities; the abilities do the work. */
public class GearItem extends Item {
    public final GearSlot.Type type;
    public final List<Ability> abilities;
    /** The colors it's made in; the Hero's Bench changes them. */
    public final GearColors look;

    public GearItem(Properties props, GearSlot.Type type, GearColors look, Ability... abilities) {
        super(props.stacksTo(1));
        this.type = type;
        this.look = look;
        this.abilities = List.of(abilities);
    }

    /** What this very one gives you: some hold things that give more. */
    public List<Ability> abilities(ItemStack stack) { return abilities; }

    @Override
    public Component getName(ItemStack stack) { return Upgrades.is(stack) ? Component.translatable("item.herovr.mk" + Upgrades.mk(stack), super.getName(stack)) : super.getName(stack); }

    private GearSet set;

    /** Makes it part of a set. */
    public GearItem in(GearSet s) { set = s; return this; }

    @javax.annotation.Nullable
    public GearSet set() { return set; }

    /** This gadget's colors, or its item's own if nobody changed them. */
    public static GearColors colors(ItemStack stack) {
        GearColors c = stack.get(ModContent.COLORS.get());
        return c != null ? c : stack.getItem() instanceof GearItem g ? g.look : new GearColors(0xFFFFFF, 0xFFFFFF, 0xFFFFFF);
    }

    /** The glow color of whatever is in a slot (webs, beams and magic use it), or the fallback if it's empty. */
    public static int glow(Loadout l, GearSlot slot, int fallback) {
        return l.item(slot) == null ? fallback : colors(l.gear(slot)).glow();
    }

    /** Can't wear two of these at once. */
    public boolean onlyOne() { return this == ModContent.SHIELD.get(); }

    /** Right-click (or trigger in VR) puts it on; whatever was in the slot comes back to your hand. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
        Loadout l = Loadout.of(sp);
        GearSlot slot = pickSlot(sp, l, hand);
        ItemStack old = l.own(slot).copy();
        ItemStack one = held.copyWithCount(1);
        Loadout.set(sp, l.withGear(slot, one));
        level.playSound(null, sp.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
        return InteractionResultHolder.success(old);
    }

    private GearSlot pickSlot(ServerPlayer p, Loadout l, InteractionHand hand) {
        if (type == GearSlot.Type.WRIST) {
            Side side = dev.herovr.vr.VR.sideOf(p, hand);
            GearSlot mine = GearSlot.wrist(side), other = GearSlot.wrist(side.opposite());
            if (onlyOne() && l.own(other).is(this)) return other;
            return !l.own(mine).isEmpty() && l.own(other).isEmpty() ? other : mine;
        }
        for (GearSlot s : GearSlot.values()) if (s.type == type) return s;
        throw new IllegalStateException("No slot for " + type);
    }

    /** What an upgraded one does that the ordinary one doesn't. */
    public static net.minecraft.network.chat.MutableComponent perk(Item i) { return Component.translatable("upgrade.herovr." + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath()); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.herovr.type." + type.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        for (Ability a : abilities(stack)) {
            tip.add(Component.literal("- ").append(a.displayName()).withStyle(ChatFormatting.AQUA));
            if (flag.hasShiftDown()) tip.add(Component.literal("  ").append(a.description()).withStyle(ChatFormatting.DARK_GRAY));
        }
        String extra = getDescriptionId() + ".passive";
        if (net.minecraft.locale.Language.getInstance().has(extra)) tip.add(Component.translatable(extra).withStyle(ChatFormatting.DARK_AQUA));
        if (Upgrades.is(stack)) {
            if (Upgrades.can(this)) tip.add(perk(this).withStyle(ChatFormatting.YELLOW));
            Tree tree = Tree.of(this);
            if (tree != null) for (Tree.Node n : tree.nodes) if (n.row() > 0 && n.row() < 4 && Upgrades.has(stack).contains(n.id())) {
                if (!flag.hasShiftDown()) { tip.add(Component.translatable("tooltip.herovr.upgraded", Upgrades.has(stack).size()).withStyle(ChatFormatting.GOLD)); break; }
                tip.add(Component.literal("+ ").append(n.says(this)).withStyle(ChatFormatting.GOLD));
            }
        }
        if (set != null) {
            tip.add(Component.translatable("tooltip.herovr.set", set.label()).withStyle(ChatFormatting.GOLD));
            if (flag.hasShiftDown()) tip.add(Component.literal("  ").append(set.bonus()).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (!flag.hasShiftDown()) tip.add(Component.translatable("tooltip.herovr.shift").withStyle(ChatFormatting.DARK_GRAY));
    }
}
