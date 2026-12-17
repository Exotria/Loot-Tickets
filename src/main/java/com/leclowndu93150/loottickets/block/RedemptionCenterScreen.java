package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.network.RedemptionCenterActionPayload;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class RedemptionCenterScreen extends AbstractContainerScreen<RedemptionCenterMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation TICKET_SLOT_OVERLAY =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/gui/ticket_slot_overlay.png");
    private static final ResourceLocation BLOCKED_WARNING =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/gui/blocked_warning.png");

    private static final int WARNING_SIZE = 8;

    // Top tabs geometry
    private static final int TAB_WIDTH = 70;
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_GAP = 2;

    // Left extensible Bag Filter panel (shown on Redeem tab)
    private static final int BAG_SCOPE_PANEL_WIDTH = 78;
    private static final int BAG_SCOPE_HEADER_H = 19;
    private static final int BAG_SCOPE_ROW_H = 14;
    private static final int BAG_SCOPE_BOTTOM_PAD = 5;

    // Left villager-style prize list panel geometry
    private static final int PRIZE_PANEL_WIDTH = 118;
    private static final int VISIBLE_TRADE_ROWS = 7;
    private static final int TRADE_ROW_WIDTH = 98;
    private static final int TRADE_ROW_HEIGHT = 20;
    private static final int TRADE_LIST_X_OFFSET = 6;
    private static final int TRADE_LIST_Y_OFFSET = 20;
    private static final int SCROLLBAR_X_OFFSET = 107;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int SCROLLBAR_HEIGHT = VISIBLE_TRADE_ROWS * TRADE_ROW_HEIGHT;
    private static final int TOGGLE_BTN_X_OFFSET = 68;
    private static final int TOGGLE_BTN_Y_OFFSET = 4;
    private static final int TOGGLE_BTN_WIDTH = 44;
    private static final int TOGGLE_BTN_HEIGHT = 12;

    private final ItemStack redeemTabIcon = new ItemStack(ModItems.LOOT_TICKET.get());
    private final ItemStack prizeTabIcon = new ItemStack(Items.EMERALD);

    private boolean showAllPrizes = false;
    private int scrollOffset = 0;
    private boolean isDraggingScrollbar = false;

    public RedemptionCenterScreen(RedemptionCenterMenu menu, Inventory inventory, Component component) {
        super(menu, inventory, component);
        this.imageHeight = 114 + 3 * 18;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    private int getPrizePanelLeft() {
        return this.leftPos - PRIZE_PANEL_WIDTH + 2;
    }

    private int getPrizePanelTop() {
        return this.topPos;
    }

    private int getBagScopePanelLeft() {
        return this.leftPos - BAG_SCOPE_PANEL_WIDTH + 2;
    }

    private int getBagScopePanelTop() {
        return this.topPos;
    }

    private int getBagScopePanelHeight() {
        return BAG_SCOPE_HEADER_H
            + TicketBagItem.Category.redeemableCategories().size() * BAG_SCOPE_ROW_H
            + BAG_SCOPE_BOTTOM_PAD;
    }

    private boolean isPrizesTabActive() {
        return menu.getActiveTab() == RedemptionCenterMenu.TAB_PRIZES;
    }

    public List<net.minecraft.client.renderer.Rect2i> getExtraGuiAreas() {
        List<net.minecraft.client.renderer.Rect2i> areas = new ArrayList<>();
        if (menu.isPrizeTabEnabled()) {
            areas.add(new net.minecraft.client.renderer.Rect2i(
                this.leftPos + 4,
                this.topPos - TAB_HEIGHT + 3,
                TAB_WIDTH * 2 + TAB_GAP,
                TAB_HEIGHT
            ));
        }
        if (isPrizesTabActive()) {
            areas.add(new net.minecraft.client.renderer.Rect2i(
                getPrizePanelLeft(),
                getPrizePanelTop(),
                PRIZE_PANEL_WIDTH,
                this.imageHeight
            ));
        } else {
            areas.add(new net.minecraft.client.renderer.Rect2i(
                getBagScopePanelLeft(),
                getBagScopePanelTop(),
                BAG_SCOPE_PANEL_WIDTH,
                getBagScopePanelHeight()
            ));
        }
        return areas;
    }

    private boolean isHoveringWarning(int mouseX, int mouseY) {
        int warningX = this.leftPos + 8 + 16 - WARNING_SIZE;
        int warningY = this.topPos + 18;
        return mouseX >= warningX && mouseX < warningX + WARNING_SIZE
            && mouseY >= warningY && mouseY < warningY + WARNING_SIZE;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        Component headerTitle = isPrizesTabActive()
            ? Component.translatable("gui.loottickets.prizes.title")
            : this.title;
        guiGraphics.drawString(this.font, headerTitle, this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (!isPrizesTabActive()) {
            // Render warning icon on top of items (blocked or blacklisted)
            if (menu.isBlocked() || menu.isBlacklisted()) {
                int warningX = this.leftPos + 8 + 16 - WARNING_SIZE;
                int warningY = this.topPos + 18;
                blitNoDepth(guiGraphics, BLOCKED_WARNING, warningX, warningY, WARNING_SIZE, WARNING_SIZE);
            }

            // Render tooltips - warning tooltip takes priority over slot tooltip
            if (isHoveringWarning(mouseX, mouseY)) {
                if (menu.isBlacklisted()) {
                    guiGraphics.renderTooltip(this.font, List.of(
                        Component.translatable("gui.loottickets.blacklisted.title").withStyle(ChatFormatting.RED),
                        Component.translatable("gui.loottickets.blacklisted.description").withStyle(ChatFormatting.GRAY)
                    ), Optional.empty(), mouseX, mouseY);
                } else if (menu.isBlocked()) {
                    guiGraphics.renderTooltip(this.font, List.of(
                        Component.translatable("gui.loottickets.blocked.title").withStyle(ChatFormatting.RED),
                        Component.translatable("gui.loottickets.blocked.description").withStyle(ChatFormatting.GRAY)
                    ), Optional.empty(), mouseX, mouseY);
                } else {
                    this.renderTooltip(guiGraphics, mouseX, mouseY);
                }
            } else if (!renderBagScopeTooltips(guiGraphics, mouseX, mouseY)) {
                this.renderTooltip(guiGraphics, mouseX, mouseY);
            }
        } else {
            renderPrizeGhostPreview(guiGraphics);
            if (!renderPrizePanelTooltips(guiGraphics, mouseX, mouseY)) {
                this.renderTooltip(guiGraphics, mouseX, mouseY);
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        // Draw tabs behind the top edge first (inactive tabs sit slightly recessed)
        if (menu.isPrizeTabEnabled()) {
            renderTabs(guiGraphics, mouseX, mouseY);
        }

        if (!isPrizesTabActive()) {
            renderBagScopePanel(guiGraphics, mouseX, mouseY);
            guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, 3 * 18 + 17);
            guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos + 3 * 18 + 17, 0, 126, this.imageWidth, 96);

            // Render ticket slot overlay on slot 0
            guiGraphics.blit(TICKET_SLOT_OVERLAY, this.leftPos + 8, this.topPos + 18, 0, 0, 16, 16, 16, 16);
        } else {
            renderPrizeListPanel(guiGraphics, mouseX, mouseY);
            renderPrizeExchangeMainPanel(guiGraphics);
        }

        // Redraw active tab on top so it merges seamlessly with the top border
        if (menu.isPrizeTabEnabled()) {
            renderActiveTabOverlay(guiGraphics);
        }
    }

    private void renderBagScopePanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelX = getBagScopePanelLeft();
        int panelY = getBagScopePanelTop();
        int panelH = getBagScopePanelHeight();

        drawVanillaPanel(guiGraphics, panelX, panelY, BAG_SCOPE_PANEL_WIDTH, panelH, true);

        guiGraphics.drawString(
            this.font,
            Component.translatable("gui.loottickets.redeem.bag_scope.title"),
            panelX + 6, panelY + 6,
            0x404040, false
        );
        guiGraphics.fill(panelX + 5, panelY + 16, panelX + BAG_SCOPE_PANEL_WIDTH - 5, panelY + 17, 0xFFA0A0A0);

        List<TicketBagItem.Category> categories = TicketBagItem.Category.redeemableCategories();
        for (int i = 0; i < categories.size(); i++) {
            TicketBagItem.Category category = categories.get(i);
            int rx = panelX + 5;
            int ry = panelY + BAG_SCOPE_HEADER_H + i * BAG_SCOPE_ROW_H;
            int rw = BAG_SCOPE_PANEL_WIDTH - 10;
            int rh = 12;

            boolean hovered = mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh;
            boolean checked = menu.isBagCategoryEnabled(category);

            if (hovered) {
                guiGraphics.fill(rx, ry, rx + rw, ry + rh, 0x33FFFFFF);
            }

            int bx = rx + 2;
            int by = ry + 1;
            int borderColor = hovered ? 0xFF141414 : 0xFF2B2B2B;
            int fillColor = checked ? 0xFF2B622B : 0xFF707070;

            guiGraphics.fill(bx, by, bx + 9, by + 9, borderColor);
            guiGraphics.fill(bx + 1, by + 1, bx + 8, by + 8, fillColor);
            if (checked) {
                guiGraphics.fill(bx + 2, by + 4, bx + 3, by + 6, 0xFF9BFF7A);
                guiGraphics.fill(bx + 3, by + 5, bx + 4, by + 7, 0xFF9BFF7A);
                guiGraphics.fill(bx + 4, by + 4, bx + 5, by + 6, 0xFF9BFF7A);
                guiGraphics.fill(bx + 5, by + 3, bx + 6, by + 5, 0xFF9BFF7A);
                guiGraphics.fill(bx + 6, by + 2, bx + 7, by + 4, 0xFF9BFF7A);
            }

            int textColor = checked ? 0x262626 : 0x6E6E6E;
            guiGraphics.drawString(
                this.font,
                Component.translatable(category.tabKey),
                bx + 12, ry + 2,
                textColor, false
            );
        }
    }

    private boolean renderBagScopeTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelX = getBagScopePanelLeft();
        int panelY = getBagScopePanelTop();
        List<TicketBagItem.Category> categories = TicketBagItem.Category.redeemableCategories();

        for (int i = 0; i < categories.size(); i++) {
            TicketBagItem.Category category = categories.get(i);
            int rx = panelX + 5;
            int ry = panelY + BAG_SCOPE_HEADER_H + i * BAG_SCOPE_ROW_H;
            int rw = BAG_SCOPE_PANEL_WIDTH - 10;
            int rh = 12;

            if (mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh) {
                boolean enabled = menu.isBagCategoryEnabled(category);
                ChatFormatting titleColor = switch (category) {
                    case CHESTS -> ChatFormatting.AQUA;
                    case MOBS -> ChatFormatting.GOLD;
                    case SPAWNERS -> ChatFormatting.LIGHT_PURPLE;
                };
                Component stateBadge = Component.translatable(
                    enabled ? "gui.loottickets.redeem.bag_scope.on" : "gui.loottickets.redeem.bag_scope.off"
                ).withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);

                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(category.fullKey).withStyle(titleColor)
                    .append(Component.literal(" ").withStyle(ChatFormatting.GRAY))
                    .append(stateBadge));
                lines.add(Component.translatable("gui.loottickets.redeem.bag_scope.desc").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.loottickets.redeem.bag_scope.toggle_hint")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                if (menu.getBagRedeemMask() == 0) {
                    lines.add(Component.translatable("gui.loottickets.redeem.bag_scope.paused")
                        .withStyle(ChatFormatting.YELLOW));
                }
                guiGraphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    private void renderTabs(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        renderTab(guiGraphics, RedemptionCenterMenu.TAB_REDEEM, this.leftPos + 4,
            Component.translatable("gui.loottickets.tab.redeem"), redeemTabIcon, mouseX, mouseY, false);
        renderTab(guiGraphics, RedemptionCenterMenu.TAB_PRIZES, this.leftPos + 4 + TAB_WIDTH + TAB_GAP,
            Component.translatable("gui.loottickets.tab.prizes"), prizeTabIcon, mouseX, mouseY, false);
    }

    private void renderActiveTabOverlay(GuiGraphics guiGraphics) {
        if (isPrizesTabActive()) {
            renderTab(guiGraphics, RedemptionCenterMenu.TAB_PRIZES, this.leftPos + 4 + TAB_WIDTH + TAB_GAP,
                Component.translatable("gui.loottickets.tab.prizes"), prizeTabIcon, -1, -1, true);
        } else {
            renderTab(guiGraphics, RedemptionCenterMenu.TAB_REDEEM, this.leftPos + 4,
                Component.translatable("gui.loottickets.tab.redeem"), redeemTabIcon, -1, -1, true);
        }
    }

    private void renderTab(GuiGraphics guiGraphics, int tabId, int tabX, Component label, ItemStack icon,
                           int mouseX, int mouseY, boolean activePass) {
        boolean active = menu.getActiveTab() == tabId;
        if (activePass != active) {
            return;
        }

        int tabY = active ? this.topPos - TAB_HEIGHT + 3 : this.topPos - TAB_HEIGHT + 5;
        int height = active ? TAB_HEIGHT : TAB_HEIGHT - 3;
        boolean hovered = !active && mouseX >= tabX && mouseX < tabX + TAB_WIDTH
            && mouseY >= tabY && mouseY < this.topPos;

        int fillColor = active ? 0xFFC6C6C6 : (hovered ? 0xFFA5A5A5 : 0xFF8B8B8B);
        int highlightColor = active ? 0xFFFFFFFF : 0xFFB5B5B5;
        int shadowColor = 0xFF555555;
        int borderColor = 0xFF000000;

        // Outer black frame (top, left, right)
        guiGraphics.fill(tabX + 1, tabY, tabX + TAB_WIDTH - 1, tabY + 1, borderColor);
        guiGraphics.fill(tabX, tabY + 1, tabX + 1, tabY + height, borderColor);
        guiGraphics.fill(tabX + TAB_WIDTH - 1, tabY + 1, tabX + TAB_WIDTH, tabY + height, borderColor);

        // Interior fill
        guiGraphics.fill(tabX + 1, tabY + 1, tabX + TAB_WIDTH - 1, tabY + height, fillColor);

        // Bevel highlight (top & left)
        guiGraphics.fill(tabX + 1, tabY + 1, tabX + TAB_WIDTH - 1, tabY + 2, highlightColor);
        guiGraphics.fill(tabX + 1, tabY + 1, tabX + 2, tabY + height, highlightColor);
        // Bevel shadow (right)
        guiGraphics.fill(tabX + TAB_WIDTH - 2, tabY + 2, tabX + TAB_WIDTH - 1, tabY + height, shadowColor);

        if (active) {
            // Seamlessly erase the top border line of the container underneath
            guiGraphics.fill(tabX + 2, this.topPos, tabX + TAB_WIDTH - 2, this.topPos + 3, fillColor);
        }

        // Icon + label
        guiGraphics.renderFakeItem(icon, tabX + 4, tabY + 3);
        int textColor = active ? 0x404040 : 0xEFEFEF;
        guiGraphics.drawString(this.font, label, tabX + 22, tabY + 7, textColor, !active);
    }

    private void renderPrizeExchangeMainPanel(GuiGraphics guiGraphics) {
        // Bottom player inventory section from vanilla texture
        guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos + 3 * 18 + 17, 0, 126, this.imageWidth, 96);

        // Top section background (clean vanilla-styled panel without empty chest slot grid)
        int topHeight = 3 * 18 + 18;
        drawVanillaPanel(guiGraphics, this.leftPos, this.topPos, this.imageWidth, topHeight, false);
        // Blend cleanly into the inventory section below
        guiGraphics.fill(this.leftPos + 3, this.topPos + topHeight - 3, this.leftPos + this.imageWidth - 3, this.topPos + topHeight + 2, 0xFFC6C6C6);

        // Ticket/Bag Input slot 1 bevel (18x18)
        int inX = this.leftPos + RedemptionCenterMenu.PRIZE_INPUT_SLOT_X - 1;
        int inY = this.topPos + RedemptionCenterMenu.PRIZE_INPUT_SLOT_Y - 1;
        drawSlotBox(guiGraphics, inX, inY, 18, 18);
        if (menu.getPrizeInputStack().isEmpty()) {
            guiGraphics.blit(TICKET_SLOT_OVERLAY, inX + 1, inY + 1, 0, 0, 16, 16, 16, 16);
        }

        // Small '+' between ticket slot and secondary item slot
        guiGraphics.drawString(this.font, "+", this.leftPos + 38, this.topPos + 40, 0x606060, false);

        // Secondary Item/Catalyst Input slot 2 bevel (18x18)
        int in2X = this.leftPos + RedemptionCenterMenu.PRIZE_ITEM_SLOT_X - 1;
        int in2Y = this.topPos + RedemptionCenterMenu.PRIZE_ITEM_SLOT_Y - 1;
        drawSlotBox(guiGraphics, in2X, in2Y, 18, 18);

        // Large Result Output slot bevel (26x26, centered around 16x16 slot)
        int outX = this.leftPos + RedemptionCenterMenu.PRIZE_OUTPUT_SLOT_X - 5;
        int outY = this.topPos + RedemptionCenterMenu.PRIZE_OUTPUT_SLOT_Y - 5;
        drawSlotBox(guiGraphics, outX, outY, 26, 26);

        // Trade arrow between inputs and output
        PrizeTrade selected = menu.getSelectedPrizeTrade();
        List<ItemStack> inputs = menu.getPrizeInputStacks();
        boolean canAffordSelected = selected != null && selected.canAfford(inputs);
        boolean blockedArrow = selected != null && !canAffordSelected;
        drawTradeArrow(guiGraphics, this.leftPos + 74, this.topPos + 38, canAffordSelected, blockedArrow);

        // Status hint line below the slots
        boolean selectedNeedsManual = selected != null && selected.needsManualTicketsFromBag(inputs);
        Component statusText;
        int statusColor;
        if (!menu.hasAnyPrizeInput()) {
            statusText = Component.translatable("gui.loottickets.prizes.insert_hint");
            statusColor = 0x5A5A5A;
        } else if (selectedNeedsManual) {
            statusText = Component.translatable("gui.loottickets.prizes.manual_wildcard_status");
            statusColor = 0x996600;
        } else if (blockedArrow) {
            statusText = Component.translatable("gui.loottickets.prizes.cannot_afford");
            statusColor = 0xA02828;
        } else {
            int eligibleCount = menu.getEligibleTradeIndices().size();
            if (eligibleCount == 0 && menu.hasManualBagTrades()) {
                statusText = Component.translatable("gui.loottickets.prizes.manual_wildcard_status");
                statusColor = 0x996600;
            } else if (eligibleCount == 0) {
                statusText = Component.translatable("gui.loottickets.prizes.none_eligible");
                statusColor = 0xA02828;
            } else if (eligibleCount == 1) {
                statusText = Component.translatable("gui.loottickets.prizes.eligible_single");
                statusColor = 0x267326;
            } else {
                statusText = Component.translatable("gui.loottickets.prizes.eligible_multiple", eligibleCount);
                statusColor = 0x267326;
            }
        }
        int textWidth = this.font.width(statusText);
        guiGraphics.drawString(this.font, statusText, this.leftPos + (this.imageWidth - textWidth) / 2, this.topPos + 62, statusColor, false);
    }

    private void renderPrizeListPanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelLeft = getPrizePanelLeft();
        int panelTop = getPrizePanelTop();
        drawVanillaPanel(guiGraphics, panelLeft, panelTop, PRIZE_PANEL_WIDTH, this.imageHeight, true);

        // Header title
        guiGraphics.drawString(this.font, Component.translatable("gui.loottickets.prizes.list_header"),
            panelLeft + 7, panelTop + 6, 0x404040, false);

        // Toggle button: [All] / [Eligible]
        int btnX = panelLeft + TOGGLE_BTN_X_OFFSET;
        int btnY = panelTop + TOGGLE_BTN_Y_OFFSET;
        boolean toggleHovered = mouseX >= btnX && mouseX < btnX + TOGGLE_BTN_WIDTH
            && mouseY >= btnY && mouseY < btnY + TOGGLE_BTN_HEIGHT;
        int btnBg = showAllPrizes ? (toggleHovered ? 0xFF6B9C6B : 0xFF568556) : (toggleHovered ? 0xFFA8A8A8 : 0xFF8B8B8B);
        guiGraphics.fill(btnX, btnY, btnX + TOGGLE_BTN_WIDTH, btnY + TOGGLE_BTN_HEIGHT, 0xFF373737);
        guiGraphics.fill(btnX + 1, btnY + 1, btnX + TOGGLE_BTN_WIDTH - 1, btnY + TOGGLE_BTN_HEIGHT - 1, btnBg);
        Component toggleLabel = Component.translatable(showAllPrizes ? "gui.loottickets.prizes.filter_all" : "gui.loottickets.prizes.filter_eligible");
        int lblWidth = this.font.width(toggleLabel);
        guiGraphics.drawString(this.font, toggleLabel, btnX + (TOGGLE_BTN_WIDTH - lblWidth) / 2, btnY + 2, 0xFFFFFF, true);

        // List container recessed well
        int listX = panelLeft + TRADE_LIST_X_OFFSET;
        int listY = panelTop + TRADE_LIST_Y_OFFSET;
        guiGraphics.fill(listX - 1, listY - 1, listX + TRADE_ROW_WIDTH + 1, listY + SCROLLBAR_HEIGHT + 1, 0xFF373737);
        guiGraphics.fill(listX, listY, listX + TRADE_ROW_WIDTH, listY + SCROLLBAR_HEIGHT, 0xFF5A5A5A);

        List<Integer> visibleIndices = menu.getVisibleTradeIndices(showAllPrizes);
        List<PrizeTrade> allTrades = menu.getAllPrizeTrades();
        int maxScroll = Math.max(0, visibleIndices.size() - VISIBLE_TRADE_ROWS);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, maxScroll);

        if (visibleIndices.isEmpty()) {
            Component emptyLine1 = !menu.hasAnyPrizeInput()
                ? Component.translatable("gui.loottickets.prizes.empty_input")
                : Component.translatable("gui.loottickets.prizes.empty_matches");
            Component emptyLine2 = Component.translatable("gui.loottickets.prizes.click_all_hint");

            List<net.minecraft.util.FormattedCharSequence> lines1 = this.font.split(emptyLine1, TRADE_ROW_WIDTH - 8);
            int textY = listY + 42;
            for (var line : lines1) {
                int lw = this.font.width(line);
                guiGraphics.drawString(this.font, line, listX + (TRADE_ROW_WIDTH - lw) / 2, textY, 0xCCCCCC, true);
                textY += 10;
            }
            if (!showAllPrizes && !allTrades.isEmpty()) {
                textY += 6;
                List<net.minecraft.util.FormattedCharSequence> lines2 = this.font.split(emptyLine2, TRADE_ROW_WIDTH - 8);
                for (var line : lines2) {
                    int lw = this.font.width(line);
                    guiGraphics.drawString(this.font, line, listX + (TRADE_ROW_WIDTH - lw) / 2, textY, 0x99CCFF, true);
                    textY += 10;
                }
            }
        } else {
            List<ItemStack> inputs = menu.getPrizeInputStacks();
            int selectedIndex = menu.getSelectedTradeIndex();
            var registries = Minecraft.getInstance().level != null
                ? Minecraft.getInstance().level.registryAccess()
                : null;

            for (int row = 0; row < VISIBLE_TRADE_ROWS; row++) {
                int visiblePos = row + this.scrollOffset;
                if (visiblePos >= visibleIndices.size()) {
                    break;
                }

                int tradeIndex = visibleIndices.get(visiblePos);
                PrizeTrade trade = allTrades.get(tradeIndex);
                boolean affordable = trade.canAfford(inputs);
                boolean manualFromBag = !affordable && trade.needsManualTicketsFromBag(inputs);
                boolean selected = tradeIndex == selectedIndex;

                int rowX = listX;
                int rowY = listY + row * TRADE_ROW_HEIGHT;
                boolean hovered = mouseX >= rowX && mouseX < rowX + TRADE_ROW_WIDTH
                    && mouseY >= rowY && mouseY < rowY + TRADE_ROW_HEIGHT;

                int rowBg;
                if (selected) {
                    rowBg = affordable ? 0xFFB8CEB8 : (manualFromBag ? 0xFFC4AE72 : 0xFF9E8A8A);
                } else if (hovered) {
                    rowBg = affordable ? 0xFFB0B8C8 : (manualFromBag ? 0xFFBBA66E : 0xFF8C8C8C);
                } else {
                    rowBg = affordable ? 0xFF9C9C9C : (manualFromBag ? 0xFFA89460 : 0xFF757575);
                }

                int topBorder = selected ? 0xFFFFFF80 : (affordable ? 0xFFD8D8D8 : (manualFromBag ? 0xFFFFCC44 : 0xFF969696));
                int bottomBorder = selected ? 0xFFCCCC40 : 0xFF444444;

                guiGraphics.fill(rowX, rowY, rowX + TRADE_ROW_WIDTH, rowY + TRADE_ROW_HEIGHT, rowBg);
                guiGraphics.fill(rowX, rowY, rowX + TRADE_ROW_WIDTH, rowY + 1, topBorder);
                guiGraphics.fill(rowX, rowY, rowX + 1, rowY + TRADE_ROW_HEIGHT, topBorder);
                guiGraphics.fill(rowX, rowY + TRADE_ROW_HEIGHT - 1, rowX + TRADE_ROW_WIDTH, rowY + TRADE_ROW_HEIGHT, bottomBorder);
                guiGraphics.fill(rowX + TRADE_ROW_WIDTH - 1, rowY, rowX + TRADE_ROW_WIDTH, rowY + TRADE_ROW_HEIGHT, bottomBorder);

                // Render up to 2 cost icons on the left
                List<PrizeTrade.TicketCost> costs = trade.costs();
                int shownCosts = Math.min(2, costs.size());
                for (int c = 0; c < shownCosts; c++) {
                    PrizeTrade.TicketCost cost = costs.get(c);
                    int iconX = rowX + 3 + c * 19;
                    int iconY = rowY + 2;
                    ItemStack costStack = cost.createDisplayStack();
                    guiGraphics.renderFakeItem(costStack, iconX, iconY);
                    guiGraphics.renderItemDecorations(this.font, costStack, iconX, iconY, String.valueOf(cost.count()));
                }
                if (costs.size() > 2) {
                    guiGraphics.drawString(this.font, "+", rowX + 42, rowY + 6, 0xFFFFAA, true);
                }

                // Small arrow (+ '!' indicator if Ticket Bag holds matching tickets for a wildcard cost)
                int arrowColor = affordable ? 0xFF2B6E2B : (manualFromBag ? 0xFF996600 : 0xFF9E3030);
                guiGraphics.drawString(this.font, "->", rowX + 53, rowY + 6, arrowColor, false);
                if (manualFromBag) {
                    guiGraphics.drawString(this.font, "!", rowX + 67, rowY + 6, 0xFFFFCC33, true);
                }

                // Prize output item on the right
                if (registries != null) {
                    ItemStack outputStack = trade.createOutputStack(registries);
                    int outIconX = rowX + 77;
                    int outIconY = rowY + 2;
                    guiGraphics.renderFakeItem(outputStack, outIconX, outIconY);
                    guiGraphics.renderItemDecorations(this.font, outputStack, outIconX, outIconY);
                }
            }
        }

        // Scrollbar track & thumb
        int sbX = panelLeft + SCROLLBAR_X_OFFSET;
        int sbY = listY;
        guiGraphics.fill(sbX, sbY, sbX + SCROLLBAR_WIDTH, sbY + SCROLLBAR_HEIGHT, 0xFF373737);
        guiGraphics.fill(sbX + 1, sbY + 1, sbX + SCROLLBAR_WIDTH - 1, sbY + SCROLLBAR_HEIGHT - 1, 0xFF555555);

        if (maxScroll > 0) {
            int thumbHeight = Math.max(18, (int) ((float) VISIBLE_TRADE_ROWS / visibleIndices.size() * SCROLLBAR_HEIGHT));
            int thumbY = sbY + (int) ((float) this.scrollOffset / maxScroll * (SCROLLBAR_HEIGHT - thumbHeight));
            guiGraphics.fill(sbX, thumbY, sbX + SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xFFC6C6C6);
            guiGraphics.fill(sbX, thumbY, sbX + SCROLLBAR_WIDTH, thumbY + 1, 0xFFFFFFFF);
            guiGraphics.fill(sbX, thumbY + thumbHeight - 1, sbX + SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xFF555555);
        } else {
            guiGraphics.fill(sbX + 1, sbY + 1, sbX + SCROLLBAR_WIDTH - 1, sbY + 18, 0xFF808080);
        }
    }

    private void renderPrizeGhostPreview(GuiGraphics guiGraphics) {
        PrizeTrade selected = menu.getSelectedPrizeTrade();
        if (selected == null || selected.canAfford(menu.getPrizeInputStacks())) {
            return;
        }
        if (Minecraft.getInstance().level == null) {
            return;
        }
        ItemStack ghost = selected.createOutputStack(Minecraft.getInstance().level.registryAccess());
        if (ghost.isEmpty()) {
            return;
        }
        int x = this.leftPos + RedemptionCenterMenu.PRIZE_OUTPUT_SLOT_X;
        int y = this.topPos + RedemptionCenterMenu.PRIZE_OUTPUT_SLOT_Y;
        guiGraphics.renderFakeItem(ghost, x, y);
        guiGraphics.renderItemDecorations(this.font, ghost, x, y);
        RenderSystem.disableDepthTest();
        guiGraphics.fill(x, y, x + 16, y + 16, 0x70552222);
        RenderSystem.enableDepthTest();
    }

    private boolean renderPrizePanelTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelLeft = getPrizePanelLeft();
        int panelTop = getPrizePanelTop();

        // Toggle button tooltip
        int btnX = panelLeft + TOGGLE_BTN_X_OFFSET;
        int btnY = panelTop + TOGGLE_BTN_Y_OFFSET;
        if (mouseX >= btnX && mouseX < btnX + TOGGLE_BTN_WIDTH && mouseY >= btnY && mouseY < btnY + TOGGLE_BTN_HEIGHT) {
            Component tip = Component.translatable(showAllPrizes
                ? "gui.loottickets.prizes.filter_all.tooltip"
                : "gui.loottickets.prizes.filter_eligible.tooltip");
            guiGraphics.renderTooltip(this.font, tip, mouseX, mouseY);
            return true;
        }

        // Ghost output slot tooltip when unaffordable
        PrizeTrade selected = menu.getSelectedPrizeTrade();
        int outX = this.leftPos + RedemptionCenterMenu.PRIZE_OUTPUT_SLOT_X;
        int outY = this.topPos + RedemptionCenterMenu.PRIZE_OUTPUT_SLOT_Y;
        if (selected != null && !selected.canAfford(menu.getPrizeInputStacks())
                && mouseX >= outX && mouseX < outX + 16 && mouseY >= outY && mouseY < outY + 16
                && Minecraft.getInstance().level != null) {
            if (selected.isPreviewOnly()) {
                guiGraphics.renderTooltip(this.font, buildSpawnerPreviewTooltip(selected), Optional.empty(), mouseX, mouseY);
                return true;
            }
            ItemStack ghost = selected.createOutputStack(Minecraft.getInstance().level.registryAccess());
            if (!ghost.isEmpty()) {
                List<Component> lines = new ArrayList<>();
                lines.add(ghost.getHoverName());
                lines.add(Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY));
                appendCostTooltipLines(lines, selected, menu.getPrizeInputStacks());
                guiGraphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
                return true;
            }
        }

        // Trade list row tooltips
        int listX = panelLeft + TRADE_LIST_X_OFFSET;
        int listY = panelTop + TRADE_LIST_Y_OFFSET;
        if (mouseX < listX || mouseX >= listX + TRADE_ROW_WIDTH
                || mouseY < listY || mouseY >= listY + SCROLLBAR_HEIGHT) {
            return false;
        }

        int row = (mouseY - listY) / TRADE_ROW_HEIGHT;
        List<Integer> visibleIndices = menu.getVisibleTradeIndices(showAllPrizes);
        int visiblePos = row + this.scrollOffset;
        if (visiblePos < 0 || visiblePos >= visibleIndices.size()) {
            return false;
        }

        PrizeTrade trade = menu.getAllPrizeTrades().get(visibleIndices.get(visiblePos));
        if (trade.isPreviewOnly()) {
            guiGraphics.renderTooltip(this.font, buildSpawnerPreviewTooltip(trade), Optional.empty(), mouseX, mouseY);
            return true;
        }

        int localX = mouseX - listX;

        // Hovering output item icon -> show full vanilla item tooltip!
        if (localX >= 75 && localX <= 95 && Minecraft.getInstance().level != null) {
            ItemStack outputStack = trade.createOutputStack(Minecraft.getInstance().level.registryAccess());
            if (!outputStack.isEmpty()) {
                guiGraphics.renderTooltip(this.font, outputStack, mouseX, mouseY);
                return true;
            }
        }

        // Hovering cost side or arrow -> show detailed cost breakdown with how many matching tickets/items you have
        List<Component> lines = new ArrayList<>();
        if (Minecraft.getInstance().level != null) {
            ItemStack outputStack = trade.createOutputStack(Minecraft.getInstance().level.registryAccess());
            if (!outputStack.isEmpty()) {
                String prefix = outputStack.getCount() > 1 ? outputStack.getCount() + "x " : "";
                lines.add(Component.literal(prefix).withStyle(ChatFormatting.GOLD)
                    .append(outputStack.getHoverName().copy().withStyle(ChatFormatting.GOLD)));
            }
        }
        lines.add(Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY));
        appendCostTooltipLines(lines, trade, menu.getPrizeInputStacks());
        guiGraphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
        return true;
    }

    private List<Component> buildSpawnerPreviewTooltip(PrizeTrade trade) {
        int costCount = trade.costs().isEmpty() ? menu.getSpawnerTradeCost() : trade.costs().get(0).count();
        return List.of(
            Component.translatable("gui.loottickets.prizes.spawner_preview.title").withStyle(ChatFormatting.GOLD),
            Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY),
            Component.translatable("gui.loottickets.prizes.spawner_preview.cost", costCount).withStyle(ChatFormatting.LIGHT_PURPLE),
            Component.translatable("gui.loottickets.prizes.spawner_preview.hint").withStyle(ChatFormatting.GRAY)
        );
    }

    private void appendCostTooltipLines(List<Component> lines, PrizeTrade trade, List<ItemStack> inputs) {
        boolean showManualWarning = false;
        for (PrizeTrade.TicketCost cost : trade.costs()) {
            if (cost.isWildcard()) {
                int directHave = PrizeTrade.countMatchingDirectTickets(cost, inputs);
                int bagHave = PrizeTrade.countMatchingUnlockedBagTickets(cost, inputs);
                if (directHave >= cost.count()) {
                    lines.add(Component.literal(" - " + cost.count() + "x ")
                        .withStyle(ChatFormatting.GREEN)
                        .append(cost.getDisplayName().copy().withStyle(ChatFormatting.GREEN))
                        .append(Component.literal(" (" + directHave + "/" + cost.count() + ")").withStyle(ChatFormatting.DARK_GRAY)));
                } else if (directHave + bagHave >= cost.count()) {
                    showManualWarning = true;
                    lines.add(Component.literal(" - " + cost.count() + "x ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(cost.getDisplayName().copy().withStyle(ChatFormatting.GOLD))
                        .append(Component.literal(" (" + directHave + "/" + cost.count() + " loose; " + bagHave + " in bag)")
                            .withStyle(ChatFormatting.YELLOW)));
                } else {
                    String extra = bagHave > 0 ? "; " + bagHave + " in bag" : "";
                    lines.add(Component.literal(" - " + cost.count() + "x ")
                        .withStyle(ChatFormatting.RED)
                        .append(cost.getDisplayName().copy().withStyle(ChatFormatting.RED))
                        .append(Component.literal(" (" + directHave + "/" + cost.count() + extra + ")")
                            .withStyle(ChatFormatting.DARK_GRAY)));
                }
            } else {
                int have = PrizeTrade.countMatchingTickets(cost, inputs);
                ChatFormatting color = have >= cost.count() ? ChatFormatting.GREEN : ChatFormatting.RED;
                lines.add(Component.literal(" - " + cost.count() + "x ")
                    .withStyle(color)
                    .append(cost.getDisplayName().copy().withStyle(color))
                    .append(Component.literal(" (" + have + "/" + cost.count() + ")").withStyle(ChatFormatting.DARK_GRAY)));
            }
        }
        if (showManualWarning) {
            lines.add(Component.translatable("gui.loottickets.prizes.manual_wildcard_warning")
                .withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.isPrizeTabEnabled()) {
            // Check Redeem tab click
            int tab0X = this.leftPos + 4;
            int tabY = this.topPos - TAB_HEIGHT + 3;
            if (mouseX >= tab0X && mouseX < tab0X + TAB_WIDTH && mouseY >= tabY && mouseY < this.topPos) {
                if (menu.getActiveTab() != RedemptionCenterMenu.TAB_REDEEM) {
                    switchTab(RedemptionCenterMenu.TAB_REDEEM);
                }
                return true;
            }

            // Check Prizes tab click
            int tab1X = this.leftPos + 4 + TAB_WIDTH + TAB_GAP;
            if (mouseX >= tab1X && mouseX < tab1X + TAB_WIDTH && mouseY >= tabY && mouseY < this.topPos) {
                if (menu.getActiveTab() != RedemptionCenterMenu.TAB_PRIZES) {
                    switchTab(RedemptionCenterMenu.TAB_PRIZES);
                }
                return true;
            }
        }

        if (button == 0 && !isPrizesTabActive()) {
            int panelX = getBagScopePanelLeft();
            int panelY = getBagScopePanelTop();
            List<TicketBagItem.Category> categories = TicketBagItem.Category.redeemableCategories();
            for (int i = 0; i < categories.size(); i++) {
                TicketBagItem.Category category = categories.get(i);
                int rx = panelX + 5;
                int ry = panelY + BAG_SCOPE_HEADER_H + i * BAG_SCOPE_ROW_H;
                int rw = BAG_SCOPE_PANEL_WIDTH - 10;
                int rh = 12;
                if (mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh) {
                    toggleBagCategory(category.pageIndex);
                    return true;
                }
            }
        }

        if (button == 0 && isPrizesTabActive()) {
            int panelLeft = getPrizePanelLeft();
            int panelTop = getPrizePanelTop();

            // Toggle [All] / [Eligible] button
            int btnX = panelLeft + TOGGLE_BTN_X_OFFSET;
            int btnY = panelTop + TOGGLE_BTN_Y_OFFSET;
            if (mouseX >= btnX && mouseX < btnX + TOGGLE_BTN_WIDTH && mouseY >= btnY && mouseY < btnY + TOGGLE_BTN_HEIGHT) {
                this.showAllPrizes = !this.showAllPrizes;
                this.scrollOffset = 0;
                playClickSound();
                return true;
            }

            // Scrollbar click
            int sbX = panelLeft + SCROLLBAR_X_OFFSET;
            int sbY = panelTop + TRADE_LIST_Y_OFFSET;
            if (mouseX >= sbX && mouseX < sbX + SCROLLBAR_WIDTH && mouseY >= sbY && mouseY < sbY + SCROLLBAR_HEIGHT) {
                this.isDraggingScrollbar = true;
                updateScrollFromMouse(mouseY);
                return true;
            }

            // Trade row click
            int listX = panelLeft + TRADE_LIST_X_OFFSET;
            int listY = panelTop + TRADE_LIST_Y_OFFSET;
            if (mouseX >= listX && mouseX < listX + TRADE_ROW_WIDTH
                    && mouseY >= listY && mouseY < listY + SCROLLBAR_HEIGHT) {
                int row = (int) ((mouseY - listY) / TRADE_ROW_HEIGHT);
                List<Integer> visibleIndices = menu.getVisibleTradeIndices(showAllPrizes);
                int visiblePos = row + this.scrollOffset;
                if (visiblePos >= 0 && visiblePos < visibleIndices.size()) {
                    int tradeIndex = visibleIndices.get(visiblePos);
                    selectTrade(tradeIndex);
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.isDraggingScrollbar && isPrizesTabActive()) {
            updateScrollFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.isDraggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isPrizesTabActive()) {
            int panelLeft = getPrizePanelLeft();
            int panelTop = getPrizePanelTop();
            if (mouseX >= panelLeft && mouseX < panelLeft + PRIZE_PANEL_WIDTH
                    && mouseY >= panelTop && mouseY < panelTop + this.imageHeight) {
                List<Integer> visibleIndices = menu.getVisibleTradeIndices(showAllPrizes);
                int maxScroll = Math.max(0, visibleIndices.size() - VISIBLE_TRADE_ROWS);
                if (maxScroll > 0) {
                    this.scrollOffset = Mth.clamp(this.scrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        // Don't treat clicks on the top tabs as clicking outside
        if (menu.isPrizeTabEnabled()) {
            int tabsRight = guiLeft + 4 + TAB_WIDTH * 2 + TAB_GAP;
            if (mouseX >= guiLeft + 4 && mouseX < tabsRight
                    && mouseY >= guiTop - TAB_HEIGHT + 3 && mouseY < guiTop) {
                return false;
            }
        }
        // Don't treat clicks on the left side panel as clicking outside
        if (isPrizesTabActive()) {
            int panelLeft = getPrizePanelLeft();
            if (mouseX >= panelLeft && mouseX < guiLeft + 2
                    && mouseY >= guiTop && mouseY < guiTop + this.imageHeight) {
                return false;
            }
        } else {
            int panelLeft = getBagScopePanelLeft();
            if (mouseX >= panelLeft && mouseX < guiLeft + 2
                    && mouseY >= guiTop && mouseY < guiTop + getBagScopePanelHeight()) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    private void toggleBagCategory(int categoryPageIndex) {
        menu.toggleBagRedeemCategory(categoryPageIndex);
        PacketDistributor.sendToServer(new RedemptionCenterActionPayload(
            menu.containerId, RedemptionCenterActionPayload.ACTION_TOGGLE_BAG_CATEGORY, categoryPageIndex
        ));
        playClickSound();
    }

    private void updateScrollFromMouse(double mouseY) {
        List<Integer> visibleIndices = menu.getVisibleTradeIndices(showAllPrizes);
        int maxScroll = Math.max(0, visibleIndices.size() - VISIBLE_TRADE_ROWS);
        if (maxScroll <= 0) {
            this.scrollOffset = 0;
            return;
        }
        int sbY = getPrizePanelTop() + TRADE_LIST_Y_OFFSET;
        float progress = (float) (mouseY - sbY) / (float) SCROLLBAR_HEIGHT;
        this.scrollOffset = Mth.clamp(Math.round(progress * maxScroll), 0, maxScroll);
    }

    private void switchTab(int tab) {
        menu.setActiveTab(tab);
        PacketDistributor.sendToServer(new RedemptionCenterActionPayload(
            menu.containerId, RedemptionCenterActionPayload.ACTION_SWITCH_TAB, tab
        ));
        playClickSound();
    }

    private void selectTrade(int tradeIndex) {
        menu.selectPrizeTrade(tradeIndex);
        PacketDistributor.sendToServer(new RedemptionCenterActionPayload(
            menu.containerId, RedemptionCenterActionPayload.ACTION_SELECT_TRADE, tradeIndex
        ));
        playClickSound();
    }

    private void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void drawVanillaPanel(GuiGraphics guiGraphics, int x, int y, int width, int height, boolean drawBottomBorder) {
        // Outer black frame
        guiGraphics.fill(x + 1, y, x + width - 1, y + 1, 0xFF000000);
        guiGraphics.fill(x, y + 1, x + 1, y + height - (drawBottomBorder ? 1 : 0), 0xFF000000);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height - (drawBottomBorder ? 1 : 0), 0xFF000000);
        if (drawBottomBorder) {
            guiGraphics.fill(x + 1, y + height - 1, x + width - 1, y + height, 0xFF000000);
        }

        // Main gray body
        guiGraphics.fill(x + 1, y + 1, x + width - 1, y + height - (drawBottomBorder ? 1 : 0), 0xFFC6C6C6);

        // Top & left bright bevel
        guiGraphics.fill(x + 1, y + 1, x + width - 2, y + 3, 0xFFFFFFFF);
        guiGraphics.fill(x + 1, y + 1, x + 3, y + height - (drawBottomBorder ? 2 : 0), 0xFFFFFFFF);

        // Right & bottom dark bevel
        guiGraphics.fill(x + width - 3, y + 2, x + width - 1, y + height - (drawBottomBorder ? 1 : 0), 0xFF555555);
        if (drawBottomBorder) {
            guiGraphics.fill(x + 2, y + height - 3, x + width - 1, y + height - 1, 0xFF555555);
        }
    }

    private void drawSlotBox(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        guiGraphics.fill(x, y, x + width, y + height, 0xFF8B8B8B);
        // Dark top & left inner bevel
        guiGraphics.fill(x, y, x + width - 1, y + 1, 0xFF373737);
        guiGraphics.fill(x, y, x + 1, y + height - 1, 0xFF373737);
        // Bright bottom & right inner bevel
        guiGraphics.fill(x + 1, y + height - 1, x + width, y + height, 0xFFFFFFFF);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height, 0xFFFFFFFF);
    }

    private void drawTradeArrow(GuiGraphics guiGraphics, int x, int y, boolean active, boolean blocked) {
        int arrowColor = active ? 0xFF3A7D3A : 0xFF8B8B8B;
        // Shaft
        guiGraphics.fill(x, y + 4, x + 16, y + 8, arrowColor);
        // Arrowhead
        guiGraphics.fill(x + 16, y + 1, x + 18, y + 11, arrowColor);
        guiGraphics.fill(x + 18, y + 2, x + 20, y + 10, arrowColor);
        guiGraphics.fill(x + 20, y + 3, x + 22, y + 9, arrowColor);
        guiGraphics.fill(x + 22, y + 4, x + 24, y + 8, arrowColor);
        guiGraphics.fill(x + 24, y + 5, x + 25, y + 7, arrowColor);

        if (blocked) {
            // Crisp red X over the arrow
            for (int i = 0; i < 9; i++) {
                guiGraphics.fill(x + 7 + i, y + 1 + i, x + 9 + i, y + 3 + i, 0xFFCC2222);
                guiGraphics.fill(x + 15 - i, y + 1 + i, x + 17 - i, y + 3 + i, 0xFFCC2222);
            }
        }
    }

    private void blitNoDepth(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height) {
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        Matrix4f matrix = guiGraphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, x, y, 0).setUv(0, 0);
        buffer.addVertex(matrix, x, y + height, 0).setUv(0, 1);
        buffer.addVertex(matrix, x + width, y + height, 0).setUv(1, 1);
        buffer.addVertex(matrix, x + width, y, 0).setUv(1, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableDepthTest();
    }
}
