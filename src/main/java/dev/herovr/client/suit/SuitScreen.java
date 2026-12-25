package dev.herovr.client.suit;

import dev.herovr.net.Net;
import dev.herovr.suit.SuitData;
import dev.herovr.suit.SuitItem;
import dev.herovr.suit.SuitMenu;
import dev.herovr.suit.SuitSkins;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The Suits page: what's merged on the left, you wearing it in the middle, its name and skin on the right. */
public class SuitScreen extends AbstractContainerScreen<SuitMenu> {
    private static final int EDGE = 0xFF2B8FB0, PANEL = 0xFF0F1419, LINE = 0xFF2C3A46, TEXT = 0xFFD0DCE2, DIM = 0xFF8A97A0;
    private static final int LIST_X = 156, LIST_Y = 60, LIST_W = 114, ROWS = 5, ROW = 11;

    private record Look(Component name, String skin, Path file) {}

    private EditBox name, account;
    private List<Look> looks = List.of();
    private int scroll, sendIn = -1;
    private boolean hadSuit;
    private Component note = Component.empty();

    public SuitScreen(SuitMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 278;
        imageHeight = 224;
        inventoryLabelX = 58;
        inventoryLabelY = 131;
    }

    @Override
    protected void init() {
        super.init();
        name = new EditBox(font, leftPos + LIST_X + 3, topPos + 28, LIST_W - 6, 12, Component.translatable("suit.herovr.name"));
        name.setMaxLength(SuitSkins.MAX_NAME);
        name.setBordered(false);
        name.setHint(Component.translatable("suit.herovr.name_hint").withColor(0x5A6872));
        name.setResponder(s -> { if (hadSuit) sendIn = 12; });
        account = new EditBox(font, leftPos + LIST_X + 3, topPos + 121, LIST_W - 28, 12, Component.translatable("suit.herovr.account"));
        account.setMaxLength(16);
        account.setBordered(false);
        account.setHint(Component.translatable("suit.herovr.account").withColor(0x5A6872));
        addRenderableWidget(name);
        addRenderableWidget(account);
        hadSuit = false;
        SkinFiles.forget();
        refresh();
    }

    private void refresh() {
        List<Look> l = new ArrayList<>();
        l.add(new Look(Component.translatable("suit.herovr.own_skin"), "", null));
        for (String s : SuitSkins.BUILT_IN) l.add(new Look(Component.translatable("skin.herovr." + s), "herovr:" + s, null));
        for (Path f : SkinFiles.list()) l.add(new Look(Component.literal(SkinFiles.name(f)), null, f));
        looks = l;
        scroll = Mth.clamp(scroll, 0, Math.max(0, looks.size() - ROWS));
    }

    private boolean has() { return menu.suit().getItem() instanceof SuitItem; }
    private SuitData data() { return SuitItem.data(menu.suit()); }

    private void send(String skin, boolean gear) {
        sendIn = -1;
        if (has()) PacketDistributor.sendToServer(new Net.EditSuit(name.getValue(), skin, gear));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (has() != hadSuit) {
            boolean now = has();
            hadSuit = false; // filling in the box isn't typing
            name.setValue(now ? data().name() : "");
            account.setValue(now && data().skin().startsWith("player:") ? data().skin().substring(7) : "");
            name.setEditable(now);
            account.setEditable(now);
            hadSuit = now;
            sendIn = -1;
        }
        if (sendIn > 0 && --sendIn == 0) send(data().skin(), data().showGear());
    }

