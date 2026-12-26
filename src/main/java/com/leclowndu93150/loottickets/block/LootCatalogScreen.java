package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry;
import com.leclowndu93150.loottickets.client.ClientStructureHelper;
import com.leclowndu93150.loottickets.network.CatalogActionPayload;
import com.leclowndu93150.loottickets.network.ClientCatalogCache;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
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
public class LootCatalogScreen extends AbstractContainerScreen<LootCatalogMenu> {

    private static final ResourceLocation TICKET_SLOT_OVERLAY =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/gui/ticket_slot_overlay.png");

    private static final int COLS = 11;
    private static final int VISIBLE_ROWS = 4;
    private static final int CELL_W = 20;
    private static final int CELL_H = 18;
    private static final int GRID_X = 10;
    private static final int GRID_Y = 47;
    private static final int GRID_W = COLS * CELL_W;       // 220
    private static final int GRID_H = VISIBLE_ROWS * CELL_H; // 72
    private static final int SCROLL_X = GRID_X + GRID_W + 4;
    private static final int SCROLL_W = 6;

    private static final int BTN_NEW_X = 36;
    private static final int BTN_NEW_Y = 126;
    private static final int BTN_NEW_W = 97;
    private static final int BTN_NEW_H = 18;

    private static final int BTN_FEED_X = 139;
    private static final int BTN_FEED_Y = 126;
    private static final int BTN_FEED_W = 99;
    private static final int BTN_FEED_H = 18;

    private static final int CLAIM_X = 178;
    private static final int CLAIM_Y = 26;
    private static final int CLAIM_W = 62;
    private static final int CLAIM_H = 15;

    private int selectedDimIndex = 0;
    private int dimTabOffset = 0;
    private int categoryFilter = 0; // 0 = All, 1 = Chests, 2 = Mobs, 3 = Spawners
    private int scrollRow = 0;
    private boolean draggingScroll = false;

    public LootCatalogScreen(LootCatalogMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 248;
        this.imageHeight = 236;
        this.titleLabelX = 8;
        this.titleLabelY = 145;
        this.inventoryLabelX = LootCatalogMenu.PLAYER_INV_X;
        this.inventoryLabelY = 144;
    }

    private List<DimensionCatalogRegistry.DimensionCatalog> getDimensions() {
        return ClientCatalogCache.getDimensions();
    }

    private DimensionCatalogRegistry.DimensionCatalog getCurrentDimension() {
        List<DimensionCatalogRegistry.DimensionCatalog> dims = getDimensions();
        if (dims.isEmpty()) {
            return null;
        }
        selectedDimIndex = Mth.clamp(selectedDimIndex, 0, dims.size() - 1);
        return dims.get(selectedDimIndex);
    }

