package dev.herovr.gear;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.bench.BenchRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One gadget's upgrade tree: Mk II first, then a branch for each of its powers, one for its signature and one for how it fits,
 * each ending in a choice. With two branches finished it can become a Mk III. What's in it comes from {@link Trees}.
 */
public final class Tree {
    /** What a step makes better. Values are parts: 0.25 = a quarter more. */
    public enum Stat { POWER, REACH, AREA, QUICK, SPEED, LASTS }

    /** row 0 = Mk II, 1 to 3 = in a branch, 4 = Mk III. side: -1 and 1 = the two you choose between, else 0. */
    public record Node(String id, int column, int row, int side, @Nullable Ability power, @Nullable Stat stat, float much, @Nullable Perk perk, int level) {
        public String icon() { return perk != null ? perk.key() : stat != null ? stat.name().toLowerCase(java.util.Locale.ROOT) : id; }

        public Component label() {
            String roman = level <= 1 ? "I" : level == 2 ? "II" : "III";
            if (perk != null) return perk.steps() ? Component.translatable("perk.herovr." + perk.key()).append(" " + roman) : Component.translatable("perk.herovr." + perk.key());
            return stat != null ? Component.translatable("stat.herovr." + icon()).append(" " + roman) : Component.translatable("tree.herovr." + id);
        }

        public Component says(Item item) {
            if (perk != null) return Component.translatable("perk.herovr." + perk.key() + ".desc" + (perk.steps() && level > 1 ? "2" : ""));
            if (stat != null) return Component.translatable("stat.herovr." + icon() + ".desc", power.displayName(), Math.round(much * 100));
            return id.equals("mk2") && Upgrades.can(item) ? Component.translatable("tree.herovr.mk2.special", GearItem.perk(item)) : Component.translatable("tree.herovr." + id + ".desc");
        }
    }

    public final Item item;
    public final List<Node> nodes = new ArrayList<>();
    /** What each branch is about: a power, or null for the signature and fit ones, which come last in that order. */
    public final List<Ability> columns = new ArrayList<>();
    private final Item material;

    private static final Map<Item, Tree> ALL = new HashMap<>();
    private static final Map<Ability, List<Stat>> POWERS = new HashMap<>();
    private static final Map<String, String[]> GEAR = new HashMap<>();

    private static synchronized void read() {
        if (!GEAR.isEmpty()) return;
        String[] words = Trees.POWERS.trim().split("\\s+");
        for (int i = 0; i + 1 < words.length; i += 2) {
            Ability a = Abilities.get(dev.herovr.HeroVR.id(words[i]));
            if (a == null) throw new IllegalStateException("No such power: " + words[i]);
            List<Stat> s = new ArrayList<>();
            for (char c : words[i + 1].toCharArray()) s.add(Stat.values()["PRWQSL".indexOf(c)]);
            POWERS.put(a, s);
        }
        for (String line : Trees.GEAR.trim().split("\\R")) { String[] w = line.trim().split(" "); GEAR.put(w[0], w); }
    }

    /** Its tree, or null if there's none (the Super Suit: what's in it has its own). */
    @Nullable
    public static synchronized Tree of(Item item) {
        read();
        if (ALL.containsKey(item)) return ALL.get(item);
        String[] g = item instanceof GearItem ? GEAR.get(BuiltInRegistries.ITEM.getKey(item).getPath()) : null;
        Tree t = g == null ? null : new Tree((GearItem) item, g);
        ALL.put(item, t);
        return t;
    }