    @Override
    public void removed() {
        if (sendIn > 0) send(data().skin(), data().showGear());
        super.removed();
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h; }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, String key, boolean on) {
        boolean hover = on && in(mx, my, x, y, w, 13);
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + 13, hover ? EDGE : LINE);
        g.drawCenteredString(font, Component.translatable(key), leftPos + x + w / 2, topPos + y + 3, on ? TEXT : 0xFF5A6872);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        if (hoveredSlot != null && hoveredSlot.index <= SuitMenu.PIECES && !hoveredSlot.hasItem() && menu.getCarried().isEmpty())
            g.renderTooltip(font, hoveredSlot.index == 0 ? Component.translatable("slot.herovr.suit") : SuitMenu.slot(hoveredSlot.index).label(), mx, my);
        else if (in(mx, my, 8, 104, 138, 13) && has()) g.renderTooltip(font, font.split(Component.translatable("suit.herovr.merge.tip"), 150), mx, my);
        else if (in(mx, my, 224, 5, 46, 13)) g.renderTooltip(font, font.split(Component.translatable("suit.herovr.folder.tip"), 150), mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, EDGE);
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xF0181E26);
        g.fill(x + 150, y + 20, x + 151, y + 120, LINE);
        for (Slot s : menu.slots) {
            boolean own = s.index <= SuitMenu.PIECES;
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, s.index == 0 || own && has() ? EDGE : LINE);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, PANEL);
            if (own && !s.hasItem()) {
                Component label = s.index == 0 ? Component.translatable("slot.herovr.suit") : SuitMenu.slot(s.index).label();
                g.drawCenteredString(font, label.getString().substring(0, 1), x + s.x + 8, y + s.y + 4, 0xFF3D5261);
            }
        }
        g.fill(x + 61, y + 20, x + 124, y + 100, LINE);
        g.fill(x + 62, y + 21, x + 123, y + 99, PANEL);
        ItemStack suit = menu.suit();
        SuitLooks.preview = has() ? suit : null;
        try {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 62, y + 21, x + 123, y + 99, 33, 0.0625f, mx, my, minecraft.player);
        } finally {
            SuitLooks.preview = null;
        }
        button(g, mx, my, 8, 104, 138, "suit.herovr.merge", has());
        button(g, mx, my, 174, 5, 46, "suit.herovr.bench", true);
        button(g, mx, my, 224, 5, 46, "suit.herovr.folder", true);
        // name
        g.fill(x + LIST_X, y + 26, x + LIST_X + LIST_W, y + 39, name.isFocused() ? EDGE : LINE);
        g.fill(x + LIST_X + 1, y + 27, x + LIST_X + LIST_W - 1, y + 38, PANEL);
        // shown or hidden gear
        boolean show = !has() || data().showGear();
        g.fill(x + LIST_X, y + 43, x + LIST_X + 9, y + 52, in(mx, my, LIST_X, 43, LIST_W, 9) ? EDGE : LINE);
        g.fill(x + LIST_X + 1, y + 44, x + LIST_X + 8, y + 51, PANEL);
        if (show) g.fill(x + LIST_X + 2, y + 45, x + LIST_X + 7, y + 50, 0xFF7FE9FF);
        g.drawString(font, Component.translatable("suit.herovr.show_gear"), x + LIST_X + 13, y + 44, has() ? TEXT : 0xFF5A6872, false);
        // skins
        g.fill(x + LIST_X, y + LIST_Y - 1, x + LIST_X + LIST_W, y + LIST_Y + ROWS * ROW + 1, LINE);
        String now = has() ? data().skin() : null;
        for (int i = 0; i < ROWS; i++) {
            int n = i + scroll, ry = y + LIST_Y + i * ROW;
            Look l = n < looks.size() ? looks.get(n) : null;
            boolean mine = l != null && now != null && (l.file != null ? SkinFiles.is(l.file, now) : l.skin.equals(now)), hover = l != null && has() && in(mx, my, LIST_X + 1, LIST_Y + i * ROW, LIST_W - 2, ROW);
            g.fill(x + LIST_X + 1, ry, x + LIST_X + LIST_W - 1, ry + ROW, mine ? 0xFF23586C : hover ? 0xFF24323D : PANEL);
            if (l != null) g.drawString(font, font.plainSubstrByWidth((n == 0 && menu.suit().getItem() instanceof dev.herovr.suit.MechItem ? Component.translatable("suit.herovr.own_plating") : l.name).getString(), LIST_W - 12), x + LIST_X + 4, ry + 2, !has() ? 0xFF5A6872 : l.file != null ? 0xFFFFC46B : TEXT, false);
        }
        if (looks.size() > ROWS) {
            int h = ROWS * ROW, bar = Math.max(6, h * ROWS / looks.size()), at = (h - bar) * scroll / (looks.size() - ROWS);
            g.fill(x + LIST_X + LIST_W - 4, y + LIST_Y + at, x + LIST_X + LIST_W - 1, y + LIST_Y + at + bar, EDGE);
        }
        // someone's skin
        g.fill(x + LIST_X, y + 119, x + LIST_X + LIST_W - 22, y + 132, account.isFocused() ? EDGE : LINE);
        g.fill(x + LIST_X + 1, y + 120, x + LIST_X + LIST_W - 23, y + 131, PANEL);
        button(g, mx, my, LIST_X + LIST_W - 20, 119, 20, "suit.herovr.use", has());
        if (!note.getString().isEmpty()) g.drawCenteredString(font, note, x + imageWidth / 2, y + imageHeight + 6, 0xFFFFC46B);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 7, 0xFFE6F2F7, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DIM, false);
    }

    private void click() { minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.1f); }
    private void press(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); click(); }

    private void pick(Look l) {
        note = Component.empty();
        if (l.file == null) send(l.skin, data().showGear());
        else {
            if (sendIn > 0) send(data().skin(), data().showGear());
            String wrong = SkinFiles.send(l.file);
            if (wrong != null) note = Component.translatable(wrong);
        }
        click();
    }

    private void useAccount() {
        String s = account.getValue().strip();
        if (!s.matches("[A-Za-z0-9_]{1,16}") || !has()) return;
        note = Component.empty();
        send("player:" + s, data().showGear());
        click();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, 174, 5, 46, 13)) { press(SuitMenu.BENCH); return true; }
        if (in(mx, my, 224, 5, 46, 13)) { Util.getPlatform().openPath(SkinFiles.folder()); click(); return true; }
        if (has()) {
            if (in(mx, my, 8, 104, 138, 13)) { press(SuitMenu.MERGE_WORN); return true; }
            if (in(mx, my, LIST_X, 43, LIST_W, 9)) { send(data().skin(), !data().showGear()); click(); return true; }
            if (in(mx, my, LIST_X + LIST_W - 20, 119, 20, 13)) { useAccount(); return true; }
            if (in(mx, my, LIST_X + 1, LIST_Y, LIST_W - 2, ROWS * ROW)) {
                int n = (int) ((my - topPos - LIST_Y) / ROW) + scroll;
                if (n < looks.size()) pick(looks.get(n));
                return true;
            }
        }
        if (!name.isMouseOver(mx, my)) name.setFocused(false);
        if (!account.isMouseOver(mx, my)) account.setFocused(false);
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (!in(mx, my, LIST_X, LIST_Y, LIST_W, ROWS * ROW)) return super.mouseScrolled(mx, my, dx, dy);
        refresh(); // you may have put files in meanwhile
        scroll = Mth.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, looks.size() - ROWS));
        return true;
    }

    /** Drop skin files right onto the window. */
    @Override
    public void onFilesDrop(List<Path> files) {
        int n = SkinFiles.add(files);
        SkinFiles.forget();
        refresh();
        note = Component.translatable(n > 0 ? "suit.herovr.dropped" : "suit.herovr.unreadable", n);
        if (n == 0) return;
        for (int i = 0; i < looks.size(); i++) {
            Look l = looks.get(i);
            if (l.file == null || !SkinFiles.name(l.file).equals(SkinFiles.name(files.get(0)))) continue;
            scroll = Mth.clamp(i - 2, 0, Math.max(0, looks.size() - ROWS));
            if (has()) pick(l);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        for (EditBox b : new EditBox[]{name, account}) {
            if (!b.isFocused()) continue;
            if (key == GLFW.GLFW_KEY_ESCAPE) break;
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (b == account) useAccount(); else send(data().skin(), data().showGear());
                b.setFocused(false);
                return true;
            }
            b.keyPressed(key, scan, mods);
            return true; // letters are letters here, not "close the screen"
        }
        return super.keyPressed(key, scan, mods);
    }
}
