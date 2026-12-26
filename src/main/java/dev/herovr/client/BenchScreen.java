package dev.herovr.client;

import com.mojang.math.Axis;
import dev.herovr.bench.BenchMenu;
import dev.herovr.bench.BenchRecipe;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.ArrayList;
import java.util.List;

/** The Hero's Bench: make things on the left, recolor the one in the slot on the right. */
public class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    private static final int EDGE = 0xFF2B8FB0, PANEL = 0xFF0F1419, LINE = 0xFF2C3A46;
    private static final int GRID_X = 8, GRID_Y = 22, CELL = 20, COLS = 3, ROWS = 4, PARTS_X = 156, PARTS_Y = 22, PAL_X = 86, PAL_Y = 72, SW = 13;
    private int part, page;
    private float spin;

    public BenchScreen(BenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 250;
        imageHeight = 214;
        inventoryLabelX = 38;
        inventoryLabelY = 121;
    }

    private List<RecipeHolder<BenchRecipe>> recipes() { return BenchRecipe.all(minecraft.level); }
    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h; }

    private int recipeAt(double mx, double my) {
        int n = 0;
        for (int i : shown()) {
            if (in(mx, my, GRID_X + n % COLS * CELL, GRID_Y + n / COLS * CELL, 18, 18)) return i;
            n++;
        }
        return -1;
    }

    /** The recipes on each page, by their place in the whole list: single gadgets first, then the sets, one set a row. */
    private List<List<Integer>> pages() {
        List<List<Integer>> out = new ArrayList<>();
        var all = recipes();
        for (int i = 0; i < all.size(); i++) {
            boolean set = all.get(i).value().set() != null;
            boolean fresh = out.isEmpty() || out.get(out.size() - 1).size() == COLS * ROWS || set && all.get(i - 1).value().set() == null;
            if (fresh) out.add(new ArrayList<>());
            out.get(out.size() - 1).add(i);
        }
        return out;
    }

    private List<Integer> shown() {
        var p = pages();
        return p.isEmpty() ? List.of() : p.get(page = Math.clamp(page, 0, p.size() - 1));
    }

    private void turn(int by) {
        int n = pages().size();
        if (n > 1) page = Math.floorMod(page + by, n);
        minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.5f, 1.2f);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (!in(mx, my, 0, 18, 78, 100) || dy == 0) return super.mouseScrolled(mx, my, dx, dy);
        turn(dy > 0 ? -1 : 1);
        return true;
    }

    private int swatchAt(double mx, double my) {
        if (!in(mx, my, PAL_X, PAL_Y, SW * GearColors.COLUMNS, 11 * GearColors.ROWS)) return -1;
        return (int) ((my - topPos - PAL_Y) / 11) * GearColors.COLUMNS + (int) ((mx - leftPos - PAL_X) / SW);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        spin += partial;
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        int r = recipeAt(mx, my);
        if (r >= 0) {
            BenchRecipe recipe = recipes().get(r).value();
            List<Component> tip = new ArrayList<>();
            tip.add(recipe.result().getHoverName());
            if (recipe.set() != null) tip.add(Component.translatable("tooltip.herovr.set", recipe.set().label()).withStyle(ChatFormatting.GOLD));
            if (recipe.result().getItem() instanceof GearItem made) for (var a : made.abilities) tip.add(Component.literal("- ").append(a.displayName()).withStyle(ChatFormatting.AQUA));
            costs(recipe, tip);
            tip.add(Component.translatable(recipe.canMake(minecraft.player.getInventory()) ? "bench.herovr.click" : "bench.herovr.missing").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, tip, mx, my);
        }
        BenchRecipe up = BenchRecipe.upgrade(minecraft.level, menu.painting());
        if (up != null && overUpgrade(mx, my)) {
            List<Component> tip = new ArrayList<>(List.of(up.result().getHoverName(), Component.translatable("tooltip.herovr.upgraded").withStyle(ChatFormatting.GOLD), GearItem.perk(up.result().getItem()).withStyle(ChatFormatting.YELLOW)));
            costs(up, tip);
            tip.add(Component.translatable(up.canMake(minecraft.player.getInventory()) ? "bench.herovr.click_upgrade" : "bench.herovr.missing").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, tip, mx, my);
        }
    }

    private void costs(BenchRecipe recipe, List<Component> tip) {
        for (SizedIngredient s : recipe.cost()) {
            int have = BenchRecipe.count(minecraft.player.getInventory(), s);
            ItemStack[] kinds = s.getItems();
            Component name = kinds.length == 0 ? Component.literal("?") : kinds[(int) (spin / 25) % kinds.length].getHoverName();
            tip.add(Component.literal(Math.min(have, 999) + "/" + s.count() + " ").append(name).withStyle(have >= s.count() ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }

    private boolean overUpgrade(double mx, double my) { return in(mx, my, 136, 5, 56, 13); }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, EDGE);
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xF0181E26);
        g.fill(x + 78, y + 18, x + 79, y + 117, LINE);
        g.fill(x, y + 118, x + imageWidth, y + 119, LINE);
        // things to make
        var all = recipes();
        int n = 0;
        for (int i : shown()) {
            int cx = x + GRID_X + n % COLS * CELL, cy = y + GRID_Y + n / COLS * CELL;
            n++;
            boolean can = all.get(i).value().canMake(minecraft.player.getInventory()), hover = recipeAt(mx, my) == i;
            g.fill(cx, cy, cx + 18, cy + 18, hover ? EDGE : can ? 0xFF3E8A5A : LINE);
            g.fill(cx + 1, cy + 1, cx + 17, cy + 17, PANEL);
            g.renderItem(all.get(i).value().result(), cx + 1, cy + 1);
            if (!can) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0x90101418);
                g.pose().popPose();
            }
        }
        int pages = pages().size();
        for (int s = 0; s < 2 && pages > 1; s++) {
            int bx = s == 0 ? 8 : 54;
            g.fill(x + bx, y + 103, x + bx + 14, y + 115, in(mx, my, bx, 103, 14, 12) ? EDGE : LINE);
            g.drawCenteredString(font, s == 0 ? "<" : ">", x + bx + 7, y + 105, 0xFFD0DCE2);
        }
        if (pages > 1) g.drawCenteredString(font, (page + 1) + "/" + pages, x + 38, y + 105, 0xFF9FB0BA);
        boolean suits = in(mx, my, 196, 5, 46, 13);
        g.fill(x + 196, y + 5, x + 242, y + 18, suits ? EDGE : LINE);
        g.drawCenteredString(font, Component.translatable("bench.herovr.suits"), x + 219, y + 8, 0xFFD0DCE2);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, s.index == 0 ? EDGE : LINE);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, PANEL);
        }
        ItemStack stack = menu.painting();
        if (!(stack.getItem() instanceof GearItem)) {
            int ty = y + PAL_Y - 14;
            for (var line : font.split(Component.translatable("bench.herovr.put_in"), 150)) { g.drawString(font, line, x + PAL_X, ty, 0xFF8A97A0, false); ty += 10; }
            return;
        }
        BenchRecipe up = BenchRecipe.upgrade(minecraft.level, stack);
        boolean done = dev.herovr.gear.Upgrades.is(stack);
        if (up != null || done) {
            boolean can = up != null && up.canMake(minecraft.player.getInventory());
            if (!done) g.fill(x + 136, y + 5, x + 192, y + 18, overUpgrade(mx, my) ? EDGE : can ? 0xFFB8862E : LINE);
            g.drawCenteredString(font, Component.translatable(done ? "bench.herovr.upgraded" : "bench.herovr.upgrade"), x + 164, y + 8, done ? 0xFFFFD166 : can ? 0xFFFFF3D0 : 0xFF9FB0BA);
        }
        // the thing itself, turning
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + 131, y + 44, 150);
        GearItem gear = (GearItem) stack.getItem();
        float size = gear == dev.herovr.gear.ModContent.SHIELD.get() ? 38 : switch (gear.type) { case BACK -> 28; case WRIST -> 80; case HEAD, BELT -> 58; case TOME -> 66; case SUIT -> 34; };
        pose.scale(size, -size, size);
        pose.mulPose(Axis.XP.rotationDegrees(18));
        pose.mulPose(Axis.YP.rotationDegrees(spin * 1.6f));
        GearRender.draw(stack, pose, g.bufferSource(), LightTexture.FULL_BRIGHT);
        g.flush();
        pose.popPose();
        // its parts
        GearColors c = GearItem.colors(stack);
        for (int i = 0; i < GearColors.PARTS; i++) {
            int px = x + PARTS_X, py = y + PARTS_Y + i * 15;
            g.fill(px, py, px + 86, py + 13, i == part ? EDGE : in(mx, my, PARTS_X, PARTS_Y + i * 15, 86, 13) ? 0xFF3A5060 : LINE);
            g.fill(px + 1, py + 1, px + 85, py + 12, PANEL);
            g.fill(px + 2, py + 2, px + 11, py + 11, 0xFF000000 | c.get(i));
            g.drawString(font, partName(stack, i), px + 14, py + 3, i == part ? 0xFFFFFFFF : 0xFF9FB0BA, false);
        }
        int over = swatchAt(mx, my);
        for (int i = 0; i < GearColors.COLUMNS * GearColors.ROWS; i++) {
            int px = x + PAL_X + i % GearColors.COLUMNS * SW, py = y + PAL_Y + i / GearColors.COLUMNS * 11, col = GearColors.palette(i);
            if (i == over || col == c.get(part)) g.fill(px, py, px + SW, py + 11, 0xFFFFFFFF);
            g.fill(px + 1, py + 1, px + SW - 1, py + 10, 0xFF000000 | col);
        }
        boolean hover = in(mx, my, 86, 50, 28, 12);
        g.fill(x + 86, y + 50, x + 114, y + 62, hover ? EDGE : LINE);
        g.drawCenteredString(font, Component.translatable("bench.herovr.reset"), x + 100, y + 52, 0xFFD0DCE2);
    }

    /** "Webbing", "Lenses" and so on, if the language file names this item's parts. */
    private static Component partName(ItemStack stack, int i) {
        String kind = i == 0 ? "main" : i == 1 ? "trim" : "glow", key = "part.herovr." + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + "." + kind;
        return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key) : Component.translatable("part.herovr." + kind);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 7, 0xFFE6F2F7, false);
        g.drawString(font, Component.translatable("bench.herovr.colors"), 86, 7, 0xFFE6F2F7, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8A97A0, false);
    }

    private void press(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.1f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, 196, 5, 46, 13)) { press(BenchMenu.SUITS); return true; }
        BenchRecipe up = BenchRecipe.upgrade(minecraft.level, menu.painting());
        if (up != null && overUpgrade(mx, my)) { if (up.canMake(minecraft.player.getInventory())) press(BenchMenu.UPGRADE); return true; }
        for (int s = 0; s < 2; s++) if (in(mx, my, s == 0 ? 8 : 54, 103, 14, 12)) { turn(s == 0 ? -1 : 1); return true; }
        int r = recipeAt(mx, my);
        if (r >= 0) {
            if (recipes().get(r).value().canMake(minecraft.player.getInventory())) press(r);
            return true;
        }
        if (menu.painting().getItem() instanceof GearItem) {
            for (int i = 0; i < GearColors.PARTS; i++) if (in(mx, my, PARTS_X, PARTS_Y + i * 15, 86, 13)) { part = i; return true; }
            int s = swatchAt(mx, my);
            if (s >= 0) { press(BenchMenu.PAINT + part * 100 + s); return true; }
            if (in(mx, my, 86, 50, 28, 12)) { press(BenchMenu.RESET); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }
}
