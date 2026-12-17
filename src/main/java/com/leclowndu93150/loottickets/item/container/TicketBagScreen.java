package com.leclowndu93150.loottickets.item.container;

import com.leclowndu93150.loottickets.client.ClientStructureHelper;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.network.ClientLootTableCache;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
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
import java.util.Locale;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class TicketBagScreen extends AbstractContainerScreen<TicketBagMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    // Three top category tabs flush across the 176px chest width: 56 + 2 + 46 + 2 + 70 = 176
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_GAP = 2;
    private static final int[] TAB_WIDTHS = {56, 46, 70};

    private static final int CHECKBOX_OFFSET_X = 10;
    private static final int CHECKBOX_OFFSET_Y = 0;
    private static final int CHECKBOX_SIZE = 6;

    // Compact header search field (aligned flush with slot right edge at x=168)
    private static final int SEARCH_X = 92;
    private static final int SEARCH_Y = 5;
    private static final int SEARCH_W = 76;
    private static final int SEARCH_H = 11;
    private static final int CLEAR_BTN_W = 10;

    private int lastMouseX = -1;
    private int lastMouseY = -1;

    private EditBox searchBox;
    private String searchQuery = "";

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

    @Override
    protected void init() {
        super.init();
        this.searchBox = new EditBox(
            this.font,
            this.leftPos + SEARCH_X + 3,
            this.topPos + SEARCH_Y + 2,
            SEARCH_W - CLEAR_BTN_W - 4,
            9,
            Component.translatable("gui.loottickets.ticket_bag.search_placeholder")
        );
        this.searchBox.setBordered(false);
        this.searchBox.setMaxLength(48);
        this.searchBox.setTextColor(0xFFFFFFFF);
        this.searchBox.setTextColorUneditable(0xFFAAAAAA);
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(val -> this.searchQuery = val == null ? "" : val);
        this.addRenderableWidget(this.searchBox);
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

    private boolean isSearchActive() {
        return this.searchQuery != null && !this.searchQuery.trim().isEmpty();
    }

    private boolean isOverSearchBox(double mouseX, double mouseY) {
        int x0 = this.leftPos + SEARCH_X;
        int y0 = this.topPos + SEARCH_Y;
        return mouseX >= x0 && mouseX < x0 + SEARCH_W && mouseY >= y0 && mouseY < y0 + SEARCH_H;
    }

    private boolean isOverSearchClearButton(double mouseX, double mouseY) {
        if (!isSearchActive()) {
            return false;
        }
        int x0 = this.leftPos + SEARCH_X + SEARCH_W - CLEAR_BTN_W;
        int y0 = this.topPos + SEARCH_Y;
        return mouseX >= x0 && mouseX < this.leftPos + SEARCH_X + SEARCH_W && mouseY >= y0 && mouseY < y0 + SEARCH_H;
    }

    private void clearSearch() {
        this.searchQuery = "";
        if (this.searchBox != null) {
            this.searchBox.setValue("");
        }
    }

    private boolean matchesSearch(ItemStack stack) {
        if (!isSearchActive() || stack.isEmpty()) {
            return true;
        }
        String[] tokens = this.searchQuery.trim().toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder haystack = new StringBuilder();
        haystack.append(stack.getHoverName().getString().toLowerCase(Locale.ROOT)).append(' ');

        LootTicketData lootData = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
        if (lootData != null) {
            ResourceLocation tableLoc = lootData.lootTable().location();
            haystack.append(LootTicketItem.formatLootTablePath(tableLoc).toLowerCase(Locale.ROOT)).append(' ');
            haystack.append(tableLoc.toString().toLowerCase(Locale.ROOT)).append(' ');
            for (String s : ClientStructureHelper.getFormattedStructures(tableLoc)) {
                haystack.append(s.toLowerCase(Locale.ROOT)).append(' ');
            }
            for (String s : ClientLootTableCache.getStructures(tableLoc)) {
                haystack.append(s.toLowerCase(Locale.ROOT)).append(' ');
            }
        }

        SpawnerTicketData spawnerData = stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
        if (spawnerData != null) {
            haystack.append(SpawnerTicketItem.getEntityDisplayName(spawnerData.entityType()).getString().toLowerCase(Locale.ROOT)).append(' ');
            haystack.append(spawnerData.entityType().toString().toLowerCase(Locale.ROOT)).append(' ');
        }

        String text = haystack.toString();
        for (String token : tokens) {
            if (!token.isEmpty() && !text.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private boolean isOverLockCheckbox(Slot slot, double mouseX, double mouseY) {
        double bx = this.leftPos + slot.x + CHECKBOX_OFFSET_X;
        double by = this.topPos + slot.y + CHECKBOX_OFFSET_Y;
        return mouseX >= bx && mouseX < bx + CHECKBOX_SIZE
            && mouseY >= by && mouseY < by + CHECKBOX_SIZE;
    }

    private void requestCategory(int targetPage) {
        int clamped = Math.max(0, Math.min(TicketBagItem.PAGE_COUNT - 1, targetPage));
        if (clamped != this.menu.getCurrentPage() && this.minecraft != null && this.minecraft.gameMode != null) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, clamped);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (keyCode == 256) { // Escape unfocuses search bar first
                this.searchBox.setFocused(false);
                this.setFocused(null);
                return true;
            }
            this.searchBox.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            return this.searchBox.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isOverSearchBox(mouseX, mouseY)) {
            if (button == 1) {
                clearSearch();
                if (this.searchBox != null) {
                    this.setFocused(this.searchBox);
                    this.searchBox.setFocused(true);
                }
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            if (button == 0) {
                if (isOverSearchClearButton(mouseX, mouseY)) {
                    clearSearch();
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
                if (this.searchBox != null) {
                    this.setFocused(this.searchBox);
                    this.searchBox.setFocused(true);
                    this.searchBox.mouseClicked(mouseX, mouseY, button);
                }
                return true;
            }
        } else if (this.searchBox != null && this.searchBox.isFocused()) {
            this.searchBox.setFocused(false);
            if (this.getFocused() == this.searchBox) {
                this.setFocused(null);
            }
        }

        if (button == 0 && !hasShiftDown()
                && this.menu.getCarried().isEmpty()
                && this.hoveredSlot instanceof TicketBagSlot
                && this.hoveredSlot.hasItem()
                && isOverLockCheckbox(this.hoveredSlot, mouseX, mouseY)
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
        if (!(slot instanceof TicketBagSlot) || !slot.hasItem()) {
            return;
        }

        boolean locked = this.menu.isVisibleSlotLocked(slot.index);
        boolean filtering = isSearchActive();
        boolean matched = !filtering || matchesSearch(slot.getItem());
        boolean hovered = slot == this.hoveredSlot;
        boolean boxHovered = hovered
            && this.menu.getCarried().isEmpty()
            && isOverLockCheckbox(slot, this.lastMouseX, this.lastMouseY);

        int sx = slot.x;
        int sy = slot.y;
        int cx = sx + CHECKBOX_OFFSET_X;
        int cy = sy + CHECKBOX_OFFSET_Y;

        if (filtering && !matched) {
            // Dim non-matching items behind the corner lock checkbox
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 240.0F);
            guiGraphics.fill(sx, sy, sx + 16, sy + 16, 0xB8181818);
            guiGraphics.pose().popPose();
        } else if (filtering && !locked) {
            // Highlight matching unlocked slots with a crisp aqua outline
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 240.0F);
            guiGraphics.fill(sx, sy, sx + 16, sy + 1, 0xCC3CE8FF);
            guiGraphics.fill(sx, sy + 15, sx + 16, sy + 16, 0xCC3CE8FF);
            guiGraphics.fill(sx, sy + 1, sx + 1, sy + 15, 0xCC3CE8FF);
            guiGraphics.fill(sx + 15, sy + 1, sx + 16, sy + 15, 0xCC3CE8FF);
            guiGraphics.pose().popPose();
        }

        if (locked) {
            // Subtle warm amber border highlight around the locked slot
            guiGraphics.fill(sx, sy, sx + 16, sy + 1, 0x90FFBB33);
            guiGraphics.fill(sx, sy + 15, sx + 16, sy + 16, 0x90FFBB33);
            guiGraphics.fill(sx, sy + 1, sx + 1, sy + 15, 0x90FFBB33);
            guiGraphics.fill(sx + 15, sy + 1, sx + 16, sy + 15, 0x90FFBB33);

            // Crisp 6x6 gold checked box above the item stack
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 250.0F);
            int borderColor = boxHovered ? 0xFFFFF2A8 : 0xFF4B3008;
            int fillColor = boxHovered ? 0xFFFFD25A : 0xFFF2B632;
            guiGraphics.fill(cx, cy, cx + CHECKBOX_SIZE, cy + CHECKBOX_SIZE, borderColor);
            guiGraphics.fill(cx + 1, cy + 1, cx + CHECKBOX_SIZE - 1, cy + CHECKBOX_SIZE - 1, fillColor);
            // Checkmark pixels
            guiGraphics.fill(cx + 1, cy + 3, cx + 2, cy + 4, 0xFF2B1900);
            guiGraphics.fill(cx + 2, cy + 4, cx + 3, cy + 5, 0xFF2B1900);
            guiGraphics.fill(cx + 3, cy + 3, cx + 4, cy + 4, 0xFF2B1900);
            guiGraphics.fill(cx + 4, cy + 2, cx + 5, cy + 3, 0xFF2B1900);
            guiGraphics.pose().popPose();
        } else if (hovered && this.menu.getCarried().isEmpty()) {
            // Subtle unchecked 6x6 corner box appears cleanly on hover
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 250.0F);
            int borderColor = boxHovered ? 0xFFFFFFFF : 0xCCBBBBBB;
            int fillColor = boxHovered ? 0xDD484848 : 0xAA202020;
            guiGraphics.fill(cx, cy, cx + CHECKBOX_SIZE, cy + CHECKBOX_SIZE, borderColor);
            guiGraphics.fill(cx + 1, cy + 1, cx + CHECKBOX_SIZE - 1, cy + CHECKBOX_SIZE - 1, fillColor);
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
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        if (renderTabTooltips(guiGraphics, mouseX, mouseY)) {
            return;
        }
        if (isOverSearchClearButton(mouseX, mouseY)) {
            guiGraphics.renderTooltip(
                this.font,
                Component.translatable("gui.loottickets.ticket_bag.search_clear"),
                mouseX, mouseY
            );
            return;
        }
        if (isOverSearchBox(mouseX, mouseY) && (this.searchBox == null || !this.searchBox.isFocused())) {
            guiGraphics.renderTooltip(
                this.font,
                Component.translatable("gui.loottickets.ticket_bag.search_tooltip"),
                mouseX, mouseY
            );
            return;
        }
        if (this.hoveredSlot instanceof TicketBagSlot
                && this.hoveredSlot.hasItem()
                && this.menu.getCarried().isEmpty()
                && isOverLockCheckbox(this.hoveredSlot, mouseX, mouseY)) {
            boolean locked = this.menu.isVisibleSlotLocked(this.hoveredSlot.index);
            guiGraphics.renderTooltip(this.font, List.of(
                Component.translatable(locked
                        ? "gui.loottickets.ticket_bag.checkbox_locked.title"
                        : "gui.loottickets.ticket_bag.checkbox_unlocked.title")
                    .withStyle(locked ? ChatFormatting.GOLD : ChatFormatting.WHITE),
                Component.translatable(locked
                        ? "gui.loottickets.ticket_bag.checkbox_locked.desc"
                        : "gui.loottickets.ticket_bag.checkbox_unlocked.desc")
                    .withStyle(ChatFormatting.GRAY)
            ), Optional.empty(), mouseX, mouseY);
            return;
        }
        this.renderTooltip(guiGraphics, mouseX, mouseY);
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
        String tabName = Component.translatable(activeCategory.tabKey).getString();

        if (isSearchActive()) {
            int matchCount = 0;
            for (Slot slot : this.menu.slots) {
                if (slot instanceof TicketBagSlot && slot.hasItem() && matchesSearch(slot.getItem())) {
                    matchCount++;
                }
            }
            String label = tabName + " (" + matchCount + ")";
            int color = matchCount > 0 ? 0x195E6E : 0x8B3030;
            guiGraphics.drawString(this.font, label, this.titleLabelX, this.titleLabelY + 1, color, false);
        } else {
            String label = tabName + " " + this.menu.getCategoryUsedSlots(activeCategory) + "/" + TicketBagItem.SLOTS_PER_PAGE;
            guiGraphics.drawString(this.font, label, this.titleLabelX, this.titleLabelY + 1, 0x404040, false);
        }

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

        // Recessed header search field
        int sx = this.leftPos + SEARCH_X;
        int sy = this.topPos + SEARCH_Y;
        boolean focused = this.searchBox != null && this.searchBox.isFocused();
        int topLeftCol = focused ? 0xFF3A8FB7 : 0xFF373737;
        int botRightCol = focused ? 0xFF7AD6FF : 0xFFFFFFFF;
        guiGraphics.fill(sx, sy, sx + SEARCH_W - 1, sy + 1, topLeftCol);
        guiGraphics.fill(sx, sy, sx + 1, sy + SEARCH_H - 1, topLeftCol);
        guiGraphics.fill(sx + 1, sy + SEARCH_H - 1, sx + SEARCH_W, sy + SEARCH_H, botRightCol);
        guiGraphics.fill(sx + SEARCH_W - 1, sy + 1, sx + SEARCH_W, sy + SEARCH_H, botRightCol);
        guiGraphics.fill(sx + 1, sy + 1, sx + SEARCH_W - 1, sy + SEARCH_H - 1, 0xFF1E1E1E);

        if (!isSearchActive() && !focused) {
            guiGraphics.drawString(
                this.font,
                Component.translatable("gui.loottickets.ticket_bag.search_placeholder"),
                sx + 3, sy + 2, 0xFF7A7A7A, false
            );
        }
        if (isSearchActive()) {
            boolean clearHovered = isOverSearchClearButton(mouseX, mouseY);
            guiGraphics.drawString(
                this.font,
                "x",
                sx + SEARCH_W - 7, sy + 2,
                clearHovered ? 0xFFFF8888 : 0xFFAAAAAA,
                false
            );
        }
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