    private List<CatalogKey> getFilteredEntries(DimensionCatalogRegistry.DimensionCatalog dim) {
        if (dim == null) {
            return List.of();
        }
        if (categoryFilter == 0) {
            return dim.entries();
        }
        CatalogKey.Kind target = switch (categoryFilter) {
            case 1 -> CatalogKey.Kind.CHEST;
            case 2 -> CatalogKey.Kind.MOB;
            default -> CatalogKey.Kind.SPAWNER;
        };
        List<CatalogKey> filtered = new ArrayList<>();
        for (CatalogKey key : dim.entries()) {
            if (key.kind() == target) {
                filtered.add(key);
            }
        }
        return filtered;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Draw player inventory label unobtrusively
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        if (!renderCatalogTooltips(guiGraphics, mouseX, mouseY)) {
            this.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        drawVanillaPanel(guiGraphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);

        renderDimensionTabs(guiGraphics, mouseX, mouseY);
        renderFilterAndProgressBar(guiGraphics, mouseX, mouseY);
        renderCatalogGrid(guiGraphics, mouseX, mouseY);
        renderTurnInControls(guiGraphics, mouseX, mouseY);
        renderPlayerInventorySlots(guiGraphics);
    }

    private void renderDimensionTabs(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        List<DimensionCatalogRegistry.DimensionCatalog> dims = getDimensions();
        int maxVisible = 3;
        boolean hasOverflow = dims.size() > maxVisible;
        dimTabOffset = Mth.clamp(dimTabOffset, 0, Math.max(0, dims.size() - maxVisible));

        int startX = this.leftPos + 8;
        int y = this.topPos + 6;
        int availWidth = this.imageWidth - 16;

        if (hasOverflow) {
            drawMiniButton(guiGraphics, startX, y, 12, 16, "<", mouseX, mouseY, dimTabOffset > 0, false);
            drawMiniButton(guiGraphics, this.leftPos + this.imageWidth - 20, y, 12, 16, ">", mouseX, mouseY,
                dimTabOffset + maxVisible < dims.size(), false);
            startX += 14;
            availWidth -= 28;
        }

        int shown = Math.min(maxVisible, dims.size());
        if (shown == 0) {
            return;
        }
        int tabW = (availWidth - (shown - 1) * 3) / shown;

        for (int i = 0; i < shown; i++) {
            int dimIdx = dimTabOffset + i;
            DimensionCatalogRegistry.DimensionCatalog dim = dims.get(dimIdx);
            int tx = startX + i * (tabW + 3);
            boolean active = dimIdx == selectedDimIndex;
            boolean hovered = isInside(mouseX, mouseY, tx, y, tabW, 16);

            int discovered = ClientCatalogCache.getDiscoveredCount(dim);
            int total = dim.totalCount();
            boolean complete = total > 0 && discovered >= total;

            int bg = active ? (complete ? 0xFF3E7A4B : 0xFF4B6A88)
                : (hovered ? 0xFF8C8C8C : 0xFF727272);
            int border = active ? (complete ? 0xFFFFD866 : 0xFFE6E6E6) : 0xFF373737;

            guiGraphics.fill(tx, y, tx + tabW, y + 16, border);
            guiGraphics.fill(tx + 1, y + 1, tx + tabW - 1, y + 15, bg);

            String label = DimensionCatalogRegistry.formatDimensionName(dim.dimensionId());
            String suffix = " " + discovered + "/" + total;
            int maxNameW = tabW - 6 - this.font.width(suffix);
            if (maxNameW > 14 && this.font.width(label) > maxNameW) {
                label = this.font.plainSubstrByWidth(label, maxNameW - 5) + "..";
            }
            String full = label + suffix;
            if (this.font.width(full) > tabW - 4) {
                full = this.font.plainSubstrByWidth(full, tabW - 6);
            }
            int color = complete ? 0xFFFFEE88 : (active ? 0xFFFFFFFF : 0xFFE0E0E0);
            guiGraphics.drawString(this.font, full, tx + (tabW - this.font.width(full)) / 2, y + 4, color, true);
        }
    }

    private void renderFilterAndProgressBar(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int y = this.topPos + 26;
        String[] labels = new String[]{"All", "Chests", "Mobs", "Spawners"};
        int[] widths = new int[]{24, 38, 30, 48};
        int x = this.leftPos + 8;

        for (int i = 0; i < labels.length; i++) {
            boolean active = categoryFilter == i;
            boolean hovered = isInside(mouseX, mouseY, x, y, widths[i], 15);
            int bg = active ? 0xFF567896 : (hovered ? 0xFFA2A2A2 : 0xFF868686);
            guiGraphics.fill(x, y, x + widths[i], y + 15, active ? 0xFF223344 : 0xFF373737);
            guiGraphics.fill(x + 1, y + 1, x + widths[i] - 1, y + 14, bg);
            int lw = this.font.width(labels[i]);
            guiGraphics.drawString(this.font, labels[i], x + (widths[i] - lw) / 2, y + 4, 0xFFFFFF, true);
            x += widths[i] + 2;
        }

        // Discovery milestone compact pip (e.g. ★ 4/10)
        int perGelatin = ClientCatalogCache.getDiscoveriesPerGelatin();
        if (perGelatin > 0) {
            int disc = ClientCatalogCache.getPlayerData().totalDiscoveries();
            int intoNext = disc % perGelatin;
            String pip = intoNext + "/" + perGelatin;
            guiGraphics.drawString(this.font, pip, this.leftPos + 153, y + 4, 0x7A2E8E, false);
        }

        // Claim Trophy button
        DimensionCatalogRegistry.DimensionCatalog dim = getCurrentDimension();
        boolean complete = dim != null && ClientCatalogCache.isDimensionComplete(dim);
        boolean claimed = dim != null && ClientCatalogCache.hasClaimedDimension(dim.dimensionId());
        int cx = this.leftPos + CLAIM_X;
        int cy = this.topPos + CLAIM_Y;
        boolean hovered = isInside(mouseX, mouseY, cx, cy, CLAIM_W, CLAIM_H);

        int bg;
        int textColor;
        String btnText;
        if (claimed) {
            bg = 0xFF4A6B4A;
            textColor = 0xFFC8FFC8;
            btnText = "Claimed";
        } else if (complete) {
            bg = hovered ? 0xFFD9A626 : 0xFFB8860B;
            textColor = 0xFFFFFFFF;
            btnText = "Claim Trophy";
        } else {
            bg = 0xFF6B6B6B;
            textColor = 0xFFBBBBBB;
            int pct = (dim != null && dim.totalCount() > 0)
                ? (ClientCatalogCache.getDiscoveredCount(dim) * 100 / dim.totalCount())
                : 0;
            btnText = pct + "% Done";
        }
        guiGraphics.fill(cx, cy, cx + CLAIM_W, cy + CLAIM_H, complete && !claimed ? 0xFFFFEE88 : 0xFF373737);
        guiGraphics.fill(cx + 1, cy + 1, cx + CLAIM_W - 1, cy + CLAIM_H - 1, bg);
        guiGraphics.drawString(this.font, btnText, cx + (CLAIM_W - this.font.width(btnText)) / 2, cy + 4, textColor, true);
    }

    private void renderCatalogGrid(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int gx = this.leftPos + GRID_X;
        int gy = this.topPos + GRID_Y;

        // Recessed well
        guiGraphics.fill(gx - 2, gy - 2, gx + GRID_W + 2, gy + GRID_H + 2, 0xFF373737);
        guiGraphics.fill(gx - 1, gy - 1, gx + GRID_W + 1, gy + GRID_H + 1, 0xFF4F4F4F);

        DimensionCatalogRegistry.DimensionCatalog dim = getCurrentDimension();
        List<CatalogKey> entries = getFilteredEntries(dim);
        int totalRows = (entries.size() + COLS - 1) / COLS;
        int maxScroll = Math.max(0, totalRows - VISIBLE_ROWS);
        scrollRow = Mth.clamp(scrollRow, 0, maxScroll);

        if (entries.isEmpty()) {
            Component empty = Component.translatable("gui.loottickets.catalog.empty");
            guiGraphics.drawString(this.font, empty, gx + (GRID_W - this.font.width(empty)) / 2, gy + 32, 0xCCCCCC, true);
        } else {
            int startIdx = scrollRow * COLS;
            for (int r = 0; r < VISIBLE_ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int idx = startIdx + r * COLS + c;
                    if (idx >= entries.size()) {
                        break;
                    }
                    CatalogKey key = entries.get(idx);
                    int cellX = gx + c * CELL_W;
                    int cellY = gy + r * CELL_H;
                    boolean hovered = isInside(mouseX, mouseY, cellX, cellY, CELL_W, CELL_H);

                    int count = ClientCatalogCache.getTurnInCount(key);
                    int threshold = ClientCatalogCache.getThreshold(key);
                    boolean discovered = count >= 1;
                    boolean blueprint = count >= threshold;

                    int border = blueprint ? 0xFFE6B800 : (discovered ? 0xFF3FA6B8 : 0xFF3A3A3A);
                    int fill = hovered
                        ? (discovered ? 0xFF8C9EA8 : 0xFF6B6B6B)
                        : (blueprint ? 0xFF5D5736 : (discovered ? 0xFF475C66 : 0xFF3C3C3C));

                    guiGraphics.fill(cellX + 1, cellY, cellX + CELL_W - 1, cellY + CELL_H - 1, border);
                    guiGraphics.fill(cellX + 2, cellY + 1, cellX + CELL_W - 2, cellY + CELL_H - 2, fill);

                    ItemStack display = key.createTicketStack(1);
                    guiGraphics.renderFakeItem(display, cellX + 2, cellY + 1);

                    // Overlay status pip above item
                    guiGraphics.pose().pushPose();
                    guiGraphics.pose().translate(0.0F, 0.0F, 220.0F);
                    if (!discovered) {
                        // Subtle dark wash so undiscovered tickets look muted/silhouette-like
                        guiGraphics.fill(cellX + 2, cellY + 1, cellX + CELL_W - 2, cellY + CELL_H - 2, 0x991E1E1E);
                        guiGraphics.drawString(this.font, "?", cellX + 7, cellY + 5, 0xFFCCCCCC, true);
                    } else if (blueprint) {
                        guiGraphics.fill(cellX + 12, cellY + 1, cellX + 18, cellY + 7, 0xFF2A5E22);
                        guiGraphics.fill(cellX + 13, cellY + 2, cellX + 17, cellY + 6, 0xFF66E055);
                    } else {
                        guiGraphics.fill(cellX + 12, cellY + 1, cellX + 18, cellY + 7, 0xFF1A4B5C);
                        guiGraphics.fill(cellX + 13, cellY + 2, cellX + 17, cellY + 6, 0xFF5CE1E6);
                    }
                    guiGraphics.pose().popPose();
                }
            }
        }

        // Scrollbar
        int sx = this.leftPos + SCROLL_X;
        int sy = gy - 1;
        int sh = GRID_H + 2;
        guiGraphics.fill(sx, sy, sx + SCROLL_W, sy + sh, 0xFF2B2B2B);
        if (maxScroll > 0) {
            int thumbH = Math.max(14, sh * VISIBLE_ROWS / totalRows);
            int thumbY = sy + (int) ((sh - thumbH) * ((float) scrollRow / maxScroll));
            guiGraphics.fill(sx + 1, thumbY, sx + SCROLL_W - 1, thumbY + thumbH, 0xFFA8A8A8);
        } else {
            guiGraphics.fill(sx + 1, sy + 1, sx + SCROLL_W - 1, sy + sh - 1, 0xFF555555);
        }
    }

