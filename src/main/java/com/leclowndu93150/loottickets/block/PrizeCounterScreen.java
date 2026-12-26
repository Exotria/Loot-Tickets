package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.network.PrizeCounterActionPayload;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.mojang.blaze3d.systems.RenderSystem;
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
public class PrizeCounterScreen extends AbstractContainerScreen<PrizeCounterMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation TICKET_SLOT_OVERLAY =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/gui/ticket_slot_overlay.png");

    // Left villager-style prize list panel (widened to show up to 3 cost icons + overflow '+')
    private static final int PRIZE_PANEL_WIDTH = 132;
    private static final int VISIBLE_TRADE_ROWS = 8;
    private static final int TRADE_ROW_WIDTH = 112;
    private static final int TRADE_ROW_HEIGHT = 20;
    private static final int TRADE_LIST_X_OFFSET = 6;
    private static final int TRADE_LIST_Y_OFFSET = 20;
    private static final int SCROLLBAR_X_OFFSET = 121;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int SCROLLBAR_HEIGHT = VISIBLE_TRADE_ROWS * TRADE_ROW_HEIGHT;
    private static final int TOGGLE_BTN_X_OFFSET = 82;
    private static final int TOGGLE_BTN_Y_OFFSET = 4;
    private static final int TOGGLE_BTN_WIDTH = 44;
    private static final int TOGGLE_BTN_HEIGHT = 12;

    private boolean showAllPrizes = false;
    private int scrollOffset = 0;
    private boolean isDraggingScrollbar = false;

    public PrizeCounterScreen(PrizeCounterMenu menu, Inventory inventory, Component component) {
        super(menu, inventory, component);
        this.imageWidth = 176;
        this.imageHeight = 184;
        this.titleLabelY = 6;
        this.inventoryLabelY = 91;
    }

    private int getPrizePanelLeft() {
        return this.leftPos - PRIZE_PANEL_WIDTH + 2;
    }

    private int getPrizePanelTop() {
        return this.topPos;
    }

    public List<Rect2i> getExtraGuiAreas() {
        return List.of(new Rect2i(
            getPrizePanelLeft(),
            getPrizePanelTop(),
            PRIZE_PANEL_WIDTH,
            this.imageHeight
        ));
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderPrizeGhostPreview(guiGraphics);
        if (!renderPrizePanelTooltips(guiGraphics, mouseX, mouseY)) {
            this.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        renderPrizeListPanel(guiGraphics, mouseX, mouseY);
        renderMainPanel(guiGraphics);
    }

    private void renderMainPanel(GuiGraphics guiGraphics) {
        // Bottom player inventory section from vanilla texture
        guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos + 88, 0, 126, this.imageWidth, 96);

        // Top section background
        int topHeight = 91;
        drawVanillaPanel(guiGraphics, this.leftPos, this.topPos, this.imageWidth, topHeight, false);
        // Blend cleanly into the inventory section below
        guiGraphics.fill(this.leftPos + 3, this.topPos + topHeight - 3, this.leftPos + this.imageWidth - 3, this.topPos + topHeight + 2, 0xFFC6C6C6);

        // 3x3 Input slots
        for (int i = 0; i < PrizeCounterMenu.PRIZE_INPUT_COUNT; i++) {
            int inX = this.leftPos + PrizeCounterMenu.INPUT_SLOT_X[i] - 1;
            int inY = this.topPos + PrizeCounterMenu.INPUT_SLOT_Y[i] - 1;
            drawSlotBox(guiGraphics, inX, inY, 18, 18);
            if (i == 0 && menu.getInputStack(0).isEmpty()) {
                guiGraphics.blit(TICKET_SLOT_OVERLAY, inX + 1, inY + 1, 0, 0, 16, 16, 16, 16);
            }
        }

        // Large Result Output slot bevel (26x26)
        int outX = this.leftPos + PrizeCounterMenu.PRIZE_OUTPUT_SLOT_X - 5;
        int outY = this.topPos + PrizeCounterMenu.PRIZE_OUTPUT_SLOT_Y - 5;
        drawSlotBox(guiGraphics, outX, outY, 26, 26);

        // Trade arrow between 3x3 inputs and output
        PrizeTrade selected = menu.getSelectedPrizeTrade();
        List<ItemStack> inputs = menu.getPrizeInputStacks();
        boolean canAffordSelected = selected != null && selected.canAfford(inputs);
        boolean blockedArrow = selected != null && !canAffordSelected;
        drawTradeArrow(guiGraphics, this.leftPos + 80, this.topPos + 38, canAffordSelected, blockedArrow);

        // Status hint line below the 3x3 input grid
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
        guiGraphics.drawString(this.font, statusText, this.leftPos + (this.imageWidth - textWidth) / 2, this.topPos + 77, statusColor, false);
    }

    private void renderPrizeListPanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelLeft = getPrizePanelLeft();
        int panelTop = getPrizePanelTop();
        drawVanillaPanel(guiGraphics, panelLeft, panelTop, PRIZE_PANEL_WIDTH, this.imageHeight, true);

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

        // Recessed trade list well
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

            List<FormattedCharSequence> lines1 = this.font.split(emptyLine1, TRADE_ROW_WIDTH - 8);
            int textY = listY + 42;
            for (var line : lines1) {
                int lw = this.font.width(line);
                guiGraphics.drawString(this.font, line, listX + (TRADE_ROW_WIDTH - lw) / 2, textY, 0xCCCCCC, true);
                textY += 10;
            }
            if (!showAllPrizes && !allTrades.isEmpty()) {
                textY += 6;
                List<FormattedCharSequence> lines2 = this.font.split(emptyLine2, TRADE_ROW_WIDTH - 8);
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

                // Render up to 3 cost icons on the left
                List<PrizeTrade.TicketCost> costs = trade.costs();
                int shownCosts = Math.min(3, costs.size());
                for (int c = 0; c < shownCosts; c++) {
                    PrizeTrade.TicketCost cost = costs.get(c);
                    int iconX = rowX + 3 + c * 18;
                    int iconY = rowY + 2;
                    ItemStack costStack = cost.createDisplayStack();
                    guiGraphics.renderFakeItem(costStack, iconX, iconY);
                    guiGraphics.renderItemDecorations(this.font, costStack, iconX, iconY, String.valueOf(cost.count()));
                }
                if (costs.size() > 3) {
                    guiGraphics.drawString(this.font, "+", rowX + 58, rowY + 6, 0xFFFFAA, true);
                }

                // Small arrow (+ '!' indicator if Ticket Bag holds matching tickets for a wildcard cost)
                int arrowColor = affordable ? 0xFF2B6E2B : (manualFromBag ? 0xFF996600 : 0xFF9E3030);
                guiGraphics.drawString(this.font, "->", rowX + 69, rowY + 6, arrowColor, false);
                if (manualFromBag) {
                    guiGraphics.drawString(this.font, "!", rowX + 83, rowY + 6, 0xFFFFCC33, true);
                }

                // Prize output item on the right
                if (registries != null) {
                    ItemStack outputStack = trade.createOutputStack(registries, inputs);
                    int outIconX = rowX + 91;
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
        List<ItemStack> inputs = menu.getPrizeInputStacks();
        if (selected == null || selected.canAfford(inputs) || Minecraft.getInstance().level == null) {
            return;
        }
        ItemStack ghost = selected.createOutputStack(Minecraft.getInstance().level.registryAccess(), inputs);
        if (ghost.isEmpty()) {
            return;
        }
        int x = this.leftPos + PrizeCounterMenu.PRIZE_OUTPUT_SLOT_X;
        int y = this.topPos + PrizeCounterMenu.PRIZE_OUTPUT_SLOT_Y;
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
        List<ItemStack> inputs = menu.getPrizeInputStacks();
        int outX = this.leftPos + PrizeCounterMenu.PRIZE_OUTPUT_SLOT_X;
        int outY = this.topPos + PrizeCounterMenu.PRIZE_OUTPUT_SLOT_Y;
        if (selected != null && !selected.canAfford(inputs)
                && mouseX >= outX && mouseX < outX + 16 && mouseY >= outY && mouseY < outY + 16
                && Minecraft.getInstance().level != null) {
            if (selected.isPreviewOnly()) {
                guiGraphics.renderTooltip(this.font, buildPreviewTooltip(selected), Optional.empty(), mouseX, mouseY);
                return true;
            }
            ItemStack ghost = selected.createOutputStack(Minecraft.getInstance().level.registryAccess(), inputs);
            if (!ghost.isEmpty()) {
                List<Component> lines = new ArrayList<>();
                lines.add(ghost.getHoverName());
                lines.add(Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY));
                appendCostTooltipLines(lines, selected, inputs);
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
            guiGraphics.renderTooltip(this.font, buildPreviewTooltip(trade), Optional.empty(), mouseX, mouseY);
            return true;
        }

        int localX = mouseX - listX;
        if (localX >= 89 && localX <= 110 && Minecraft.getInstance().level != null) {
            ItemStack outputStack = trade.createOutputStack(Minecraft.getInstance().level.registryAccess(), inputs);
            if (!outputStack.isEmpty()) {
                guiGraphics.renderTooltip(this.font, outputStack, mouseX, mouseY);
                return true;
            }
        }

        List<Component> lines = new ArrayList<>();
        if (Minecraft.getInstance().level != null) {
            ItemStack outputStack = trade.createOutputStack(Minecraft.getInstance().level.registryAccess(), inputs);
            if (!outputStack.isEmpty()) {
                String prefix = outputStack.getCount() > 1 ? outputStack.getCount() + "x " : "";
                lines.add(Component.literal(prefix).withStyle(ChatFormatting.GOLD)
                    .append(outputStack.getHoverName().copy().withStyle(ChatFormatting.GOLD)));
            }
        }
        lines.add(Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY));
        appendCostTooltipLines(lines, trade, inputs);
        guiGraphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
        return true;
    }

    private List<Component> buildPreviewTooltip(PrizeTrade trade) {
        return switch (trade.output().type()) {
            case MOB_SPAWNER_TICKET_PREVIEW -> {
                int costCount = trade.costs().isEmpty() ? menu.getMobToSpawnerCost() : trade.costs().get(0).count();
                yield List.of(
                    Component.translatable("gui.loottickets.prizes.mob_spawner_preview.title").withStyle(ChatFormatting.GOLD),
                    Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.loottickets.prizes.mob_spawner_preview.cost", costCount).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("gui.loottickets.prizes.mob_spawner_preview.hint").withStyle(ChatFormatting.GRAY)
                );
            }
            case STRUCTURE_BLOCK_BAG_PREVIEW -> List.of(
                Component.translatable("gui.loottickets.prizes.structure_bag_preview.title").withStyle(ChatFormatting.GOLD),
                Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.loottickets.prizes.structure_bag_preview.cost").withStyle(ChatFormatting.AQUA),
                Component.translatable("gui.loottickets.prizes.structure_bag_preview.hint").withStyle(ChatFormatting.GRAY)
            );
            default -> {
                int costCount = trade.costs().isEmpty() ? menu.getSpawnerTradeCost() : trade.costs().get(0).count();
                yield List.of(
                    Component.translatable("gui.loottickets.prizes.spawner_preview.title").withStyle(ChatFormatting.GOLD),
                    Component.translatable("gui.loottickets.prizes.requires").withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.loottickets.prizes.spawner_preview.cost", costCount).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("gui.loottickets.prizes.spawner_preview.hint").withStyle(ChatFormatting.GRAY)
                );
            }
        };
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
        if (button == 0) {
            int panelLeft = getPrizePanelLeft();
            int panelTop = getPrizePanelTop();

            int btnX = panelLeft + TOGGLE_BTN_X_OFFSET;
            int btnY = panelTop + TOGGLE_BTN_Y_OFFSET;
            if (mouseX >= btnX && mouseX < btnX + TOGGLE_BTN_WIDTH && mouseY >= btnY && mouseY < btnY + TOGGLE_BTN_HEIGHT) {
                this.showAllPrizes = !this.showAllPrizes;
                this.scrollOffset = 0;
                playClickSound();
                return true;
            }

            int sbX = panelLeft + SCROLLBAR_X_OFFSET;
            int sbY = panelTop + TRADE_LIST_Y_OFFSET;
            if (mouseX >= sbX && mouseX < sbX + SCROLLBAR_WIDTH && mouseY >= sbY && mouseY < sbY + SCROLLBAR_HEIGHT) {
                this.isDraggingScrollbar = true;
                updateScrollFromMouse(mouseY);
                return true;
            }

            int listX = panelLeft + TRADE_LIST_X_OFFSET;
            int listY = panelTop + TRADE_LIST_Y_OFFSET;
            if (mouseX >= listX && mouseX < listX + TRADE_ROW_WIDTH
                    && mouseY >= listY && mouseY < listY + SCROLLBAR_HEIGHT) {
                int row = (int) ((mouseY - listY) / TRADE_ROW_HEIGHT);
                List<Integer> visibleIndices = menu.getVisibleTradeIndices(showAllPrizes);
                int visiblePos = row + this.scrollOffset;
                if (visiblePos >= 0 && visiblePos < visibleIndices.size()) {
                    selectTrade(visibleIndices.get(visiblePos));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.isDraggingScrollbar) {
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
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        int panelLeft = getPrizePanelLeft();
        if (mouseX >= panelLeft && mouseX < guiLeft + 2
                && mouseY >= guiTop && mouseY < guiTop + this.imageHeight) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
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

    private void selectTrade(int tradeIndex) {
        menu.selectPrizeTrade(tradeIndex);
        PacketDistributor.sendToServer(new PrizeCounterActionPayload(menu.containerId, tradeIndex));
        playClickSound();
    }

    private void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void drawVanillaPanel(GuiGraphics guiGraphics, int x, int y, int width, int height, boolean drawBottomBorder) {
        guiGraphics.fill(x + 1, y, x + width - 1, y + 1, 0xFF000000);
        guiGraphics.fill(x, y + 1, x + 1, y + height - (drawBottomBorder ? 1 : 0), 0xFF000000);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height - (drawBottomBorder ? 1 : 0), 0xFF000000);
        if (drawBottomBorder) {
            guiGraphics.fill(x + 1, y + height - 1, x + width - 1, y + height, 0xFF000000);
        }

        guiGraphics.fill(x + 1, y + 1, x + width - 1, y + height - (drawBottomBorder ? 1 : 0), 0xFFC6C6C6);
        guiGraphics.fill(x + 1, y + 1, x + width - 2, y + 3, 0xFFFFFFFF);
        guiGraphics.fill(x + 1, y + 1, x + 3, y + height - (drawBottomBorder ? 2 : 0), 0xFFFFFFFF);
        guiGraphics.fill(x + width - 3, y + 2, x + width - 1, y + height - (drawBottomBorder ? 1 : 0), 0xFF555555);
        if (drawBottomBorder) {
            guiGraphics.fill(x + 2, y + height - 3, x + width - 1, y + height - 1, 0xFF555555);
        }
    }

    private void drawSlotBox(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        guiGraphics.fill(x, y, x + width, y + height, 0xFF8B8B8B);
        guiGraphics.fill(x, y, x + width - 1, y + 1, 0xFF373737);
        guiGraphics.fill(x, y, x + 1, y + height - 1, 0xFF373737);
        guiGraphics.fill(x + 1, y + height - 1, x + width, y + height, 0xFFFFFFFF);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height, 0xFFFFFFFF);
    }

    private void drawTradeArrow(GuiGraphics guiGraphics, int x, int y, boolean active, boolean blocked) {
        int arrowColor = active ? 0xFF3A7D3A : 0xFF8B8B8B;
        guiGraphics.fill(x, y + 4, x + 16, y + 8, arrowColor);
        guiGraphics.fill(x + 16, y + 1, x + 18, y + 11, arrowColor);
        guiGraphics.fill(x + 18, y + 2, x + 20, y + 10, arrowColor);
        guiGraphics.fill(x + 20, y + 3, x + 22, y + 9, arrowColor);
        guiGraphics.fill(x + 22, y + 4, x + 24, y + 8, arrowColor);
        guiGraphics.fill(x + 24, y + 5, x + 25, y + 7, arrowColor);

        if (blocked) {
            for (int i = 0; i < 9; i++) {
                guiGraphics.fill(x + 7 + i, y + 1 + i, x + 9 + i, y + 3 + i, 0xFFCC2222);
                guiGraphics.fill(x + 15 - i, y + 1 + i, x + 17 - i, y + 3 + i, 0xFFCC2222);
            }
        }
    }
}