    private Tree(GearItem item, String[] g) {
        this.item = item;
        material = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(g[1]));
        nodes.add(new Node("mk2", 0, 0, 0, null, null, 0, null, 1));
        for (Ability a : item.abilities) {
            List<Stat> s = POWERS.get(a);
            if (s == null || columns.size() == 4) continue;
            int c = columns.size();
            columns.add(a);
            Stat one = s.getFirst(), two = s.size() > 1 ? s.get(1) : one;
            stat(a, c, 1, 0, one, 1);
            stat(a, c, 2, 0, two, two == one ? 2 : 1);
            if (s.size() == 1) { stat(a, c, 3, 0, one, 3); continue; }
            stat(a, c, 3, -1, one, 2);
            stat(a, c, 3, 1, s.size() > 2 ? s.get(2) : two, 2);
        }
        Perk a = Perk.valueOf(g[2]), b = Perk.valueOf(g[3]), c = Perk.valueOf(g[4]);
        perks("sig", a, a, b, c);
        perks("fit", Perk.PLATING, Perk.HEART, Perk.BULWARK, Perk.SWIFT);
        nodes.add(new Node("mk3", 0, 4, 0, null, null, 0, null, 1));
    }

    private static final float[] MUCH = {0.25f, 0.35f, 0.45f};

    private void stat(Ability a, int column, int row, int side, Stat s, int level) {
        nodes.add(new Node(a.id.getPath() + "/" + row + end(side), column, row, side, a, s, MUCH[level - 1], null, level));
    }

    private static String end(int side) { return side == 0 ? "" : side < 0 ? "a" : "b"; }

    private void perks(String id, Perk one, Perk two, Perk left, Perk right) {
        int c = columns.size();
        columns.add(null);
        nodes.add(new Node(id + "/1", c, 1, 0, null, null, 0, one, 1));
        nodes.add(new Node(id + "/2", c, 2, 0, null, null, 0, two, two == one ? 2 : 1));
        nodes.add(new Node(id + "/3a", c, 3, -1, null, null, 0, left, 1));
        nodes.add(new Node(id + "/3b", c, 3, 1, null, null, 0, right, 1));
    }

    /** How many branches are finished. */
    public int finished(List<String> has) { return (int) nodes.stream().filter(n -> n.row == 3 && has.contains(n.id)).map(Node::column).distinct().count(); }

    /** Could it be next (whatever it costs)? */
    public boolean open(List<String> has, Node n) {
        if (has.contains(n.id) || shut(has, n)) return false;
        return switch (n.row) {
            case 0 -> true;
            case 1 -> has.contains("mk2");
            case 4 -> finished(has) >= 2;
            default -> nodes.stream().anyMatch(o -> o.column == n.column && o.row == n.row - 1 && has.contains(o.id));
        };
    }

    /** The other way was taken. */
    public boolean shut(List<String> has, Node n) { return n.side != 0 && nodes.stream().anyMatch(o -> o.column == n.column && o.row == 3 && o.side == -n.side && has.contains(o.id)); }

    private static SizedIngredient of(Item i, int n) { return new SizedIngredient(Ingredient.of(i), n); }

    /** As a bench recipe, because that knows how to count and pay. */
    public BenchRecipe cost(Node n) {
        List<SizedIngredient> c = new ArrayList<>(switch (n.row) {
            case 0 -> List.of(of(Items.REDSTONE, 8), of(Items.DIAMOND, 1));
            case 1 -> List.of(of(Items.REDSTONE, 6), of(Items.IRON_INGOT, 4));
            case 2 -> List.of(of(Items.REDSTONE, 10), of(Items.GOLD_INGOT, 4));
            case 3 -> List.of(of(Items.DIAMOND, 2), of(Items.QUARTZ, 8));
            default -> List.of(of(Items.DIAMOND, 4), of(Items.NETHERITE_INGOT, 1));
        });
        int extra = new int[]{4, 4, 6, 8, 16}[n.row];
        for (int i = 0; i < c.size(); i++) if (c.get(i).ingredient().test(material.getDefaultInstance())) { c.set(i, of(material, c.get(i).count() + extra)); extra = 0; }
        if (extra > 0) c.add(of(material, extra));
        return new BenchRecipe(c, ItemStack.EMPTY);
    }
}