    private void renderTurnInControls(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Museum turn-in slot
        int sx = this.leftPos + LootCatalogMenu.TURN_IN_SLOT_X - 1;
        int sy = this.topPos + LootCatalogMenu.TURN_IN_SLOT_Y - 1;
        drawSlotBox(guiGraphics, sx, sy);
        if (menu.getTurnInStack().isEmpty()) {
            guiGraphics.blit(TICKET_SLOT_OVERLAY, sx + 1, sy + 1, 0, 0, 16, 16, 16, 16);
        }

        boolean hasInput = !menu.getTurnInStack().isEmpty();
        drawActionButton(
            guiGraphics,
            this.leftPos + BTN_NEW_X, this.topPos + BTN_NEW_Y, BTN_NEW_W, BTN_NEW_H,
            Component.translatable("gui.loottickets.catalog.btn_catalog_new").getString(),
            mouseX, mouseY, hasInput, 0xFF2E6B8A, 0xFF3A84A8
        );
        drawActionButton(
            guiGraphics,
            this.leftPos + BTN_FEED_X, this.topPos + BTN_FEED_Y, BTN_FEED_W, BTN_FEED_H,
            Component.translatable("gui.loottickets.catalog.btn_feed_blueprints").getString(),
            mouseX, mouseY, hasInput, 0xFF3E7A4B, 0xFF4E945D
        );
    }

