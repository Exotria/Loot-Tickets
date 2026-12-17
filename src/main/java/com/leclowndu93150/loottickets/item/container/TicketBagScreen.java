package com.leclowndu93150.loottickets.item.container;

import com.leclowndu93150.loottickets.item.TicketBagItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class TicketBagScreen extends AbstractContainerScreen<TicketBagMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    // Three top category tabs flush across the 176px chest width: 56 + 2 + 46 + 2 + 70 = 176
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_GAP = 2;
    private static final int[] TAB_WIDTHS = {56, 46, 70};

    private final ItemStack[] tabIcons = {
        new ItemStack(Items.CHEST),
        new ItemStack(Items.ZOMBIE_HEAD),
        new ItemStack(Items.SPAWNER)
    };

    public TicketBagScreen(TicketBagMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageHeight = 222;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    public List<Rect2i> getExtraGuiAreas() {
        return List.of(new Rect2i(
            this.leftPos,
            getContainerTop() - TAB_HEIGHT + 3,
            this.imageWidth,
            TAB_HEIGHT
        ));
    }

    private int getContainerTop() {
        return this.topPos + 1;
    }

    private int getTabX(int index) {
        int x = this.leftPos;
        for (int i = 0; i < index; i++) {
            x += TAB_WIDTHS[i] + TAB_GAP;
        }
        return x;
    }

    private void requestCategory(int targetPage) {
        int clamped = Math.max(0, Math.min(TicketBagItem.PAGE_COUNT - 1, targetPage));
        if (clamped != this.menu.getCurrentPage() && this.minecraft != null && this.minecraft.gameMode != null) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, clamped);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 2 || (button == 0 && hasAltDown()))
                && this.hoveredSlot instanceof TicketBagSlot
                && this.hoveredSlot.hasItem()
                && this.minecraft != null && this.minecraft.gameMode != null) {
            int localIdx = this.hoveredSlot.index;
            if (localIdx >= 0 && localIdx < TicketBagItem.SLOTS_PER_PAGE) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
                this.minecraft.gameMode.handleInventoryButtonClick(
                    this.menu.containerId, TicketBagMenu.LOCK_TOGGLE_BUTTON_BASE + localIdx
                );
                return true;
            }
        }

        if (button == 0) {
            int containerTop = getContainerTop();
            int topEdge = containerTop - TAB_HEIGHT + 3;
            if (mouseY >= topEdge && mouseY < containerTop) {
                for (TicketBagItem.Category category : TicketBagItem.Category.values()) {
                    int tabX = getTabX(category.pageIndex);
                    int tabW = TAB_WIDTHS[category.pageIndex];
                    if (mouseX >= tabX && mouseX < tabX + tabW) {
                        requestCategory(category.pageIndex);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        int containerTop = guiTop + 1;
        if (mouseX >= guiLeft && mouseX < guiLeft + this.imageWidth
                && mouseY >= containerTop - TAB_HEIGHT + 3 && mouseY < containerTop) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Allow scrolling over the 6-row bag area to flip between Chests / Mobs / Spawners
        if (mouseX >= this.leftPos + 7 && mouseX <= this.leftPos + 169
                && mouseY >= this.topPos + 18 && mouseY <= this.topPos + 127) {
            if (scrollY < 0) {
                requestCategory(this.menu.getCurrentPage() + 1);
                return true;
            } else if (scrollY > 0) {
                requestCategory(this.menu.getCurrentPage() - 1);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderSlot(GuiGraphics guiGraphics, Slot slot) {
        super.renderSlot(guiGraphics, slot);
        if (slot instanceof TicketBagSlot && slot.hasItem() && this.menu.isVisibleSlotLocked(slot.index)) {
            int sx = slot.x;
            int sy = slot.y;
            // Subtle warm amber border highlight + crisp 5x6px top-right padlock icon above item
            guiGraphics.fill(sx, sy, sx + 16, sy + 1, 0x90FFBB33);
            guiGraphics.fill(sx, sy + 15, sx + 16, sy + 16, 0x90FFBB33);
            guiGraphics.fill(sx, sy + 1, sx + 1, sy + 15, 0x90FFBB33);
            guiGraphics.fill(sx + 15, sy + 1, sx + 16, sy + 15, 0x90FFBB33);

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 250.0F);
            int lx = sx + 10;
            int ly = sy + 1;
            // Shackle
            guiGraphics.fill(lx + 1, ly, lx + 4, ly + 1, 0xFFE6EEF5);
            guiGraphics.fill(lx + 1, ly + 1, lx + 2, ly + 2, 0xFFC5D0DA);
            guiGraphics.fill(lx + 3, ly + 1, lx + 4, ly + 2, 0xFFC5D0DA);
            // Gold lock body
            guiGraphics.fill(lx, ly + 2, lx + 5, ly + 6, 0xFFF2B632);
            guiGraphics.fill(lx, ly + 2, lx + 5, ly + 3, 0xFFFFDF73);
            guiGraphics.fill(lx + 2, ly + 3, lx + 3, ly + 5, 0xFF4B3008);
            guiGraphics.pose().popPose();
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (this.hoveredSlot instanceof TicketBagSlot && this.hoveredSlot.hasItem()) {
            if (this.menu.isVisibleSlotLocked(this.hoveredSlot.index)) {
                lines.add(Component.translatable("gui.loottickets.ticket_bag.slot_locked_hint")
                    .withStyle(ChatFormatting.GOLD));
            } else {
                lines.add(Component.translatable("gui.loottickets.ticket_bag.slot_unlock_hint")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        return lines;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        if (!renderTabTooltips(guiGraphics, mouseX, mouseY)) {
            this.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }

    private boolean renderTabTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int containerTop = getContainerTop();
        for (TicketBagItem.Category category : TicketBagItem.Category.values()) {
            boolean active = this.menu.getCurrentPage() == category.pageIndex;
            int tabX = getTabX(category.pageIndex);
            int tabW = TAB_WIDTHS[category.pageIndex];
            int tabY = active ? containerTop - TAB_HEIGHT + 3 : containerTop - TAB_HEIGHT + 5;
            if (mouseX >= tabX && mouseX < tabX + tabW && mouseY >= tabY && mouseY < containerTop) {
                ChatFormatting titleColor = switch (category) {
                    case CHESTS -> ChatFormatting.AQUA;
                    case MOBS -> ChatFormatting.GOLD;
                    case SPAWNERS -> ChatFormatting.LIGHT_PURPLE;
                };
                int used = this.menu.getCategoryUsedSlots(category);
                guiGraphics.renderTooltip(this.font, List.of(
                    Component.translatable(category.fullKey).withStyle(titleColor),
                    Component.translatable("gui.loottickets.ticket_bag.slots_used", used, TicketBagItem.SLOTS_PER_PAGE)
                        .withStyle(ChatFormatting.GRAY)
                ), Optional.empty(), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        TicketBagItem.Category activeCategory = this.menu.getCurrentCategory();
        Component headerTitle = Component.translatable(activeCategory.fullKey);
        guiGraphics.drawString(this.font, headerTitle, this.titleLabelX, this.titleLabelY + 1, 0x404040, false);

        String countLabel = this.menu.getCategoryUsedSlots(activeCategory) + "/" + TicketBagItem.SLOTS_PER_PAGE;
        int countWidth = this.font.width(countLabel);
        guiGraphics.drawString(this.font, countLabel, this.imageWidth - 8 - countWidth, this.titleLabelY + 1, 0x404040, false);

        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY + 1, 0x404040, false);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        // Inactive tabs behind top container border
        renderTabs(guiGraphics, mouseX, mouseY, false);

        int x = this.leftPos;
        int y = getContainerTop();
        guiGraphics.blit(CONTAINER_BACKGROUND, x, y, 0, 0, this.imageWidth, 6 * 18 + 17);
        guiGraphics.blit(CONTAINER_BACKGROUND, x, y + 6 * 18 + 17, 0, 126, this.imageWidth, 96);

        // Active tab on top so it merges seamlessly with the container border
        renderTabs(guiGraphics, mouseX, mouseY, true);
    }

    private void renderTabs(GuiGraphics guiGraphics, int mouseX, int mouseY, boolean activePass) {
        int containerTop = getContainerTop();
        for (TicketBagItem.Category category : TicketBagItem.Category.values()) {
            boolean active = this.menu.getCurrentPage() == category.pageIndex;
            if (activePass != active) {
                continue;
            }

            int tabX = getTabX(category.pageIndex);
            int tabW = TAB_WIDTHS[category.pageIndex];
            int tabY = active ? containerTop - TAB_HEIGHT + 3 : containerTop - TAB_HEIGHT + 5;
            int height = active ? TAB_HEIGHT : TAB_HEIGHT - 3;
            boolean hovered = !active && mouseX >= tabX && mouseX < tabX + tabW
                && mouseY >= tabY && mouseY < containerTop;

            int fillColor = active ? 0xFFC6C6C6 : (hovered ? 0xFFA5A5A5 : 0xFF8B8B8B);
            int highlightColor = active ? 0xFFFFFFFF : 0xFFB5B5B5;
            int shadowColor = 0xFF555555;
            int borderColor = 0xFF000000;

            // Outer black frame (top, left, right)
            guiGraphics.fill(tabX + 1, tabY, tabX + tabW - 1, tabY + 1, borderColor);
            guiGraphics.fill(tabX, tabY + 1, tabX + 1, tabY + height, borderColor);
            guiGraphics.fill(tabX + tabW - 1, tabY + 1, tabX + tabW, tabY + height, borderColor);

            // Interior fill
            guiGraphics.fill(tabX + 1, tabY + 1, tabX + tabW - 1, tabY + height, fillColor);

            // Bevel highlight (top & left)
            guiGraphics.fill(tabX + 1, tabY + 1, tabX + tabW - 1, tabY + 2, highlightColor);
            guiGraphics.fill(tabX + 1, tabY + 1, tabX + 2, tabY + height, highlightColor);
            // Bevel shadow (right)
            guiGraphics.fill(tabX + tabW - 2, tabY + 2, tabX + tabW - 1, tabY + height, shadowColor);

            if (active) {
                // Seamlessly erase the container's top border under the active tab
                guiGraphics.fill(tabX + 2, containerTop, tabX + tabW - 2, containerTop + 3, fillColor);
            }

            // Category icon + label
            guiGraphics.renderFakeItem(tabIcons[category.pageIndex], tabX + 3, tabY + 3);
            int textColor = active ? 0x404040 : 0xEFEFEF;
            guiGraphics.drawString(this.font, Component.translatable(category.tabKey), tabX + 20, tabY + 7, textColor, !active);
        }
    }
}
