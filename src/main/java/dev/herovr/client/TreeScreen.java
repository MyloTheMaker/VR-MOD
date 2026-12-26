package dev.herovr.client;

import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.bench.BenchRecipe;
import dev.herovr.bench.TreeMenu;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Tree;
import dev.herovr.gear.Upgrades;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Upgrade trees: pick a gadget on the left, then what it gets better at. */
public class TreeScreen extends AbstractContainerScreen<TreeMenu> {
    private static final int EDGE = 0xFF2B8FB0, PANEL = 0xFF0F1419, LINE = 0xFF2C3A46, GOLD = 0xFFFFC440;
    private static final int LIST = 52, NODE = 20, ROWS = 8;
    private static final int[] Y = {24, 76, 103, 130, 170};
    private int which = -2, scroll;
    private float spin;

    public TreeScreen(TreeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 316;
        imageHeight = 206;
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h; }
    private List<String> has() { return Upgrades.has(menu.get(which)); }

    private int wide(Tree t) { return (imageWidth - LIST - 8) / t.columns.size(); }

    private int nodeX(Tree t, Tree.Node n) {
        if (n.row() == 0 || n.row() == 4) return LIST + (imageWidth - LIST) / 2 - NODE / 2;
        return LIST + 4 + wide(t) * n.column() + wide(t) / 2 - NODE / 2 + n.side() * 11;
    }

    private Tree tree() {
        var all = menu.all();
        if (which == -2 && menu.first() != -1 && all.contains(menu.first())) which = menu.first();
        if (!all.contains(which)) which = all.isEmpty() ? -2 : all.getFirst();
        return Tree.of(menu.get(which).getItem());
    }

    private Tree.Node nodeAt(Tree t, double mx, double my) {
        for (Tree.Node n : t.nodes) if (in(mx, my, nodeX(t, n), Y[n.row()], NODE, NODE)) return n;
        return null;
    }

    private int listAt(double mx, double my) {
        var all = menu.all();
        for (int i = 0; i < ROWS * 2 && i + scroll * 2 < all.size(); i++) if (in(mx, my, 6 + i % 2 * 20, 24 + i / 2 * 20, 18, 18)) return all.get(i + scroll * 2);
        return -1;
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) { g.drawString(font, title, 8, 8, 0xFFE6F2F7, false); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        spin += partial;
        super.render(g, mx, my, partial);
        int item = listAt(mx, my);
        if (item != -1) { g.renderTooltip(font, menu.get(item), mx, my); return; }
        Tree t = tree();
        if (t == null) return;
        for (int c = 0; c < t.columns.size(); c++) if (in(mx, my, LIST + 4 + wide(t) * c + wide(t) / 2 - 9, 54, 18, 18)) {
            var a = t.columns.get(c);
            boolean sig = c == t.columns.size() - 2;
            g.renderComponentTooltip(font, a != null ? List.of(a.displayName()) : List.of(Component.translatable(sig ? "tree.herovr.sig" : "tree.herovr.fit"), Component.translatable(sig ? "tree.herovr.sig.desc" : "tree.herovr.fit.desc").withStyle(ChatFormatting.GRAY)), mx, my);
        }
        if (in(mx, my, 6, 188, 40, 12) && !has().isEmpty()) g.renderTooltip(font, Component.translatable("tree.herovr.reset.desc"), mx, my);
        Tree.Node n = nodeAt(t, mx, my);
        if (n == null) return;
        List<Component> tip = new ArrayList<>();
        tip.add(n.label().copy().withStyle(ChatFormatting.GOLD));
        for (var l : font.getSplitter().splitLines(n.says(t.item), 190, net.minecraft.network.chat.Style.EMPTY)) tip.add(Component.literal(l.getString()));
        if (has().contains(n.id())) tip.add(Component.translatable("tree.herovr.done").withStyle(ChatFormatting.GREEN));
        else if (t.shut(has(), n)) tip.add(Component.translatable("tree.herovr.shut").withStyle(ChatFormatting.RED));
        else {
            BenchRecipe cost = t.cost(n);
            BenchScreen.costs(cost, tip, spin);
            tip.add(Component.translatable(!t.open(has(), n) ? n.row() == 4 ? "tree.herovr.two" : "tree.herovr.first" : cost.canMake(minecraft.player.getInventory()) ? "tree.herovr.click" : "bench.herovr.missing").withStyle(ChatFormatting.GRAY));
            if (n.side() != 0) tip.add(Component.translatable("tree.herovr.either").withStyle(ChatFormatting.YELLOW));
        }
        g.renderComponentTooltip(font, tip, mx, my);
    }