    private void renderPlayerInventorySlots(GuiGraphics guiGraphics) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(guiGraphics, this.leftPos + LootCatalogMenu.PLAYER_INV_X + col * 18 - 1,
                    this.topPos + LootCatalogMenu.PLAYER_INV_Y + row * 18 - 1);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBox(guiGraphics, this.leftPos + LootCatalogMenu.PLAYER_INV_X + col * 18 - 1,
                this.topPos + LootCatalogMenu.HOTBAR_Y - 1);
        }
    }

    private boolean renderCatalogTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Claim button tooltip
        DimensionCatalogRegistry.DimensionCatalog dim = getCurrentDimension();
        if (dim != null && isInside(mouseX, mouseY, this.leftPos + CLAIM_X, this.topPos + CLAIM_Y, CLAIM_W, CLAIM_H)) {
            List<Component> tip = new ArrayList<>();
            int discovered = ClientCatalogCache.getDiscoveredCount(dim);
            int total = dim.totalCount();
            tip.add(Component.literal(DimensionCatalogRegistry.formatDimensionName(dim.dimensionId()) + " Completion")
                .withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal(discovered + " / " + total + " tickets discovered")
                .withStyle(ChatFormatting.AQUA));
            if (ClientCatalogCache.hasClaimedDimension(dim.dimensionId())) {
                tip.add(Component.translatable("gui.loottickets.catalog.claim_tooltip_claimed")
                    .withStyle(ChatFormatting.GREEN));
            } else if (ClientCatalogCache.isDimensionComplete(dim)) {
                tip.add(Component.translatable("gui.loottickets.catalog.claim_tooltip_ready")
                    .withStyle(ChatFormatting.YELLOW));
            } else {
                tip.add(Component.translatable("gui.loottickets.catalog.claim_tooltip_locked")
                    .withStyle(ChatFormatting.GRAY));
            }
            guiGraphics.renderTooltip(this.font, tip, Optional.empty(), mouseX, mouseY);
            return true;
        }

        // Milestone pip tooltip
        int perGelatin = ClientCatalogCache.getDiscoveriesPerGelatin();
        if (perGelatin > 0 && isInside(mouseX, mouseY, this.leftPos + 151, this.topPos + 26, 26, 15)) {
            int disc = ClientCatalogCache.getPlayerData().totalDiscoveries();
            int intoNext = disc % perGelatin;
            List<Component> tip = List.of(
                Component.translatable("gui.loottickets.catalog.milestone_title").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("gui.loottickets.catalog.milestone_desc", intoNext, perGelatin).withStyle(ChatFormatting.GRAY)
            );
            guiGraphics.renderTooltip(this.font, tip, Optional.empty(), mouseX, mouseY);
            return true;
        }

        // Action button tooltips
        if (isInside(mouseX, mouseY, this.leftPos + BTN_NEW_X, this.topPos + BTN_NEW_Y, BTN_NEW_W, BTN_NEW_H)) {
            guiGraphics.renderTooltip(this.font, List.of(
                Component.translatable("gui.loottickets.catalog.btn_catalog_new").withStyle(ChatFormatting.AQUA),
                Component.translatable("gui.loottickets.catalog.btn_catalog_new.desc").withStyle(ChatFormatting.GRAY)
            ), Optional.empty(), mouseX, mouseY);
            return true;
        }
        if (isInside(mouseX, mouseY, this.leftPos + BTN_FEED_X, this.topPos + BTN_FEED_Y, BTN_FEED_W, BTN_FEED_H)) {
            guiGraphics.renderTooltip(this.font, List.of(
                Component.translatable("gui.loottickets.catalog.btn_feed_blueprints").withStyle(ChatFormatting.GREEN),
                Component.translatable("gui.loottickets.catalog.btn_feed_blueprints.desc").withStyle(ChatFormatting.GRAY)
            ), Optional.empty(), mouseX, mouseY);
            return true;
        }

        // Grid entry tooltip
        int gx = this.leftPos + GRID_X;
        int gy = this.topPos + GRID_Y;
        if (isInside(mouseX, mouseY, gx, gy, GRID_W, GRID_H)) {
            int col = (mouseX - gx) / CELL_W;
            int row = (mouseY - gy) / CELL_H;
            List<CatalogKey> entries = getFilteredEntries(dim);
            int idx = (scrollRow + row) * COLS + col;
            if (col >= 0 && col < COLS && row >= 0 && row < VISIBLE_ROWS && idx >= 0 && idx < entries.size()) {
                CatalogKey key = entries.get(idx);
                int count = ClientCatalogCache.getTurnInCount(key);
                int threshold = ClientCatalogCache.getThreshold(key);

                List<Component> tip = new ArrayList<>();
                ChatFormatting titleColor = switch (key.kind()) {
                    case CHEST -> ChatFormatting.AQUA;
                    case MOB -> ChatFormatting.GOLD;
                    case SPAWNER -> ChatFormatting.LIGHT_PURPLE;
                };
                tip.add(Component.literal(key.getDisplayName()).withStyle(titleColor));

                if (key.kind() == CatalogKey.Kind.CHEST) {
                    ClientStructureHelper.appendStructureTooltip(key.id(), tip);
                }

                if (count <= 0) {
                    tip.add(Component.translatable("tooltip.loottickets.catalog.uncataloged").withStyle(ChatFormatting.YELLOW));
                } else if (count < threshold) {
                    tip.add(Component.translatable("tooltip.loottickets.catalog.progress", count, threshold).withStyle(ChatFormatting.AQUA));
                } else {
                    tip.add(Component.translatable("tooltip.loottickets.catalog.blueprint_unlocked").withStyle(ChatFormatting.GREEN));
                    tip.add(Component.literal("Total turned in: " + count).withStyle(ChatFormatting.GRAY));
                }

                if (!key.isDuplicatable()) {
                    tip.add(Component.translatable("gui.loottickets.printer.blacklisted").withStyle(ChatFormatting.RED));
                }

                tip.add(Component.literal(key.id().toString()).withStyle(ChatFormatting.DARK_GRAY));
                guiGraphics.renderTooltip(this.font, tip, Optional.empty(), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // Dimension tabs
            List<DimensionCatalogRegistry.DimensionCatalog> dims = getDimensions();
            int maxVisible = 3;
            boolean hasOverflow = dims.size() > maxVisible;
            int startX = this.leftPos + 8;
            int y = this.topPos + 6;
            int availWidth = this.imageWidth - 16;

            if (hasOverflow) {
                if (isInside(mouseX, mouseY, startX, y, 12, 16) && dimTabOffset > 0) {
                    dimTabOffset--;
                    playClick();
                    return true;
                }
                if (isInside(mouseX, mouseY, this.leftPos + this.imageWidth - 20, y, 12, 16)
                        && dimTabOffset + maxVisible < dims.size()) {
                    dimTabOffset++;
                    playClick();
                    return true;
                }
                startX += 14;
                availWidth -= 28;
            }
            int shown = Math.min(maxVisible, dims.size());
            if (shown > 0) {
                int tabW = (availWidth - (shown - 1) * 3) / shown;
                for (int i = 0; i < shown; i++) {
                    int tx = startX + i * (tabW + 3);
                    if (isInside(mouseX, mouseY, tx, y, tabW, 16)) {
                        selectedDimIndex = dimTabOffset + i;
                        scrollRow = 0;
                        playClick();
                        return true;
                    }
                }
            }

            // Category filter tabs
            int fy = this.topPos + 26;
            int[] widths = new int[]{24, 38, 30, 48};
            int fx = this.leftPos + 8;
            for (int i = 0; i < widths.length; i++) {
                if (isInside(mouseX, mouseY, fx, fy, widths[i], 15)) {
                    categoryFilter = i;
                    scrollRow = 0;
                    playClick();
                    return true;
                }
                fx += widths[i] + 2;
            }

            // Claim Trophy button
            DimensionCatalogRegistry.DimensionCatalog dim = getCurrentDimension();
            if (dim != null
                    && ClientCatalogCache.isDimensionComplete(dim)
                    && !ClientCatalogCache.hasClaimedDimension(dim.dimensionId())
                    && isInside(mouseX, mouseY, this.leftPos + CLAIM_X, this.topPos + CLAIM_Y, CLAIM_W, CLAIM_H)) {
                playClick();
                PacketDistributor.sendToServer(new CatalogActionPayload(
                    menu.containerId,
                    CatalogActionPayload.ACTION_CLAIM_TROPHY,
                    Optional.of(dim.dimensionId())
                ));
                return true;
            }

            // Catalog New button
            if (isInside(mouseX, mouseY, this.leftPos + BTN_NEW_X, this.topPos + BTN_NEW_Y, BTN_NEW_W, BTN_NEW_H)) {
                playClick();
                PacketDistributor.sendToServer(new CatalogActionPayload(
                    menu.containerId,
                    CatalogActionPayload.ACTION_CATALOG_NEW,
                    Optional.empty()
                ));
                return true;
            }

            // Feed Blueprints button
            if (isInside(mouseX, mouseY, this.leftPos + BTN_FEED_X, this.topPos + BTN_FEED_Y, BTN_FEED_W, BTN_FEED_H)) {
                playClick();
                PacketDistributor.sendToServer(new CatalogActionPayload(
                    menu.containerId,
                    CatalogActionPayload.ACTION_FEED_BLUEPRINTS,
                    Optional.empty()
                ));
                return true;
            }

            // Scrollbar drag
            int sx = this.leftPos + SCROLL_X;
            int sy = this.topPos + GRID_Y - 1;
            if (isInside(mouseX, mouseY, sx, sy, SCROLL_W, GRID_H + 2)) {
                draggingScroll = true;
                updateScrollFromMouse(mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScroll) {
            updateScrollFromMouse(mouseY);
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
        List<CatalogKey> entries = getFilteredEntries(getCurrentDimension());
        int totalRows = (entries.size() + COLS - 1) / COLS;
        int maxScroll = Math.max(0, totalRows - VISIBLE_ROWS);
        if (maxScroll > 0) {
            scrollRow = Mth.clamp(scrollRow - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void updateScrollFromMouse(double mouseY) {
        List<CatalogKey> entries = getFilteredEntries(getCurrentDimension());
        int totalRows = (entries.size() + COLS - 1) / COLS;
        int maxScroll = Math.max(0, totalRows - VISIBLE_ROWS);
        if (maxScroll <= 0) {
            scrollRow = 0;
            return;
        }
        double rel = (mouseY - (this.topPos + GRID_Y)) / (double) GRID_H;
        scrollRow = Mth.clamp((int) Math.round(rel * maxScroll), 0, maxScroll);
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void drawMiniButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my, boolean enabled, boolean active) {
        boolean hovered = enabled && isInside(mx, my, x, y, w, h);
        int bg = !enabled ? 0xFF5A5A5A : (active ? 0xFF4B6A88 : (hovered ? 0xFFA2A2A2 : 0xFF828282));
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        g.drawString(this.font, txt, x + (w - this.font.width(txt)) / 2, y + 4, enabled ? 0xFFFFFF : 0x999999, true);
    }

    private void drawActionButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my, boolean enabled, int baseBg, int hoverBg) {
        boolean hovered = enabled && isInside(mx, my, x, y, w, h);
        int bg = !enabled ? 0xFF6E6E6E : (hovered ? hoverBg : baseBg);
        g.fill(x, y, x + w, y + h, 0xFF2B2B2B);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        g.drawString(this.font, txt, x + (w - this.font.width(txt)) / 2, y + 5, enabled ? 0xFFFFFF : 0xBBBBBB, true);
    }

    private static void drawVanillaPanel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, 0xFF555555);
    }

    private static void drawSlotBox(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF373737);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }
}
