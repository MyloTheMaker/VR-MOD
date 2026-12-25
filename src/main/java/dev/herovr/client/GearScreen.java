package dev.herovr.client;

import dev.herovr.gear.GearMenu;
import dev.herovr.gear.GearSlot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Where you put gear on. */
public class GearScreen extends AbstractContainerScreen<GearMenu> {
    public GearScreen(GearMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = 178;
        inventoryLabelY = 85;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        if (hoveredSlot != null && hoveredSlot.index < GearMenu.GEAR && !hoveredSlot.hasItem() && menu.getCarried().isEmpty())
            g.renderTooltip(font, GearSlot.values()[hoveredSlot.index].label(), mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, 0xFF2B8FB0);
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xF0181E26);
        g.fill(x, y + 82, x + imageWidth, y + 83, 0xFF2C3A46);
        boolean over = settings(mx, my);
        g.fill(x + 122, y + 4, x + 170, y + 17, over ? 0xFF2B8FB0 : 0xFF2C3A46);
        g.drawCenteredString(font, Component.translatable("setting.herovr.button"), x + 146, y + 7, 0xFFD0DCE2);
        // a figure to hang the slots on
        int cx = x + 88, c = 0xFF26323D;
        g.fill(cx - 7, y + 38, cx + 7, y + 58, c);
        g.hLine(x + 62, x + 114, y + 48, c);
        for (Slot s : menu.slots) {
            boolean gear = s.index < GearMenu.GEAR;
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, gear ? 0xFF2B8FB0 : 0xFF2C3A46);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF0F1419);
            if (gear && !s.hasItem()) {
                String letter = GearSlot.values()[s.index].label().getString().substring(0, 1);
                g.drawCenteredString(font, letter, x + s.x + 8, y + s.y + 4, 0xFF3D5261);
            }
        }
    }

    private boolean settings(double mx, double my) { return mx >= leftPos + 122 && mx < leftPos + 170 && my >= topPos + 4 && my < topPos + 17; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (settings(mx, my)) {
            onClose();
            minecraft.setScreen(new SettingsScreen(null));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xFFE6F2F7, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8A97A0, false);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (Keys.GEAR.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
