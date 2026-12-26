package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.network.ClientCatalogCache;
import com.leclowndu93150.loottickets.network.TicketPrinterActionPayload;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class TicketPrinterScreen extends AbstractContainerScreen<TicketPrinterMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    private static final int PANEL_W = 136;
    private static final int VISIBLE_ROWS = 6;
    private static final int ROW_W = 116;
    private static final int ROW_H = 20;
    private static final int LIST_X = 6;
    private static final int LIST_Y = 34;
    private static final int SCROLL_X = 124;
    private static final int SCROLL_W = 6;
    private static final int LIST_H = VISIBLE_ROWS * ROW_H;

    private static final int CLEAR_BTN_X = 132;
    private static final int CLEAR_BTN_Y = 58;
    private static final int CLEAR_BTN_W = 36;
    private static final int CLEAR_BTN_H = 13;

    private int filterMode = 0; // 0 = All, 1 = Chests, 2 = Mobs, 3 = Spawners
    private int scrollOffset = 0;
    private boolean draggingScroll = false;
    private final ItemStack gelatinGhost = new ItemStack(ModItems.GLIMMERING_GELATIN.get());

    public TicketPrinterScreen(TicketPrinterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
        this.inventoryLabelY = 73;
    }

    private int getPanelLeft() {
        return this.leftPos - PANEL_W + 2;
    }

    private int getPanelTop() {
        return this.topPos;
    }

    public List<Rect2i> getExtraGuiAreas() {
        return List.of(new Rect2i(getPanelLeft(), getPanelTop(), PANEL_W, this.imageHeight));
    }

    private List<CatalogKey> getVisibleBlueprints() {
        List<CatalogKey> all = ClientCatalogCache.getUnlockedBlueprints();
        if (filterMode == 0) {
            return all;
        }
        CatalogKey.Kind target = switch (filterMode) {
            case 1 -> CatalogKey.Kind.CHEST;
            case 2 -> CatalogKey.Kind.MOB;
            default -> CatalogKey.Kind.SPAWNER;
        };
        List<CatalogKey> filtered = new ArrayList<>();
        for (CatalogKey key : all) {
            if (key.kind() == target) {
                filtered.add(key);
            }
        }
        return filtered;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        if (!renderBlueprintTooltips(guiGraphics, mouseX, mouseY)) {
            this.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        renderBlueprintPanel(guiGraphics, mouseX, mouseY);
        renderMainPanel(guiGraphics, mouseX, mouseY);
    }

    private void renderMainPanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Bottom player inventory section
        guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos + 70, 0, 126, this.imageWidth, 96);

        // Top printer workspace
        int topH = 74;
        drawVanillaPanel(guiGraphics, this.leftPos, this.topPos, this.imageWidth, topH, false);
        guiGraphics.fill(this.leftPos + 3, this.topPos + topH - 3, this.leftPos + this.imageWidth - 3, this.topPos + topH + 2, 0xFFC6C6C6);

        // Gelatin input slot
        int inX = this.leftPos + TicketPrinterMenu.INPUT_SLOT_X - 1;
        int inY = this.topPos + TicketPrinterMenu.INPUT_SLOT_Y - 1;
        drawSlotBox(guiGraphics, inX, inY, 18, 18);
        if (menu.getInputStack().isEmpty()) {
            guiGraphics.renderFakeItem(gelatinGhost, inX + 1, inY + 1);
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 220.0F);
            guiGraphics.fill(inX + 1, inY + 1, inX + 17, inY + 17, 0x998B8B8B);
            guiGraphics.pose().popPose();
        }

        // Output slot
        int outX = this.leftPos + TicketPrinterMenu.OUTPUT_SLOT_X - 5;
        int outY = this.topPos + TicketPrinterMenu.OUTPUT_SLOT_Y - 5;
        drawSlotBox(guiGraphics, outX, outY, 26, 26);

        // Progress arrow
        int arrowX = this.leftPos + 72;
        int arrowY = this.topPos + 39;
        int arrowW = 34;
        guiGraphics.fill(arrowX, arrowY, arrowX + arrowW, arrowY + 10, 0xFF555555);
        guiGraphics.fill(arrowX + 1, arrowY + 1, arrowX + arrowW - 1, arrowY + 9, 0xFF808080);

        int progress = menu.getPrintProgress();
        int duration = menu.getPrintDuration();
        if (progress > 0 && duration > 0) {
            int filled = Math.min(arrowW - 2, (progress * (arrowW - 2)) / duration);
            guiGraphics.fill(arrowX + 1, arrowY + 1, arrowX + 1 + filled, arrowY + 9, 0xFFAA44EE);
        }

        // Programmed blueprint badge above the progress bar
        CatalogKey selected = menu.getSelectedBlueprint();
        if (selected != null) {
            guiGraphics.renderFakeItem(selected.createTicketStack(1), this.leftPos + 81, this.topPos + 19);
            String costTxt = ClientCatalogCache.getPrinterGelatinCost() + "x Gelatin";
            guiGraphics.drawString(this.font, costTxt, this.leftPos + 10, this.topPos + 59, 0x6A2A88, false);

            // Clear button
            int cx = this.leftPos + CLEAR_BTN_X;
            int cy = this.topPos + CLEAR_BTN_Y;
            boolean hovered = isInside(mouseX, mouseY, cx, cy, CLEAR_BTN_W, CLEAR_BTN_H);
            guiGraphics.fill(cx, cy, cx + CLEAR_BTN_W, cy + CLEAR_BTN_H, 0xFF373737);
            guiGraphics.fill(cx + 1, cy + 1, cx + CLEAR_BTN_W - 1, cy + CLEAR_BTN_H - 1, hovered ? 0xFFAA5555 : 0xFF884444);
            String clr = Component.translatable("gui.loottickets.printer.clear").getString();
            guiGraphics.drawString(this.font, clr, cx + (CLEAR_BTN_W - this.font.width(clr)) / 2, cy + 3, 0xFFFFFF, true);
        } else {
            Component hint = Component.translatable("gui.loottickets.printer.select_hint");
            int hw = this.font.width(hint);
            guiGraphics.drawString(this.font, hint, this.leftPos + (this.imageWidth - hw) / 2, this.topPos + 59, 0x5A5A5A, false);
        }
    }

    private void renderBlueprintPanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int pl = getPanelLeft();
        int pt = getPanelTop();
        drawVanillaPanel(guiGraphics, pl, pt, PANEL_W, this.imageHeight, true);

        guiGraphics.drawString(
            this.font,
            Component.translatable("gui.loottickets.printer.blueprints_header"),
            pl + 7, pt + 6, 0x404040, false
        );

        // Mini category filter buttons
        String[] labels = new String[]{"All", "Ch", "Mb", "Sp"};
        int[] widths = new int[]{24, 28, 28, 28};
        int fx = pl + 6;
        int fy = pt + 17;
        for (int i = 0; i < labels.length; i++) {
            boolean active = filterMode == i;
            boolean hovered = isInside(mouseX, mouseY, fx, fy, widths[i], 13);
            int bg = active ? 0xFF567896 : (hovered ? 0xFFA2A2A2 : 0xFF808080);
            guiGraphics.fill(fx, fy, fx + widths[i], fy + 13, 0xFF373737);
            guiGraphics.fill(fx + 1, fy + 1, fx + widths[i] - 1, fy + 12, bg);
            guiGraphics.drawString(this.font, labels[i], fx + (widths[i] - this.font.width(labels[i])) / 2, fy + 3, 0xFFFFFF, true);
            fx += widths[i] + 2;
        }

        int lx = pl + LIST_X;
        int ly = pt + LIST_Y;
        guiGraphics.fill(lx - 1, ly - 1, lx + ROW_W + 1, ly + LIST_H + 1, 0xFF373737);
        guiGraphics.fill(lx, ly, lx + ROW_W, ly + LIST_H, 0xFF5A5A5A);

        List<CatalogKey> blueprints = getVisibleBlueprints();
        int maxScroll = Math.max(0, blueprints.size() - VISIBLE_ROWS);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);

        CatalogKey selected = menu.getSelectedBlueprint();

        if (blueprints.isEmpty()) {
            Component empty = Component.translatable("gui.loottickets.printer.no_blueprints");
            List<FormattedCharSequence> lines = this.font.split(empty, ROW_W - 8);
            int ty = ly + 36;
            for (var line : lines) {
                guiGraphics.drawString(this.font, line, lx + (ROW_W - this.font.width(line)) / 2, ty, 0xCCCCCC, true);
                ty += 10;
            }
        } else {
            for (int r = 0; r < VISIBLE_ROWS; r++) {
                int idx = r + scrollOffset;
                if (idx >= blueprints.size()) break;

                CatalogKey key = blueprints.get(idx);
                boolean isSelected = key.equals(selected);
                boolean allowed = key.isDuplicatable();
                int rx = lx;
                int ry = ly + r * ROW_H;
                boolean hovered = isInside(mouseX, mouseY, rx, ry, ROW_W, ROW_H);

                int bg = isSelected ? 0xFF5A8A5A
                    : (!allowed ? 0xFF6B4848 : (hovered ? 0xFF9EA8B8 : 0xFF828282));
                int topBorder = isSelected ? 0xFFFFFF80 : 0xFFB8B8B8;
                int botBorder = 0xFF444444;

                guiGraphics.fill(rx, ry, rx + ROW_W, ry + ROW_H, bg);
                guiGraphics.fill(rx, ry, rx + ROW_W, ry + 1, topBorder);
                guiGraphics.fill(rx, ry, rx + 1, ry + ROW_H, topBorder);
                guiGraphics.fill(rx, ry + ROW_H - 1, rx + ROW_W, ry + ROW_H, botBorder);
                guiGraphics.fill(rx + ROW_W - 1, ry, rx + ROW_W, ry + ROW_H, botBorder);

                guiGraphics.renderFakeItem(key.createTicketStack(1), rx + 2, ry + 2);

                String name = key.getDisplayName();
                int maxW = ROW_W - 23;
                if (this.font.width(name) > maxW) {
                    name = this.font.plainSubstrByWidth(name, maxW - 5) + "..";
                }
                int txtColor = !allowed ? 0xFFFF9999 : (isSelected ? 0xFFFFFFCC : 0xFFFFFFFF);
                guiGraphics.drawString(this.font, name, rx + 20, ry + 6, txtColor, true);
            }
        }

        // Scrollbar
        int sx = pl + SCROLL_X;
        guiGraphics.fill(sx, ly, sx + SCROLL_W, ly + LIST_H, 0xFF2B2B2B);
        if (maxScroll > 0) {
            int thumbH = Math.max(14, LIST_H * VISIBLE_ROWS / blueprints.size());
            int thumbY = ly + (int) ((LIST_H - thumbH) * ((float) scrollOffset / maxScroll));
            guiGraphics.fill(sx + 1, thumbY, sx + SCROLL_W - 1, thumbY + thumbH, 0xFFA8A8A8);
        } else {
            guiGraphics.fill(sx + 1, ly + 1, sx + SCROLL_W - 1, ly + LIST_H - 1, 0xFF555555);
        }
    }

    private boolean renderBlueprintTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int pl = getPanelLeft();
        int pt = getPanelTop();
        int lx = pl + LIST_X;
        int ly = pt + LIST_Y;

        if (isInside(mouseX, mouseY, lx, ly, ROW_W, LIST_H)) {
            int row = (mouseY - ly) / ROW_H;
            List<CatalogKey> blueprints = getVisibleBlueprints();
            int idx = row + scrollOffset;
            if (row >= 0 && row < VISIBLE_ROWS && idx >= 0 && idx < blueprints.size()) {
                CatalogKey key = blueprints.get(idx);
                List<Component> tip = new ArrayList<>();
                tip.add(Component.literal(key.getDisplayName()).withStyle(ChatFormatting.GOLD));
                if (!key.isDuplicatable()) {
                    tip.add(Component.translatable("gui.loottickets.printer.blacklisted").withStyle(ChatFormatting.RED));
                } else {
                    tip.add(Component.translatable("gui.loottickets.printer.click_select").withStyle(ChatFormatting.AQUA));
                }
                tip.add(Component.literal(key.id().toString()).withStyle(ChatFormatting.DARK_GRAY));
                guiGraphics.renderTooltip(this.font, tip, Optional.empty(), mouseX, mouseY);
                return true;
            }
        }

        CatalogKey selected = menu.getSelectedBlueprint();
        if (selected != null && isInside(mouseX, mouseY, this.leftPos + 80, this.topPos + 18, 18, 18)) {
            guiGraphics.renderTooltip(this.font, List.of(
                Component.translatable("gui.loottickets.printer.programmed").withStyle(ChatFormatting.GRAY),
                Component.literal(selected.getDisplayName()).withStyle(ChatFormatting.GOLD)
            ), Optional.empty(), mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int pl = getPanelLeft();
            int pt = getPanelTop();

            // Category filters
            int[] widths = new int[]{24, 28, 28, 28};
            int fx = pl + 6;
            int fy = pt + 17;
            for (int i = 0; i < widths.length; i++) {
                if (isInside(mouseX, mouseY, fx, fy, widths[i], 13)) {
                    filterMode = i;
                    scrollOffset = 0;
                    playClick();
                    return true;
                }
                fx += widths[i] + 2;
            }

            // Blueprint list click
            int lx = pl + LIST_X;
            int ly = pt + LIST_Y;
            if (isInside(mouseX, mouseY, lx, ly, ROW_W, LIST_H)) {
                int row = (int) ((mouseY - ly) / ROW_H);
                List<CatalogKey> blueprints = getVisibleBlueprints();
                int idx = row + scrollOffset;
                if (row >= 0 && row < VISIBLE_ROWS && idx >= 0 && idx < blueprints.size()) {
                    CatalogKey key = blueprints.get(idx);
                    playClick();
                    PacketDistributor.sendToServer(new TicketPrinterActionPayload(menu.containerId, Optional.of(key)));
                    return true;
                }
            }

            // Scrollbar
            int sx = pl + SCROLL_X;
            if (isInside(mouseX, mouseY, sx, ly, SCROLL_W, LIST_H)) {
                draggingScroll = true;
                updateScroll(mouseY);
                return true;
            }

            // Clear blueprint button
            if (menu.getSelectedBlueprint() != null
                    && isInside(mouseX, mouseY, this.leftPos + CLEAR_BTN_X, this.topPos + CLEAR_BTN_Y, CLEAR_BTN_W, CLEAR_BTN_H)) {
                playClick();
                PacketDistributor.sendToServer(new TicketPrinterActionPayload(menu.containerId, Optional.empty()));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScroll) {
            updateScroll(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScroll = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        List<CatalogKey> blueprints = getVisibleBlueprints();
        int maxScroll = Math.max(0, blueprints.size() - VISIBLE_ROWS);
        if (maxScroll > 0) {
            scrollOffset = Mth.clamp(scrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void updateScroll(double mouseY) {
        List<CatalogKey> blueprints = getVisibleBlueprints();
        int maxScroll = Math.max(0, blueprints.size() - VISIBLE_ROWS);
        if (maxScroll <= 0) {
            scrollOffset = 0;
            return;
        }
        double rel = (mouseY - (getPanelTop() + LIST_Y)) / (double) LIST_H;
        scrollOffset = Mth.clamp((int) Math.round(rel * maxScroll), 0, maxScroll);
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void drawVanillaPanel(GuiGraphics g, int x, int y, int w, int h, boolean fullBorder) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
        if (fullBorder) {
            g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
            g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, 0xFF555555);
        }
    }

    private static void drawSlotBox(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8B8B8B);
    }
}