    private void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int x = leftPos, y = topPos, mid = (y0 + y1) / 2;
        g.fill(x + x0, y + y0, x + x0 + 1, y + mid + 1, color);
        g.fill(x + Math.min(x0, x1), y + mid, x + Math.max(x0, x1) + 1, y + mid + 1, color);
        g.fill(x + x1, y + mid, x + x1 + 1, y + y1, color);
    }

    private static ResourceLocation icon(String name) { return HeroVR.id("textures/upgrade/" + name + ".png"); }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, EDGE);
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xF0181E26);
        g.fill(x + LIST - 3, y + 20, x + LIST - 2, y + imageHeight - 6, LINE);
        button(g, mx, my, 266, 5, 44, "tree.herovr.bench", true);
        Tree t = tree();
        var all = menu.all();
        for (int i = 0; i < ROWS * 2 && i + scroll * 2 < all.size(); i++) {
            int w = all.get(i + scroll * 2), cx = x + 6 + i % 2 * 20, cy = y + 24 + i / 2 * 20;
            g.fill(cx, cy, cx + 18, cy + 18, w == which ? GOLD : listAt(mx, my) == w ? EDGE : w < TreeMenu.CARRIED ? 0xFF3E6A7A : LINE);
            g.fill(cx + 1, cy + 1, cx + 17, cy + 17, PANEL);
            g.renderItem(menu.get(w), cx + 1, cy + 1);
        }
        if (t == null) {
            int ty = y + 80;
            for (var l : font.split(Component.translatable("tree.herovr.nothing"), 230)) { g.drawString(font, l, x + LIST + 14, ty, 0xFF8A97A0, false); ty += 10; }
            return;
        }
        ItemStack stack = menu.get(which);
        List<String> has = has();
        g.drawCenteredString(font, stack.getHoverName(), x + LIST + (imageWidth - LIST) / 2 - 30, y + 8, 0xFFE6F2F7);
        button(g, mx, my, 6, 188, 40, "tree.herovr.reset", !has.isEmpty());
        // it, turning, on either side of its first step
        for (int s = -1; s <= 1; s += 2) {
            if (((GearItem) stack.getItem()).type == GearSlot.Type.SUIT) {
                g.pose().pushPose();
                g.pose().translate(x + LIST + (imageWidth - LIST) / 2f + s * 60 - 16, y + 20, 100);
                g.pose().scale(2, 2, 1);
                g.renderItem(stack, 0, 0);
                g.pose().popPose();
                continue;
            }
            var pose = g.pose();
            pose.pushPose();
            pose.translate(x + LIST + (imageWidth - LIST) / 2f + s * 60, y + (((GearItem) stack.getItem()).type == GearSlot.Type.BACK ? 26 : 36), 150);
            float size = stack.is(dev.herovr.gear.ModContent.SHIELD.get()) ? 30 : ((GearItem) stack.getItem()).type == GearSlot.Type.BACK ? 24 : 46;
            pose.scale(size, -size, size);
            pose.mulPose(Axis.XP.rotationDegrees(16));
            pose.mulPose(Axis.YP.rotationDegrees(spin * 1.4f * s + (s < 0 ? 180 : 0)));
            GearRender.draw(stack, pose, g.bufferSource(), LightTexture.FULL_BRIGHT);
            g.flush();
            pose.popPose();
        }
        // the branches
        int w = wide(t), center = LIST + (imageWidth - LIST) / 2;
        for (int c = 0; c < t.columns.size(); c++) {
            int cx = LIST + 4 + w * c + w / 2;
            line(g, center, Y[0] + NODE, cx, 54, has.contains("mk2") ? GOLD : LINE);
            var a = t.columns.get(c);
            g.fill(x + cx - 9, y + 54, x + cx + 9, y + 72, LINE);
            g.fill(x + cx - 8, y + 55, x + cx + 8, y + 71, PANEL);
            g.blit(a != null ? a.icon() : icon(c == t.columns.size() - 2 ? "sig" : "fit"), x + cx - 7, y + 56, 14, 14, 0, 0, 32, 32, 32, 32);
        }
        for (int pass = 0; pass < 2; pass++) for (Tree.Node n : t.nodes) // the lit ones on top
            if (n.row() == 3 && has.contains(n.id()) == (pass == 1)) line(g, nodeX(t, n) + NODE / 2, Y[3] + NODE, center, Y[4], pass == 1 ? GOLD : 0xFF202A33);
        for (Tree.Node n : t.nodes) {
            int nx = nodeX(t, n) + NODE / 2;
            boolean lit = has.contains(n.id());
            if (n.row() == 1) line(g, nx, 72, nx, Y[1], lit ? GOLD : LINE);
            if (n.row() == 2 || n.row() == 3) line(g, LIST + 4 + w * n.column() + w / 2, Y[n.row() - 1] + NODE, nx, Y[n.row()], lit ? GOLD : LINE);
        }
        Tree.Node over = nodeAt(t, mx, my);
        for (Tree.Node n : t.nodes) {
            int nx = x + nodeX(t, n), ny = y + Y[n.row()];
            boolean lit = has.contains(n.id()), open = t.open(has, n), can = open && t.cost(n).canMake(minecraft.player.getInventory());
            float pulse = 0.6f + 0.4f * net.minecraft.util.Mth.sin(spin * 0.2f);
            g.fill(nx, ny, nx + NODE, ny + NODE, lit ? GOLD : n == over ? EDGE : can ? 0xFF000000 | (int) (0x5A * pulse) << 16 | (int) (0xD0 * pulse) << 8 | (int) (0x7A * pulse) : open ? 0xFF6A8290 : LINE);
            g.fill(nx + 1, ny + 1, nx + NODE - 1, ny + NODE - 1, lit ? 0xFF3A3018 : PANEL);
            g.blit(icon(n.icon()), nx + 2, ny + 2, 16, 16, 0, 0, 32, 32, 32, 32);
            if (!lit && !open) g.fill(nx + 1, ny + 1, nx + NODE - 1, ny + NODE - 1, t.shut(has, n) ? 0xD0101418 : 0x90101418);
        }
    }

    private void button(GuiGraphics g, int mx, int my, int bx, int by, int w, String text, boolean on) {
        g.fill(leftPos + bx, topPos + by, leftPos + bx + w, topPos + by + 13, on && in(mx, my, bx, by, w, 13) ? EDGE : LINE);
        g.drawCenteredString(font, Component.translatable(text), leftPos + bx + w / 2, topPos + by + 3, on ? 0xFFD0DCE2 : 0xFF55636E);
    }

    private void press(int step) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, Math.max(0, which) * TreeMenu.STEP + step);
        minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.1f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, 266, 5, 44, 13)) { press(TreeMenu.BENCH); return true; }
        int item = listAt(mx, my);
        if (item != -1) { which = item; minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.2f, 1.3f); return true; }
        Tree t = tree();
        if (t == null) return true;
        if (in(mx, my, 6, 188, 40, 13) && !has().isEmpty()) { press(TreeMenu.RESET); return true; }
        Tree.Node n = nodeAt(t, mx, my);
        if (n != null && t.open(has(), n) && t.cost(n).canMake(minecraft.player.getInventory())) press(t.nodes.indexOf(n));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int most = Math.max(0, (menu.all().size() + 1) / 2 - ROWS);
        scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, most);
        return true;
    }
}
