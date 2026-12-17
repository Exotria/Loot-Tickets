package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.GlowMarkerSymbol;
import com.leclowndu93150.loottickets.item.GlowMarkerItem;
import com.leclowndu93150.loottickets.network.UpdateGlowMarkerPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Two-tab configuration GUI for the Glow Marker (opened via Shift-right-click):
 *  - Symbols tab: 10x4 grid of 40 glowing icons (placed as zero-BER chunk-baked symbol marks)
 *  - Text tab: full multiline wall sign editor (Enter for line breaks + auto-wrap, up to 6 lines)
 * Shared across both tabs: 16 vanilla dye swatches, S/M/L/XL in-block sizing, a live 1x1 cave wall preview,
 * a Quick Presets & Recent strip, and optional in-place editing of existing wall/floor/ceiling marks.
 */
public class GlowMarkerScreen extends Screen {

    public static final ResourceLocation SYMBOL_ATLAS =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/block/glow_marker_symbols.png");

    private static final int PANEL_W = 272;
    private static final int PANEL_H = 246;

    private static final int SWATCH_START_X = 16;
    private static final int SWATCH_Y = 26;
    private static final int SWATCH_STRIDE = 15;
    private static final int SWATCH_SIZE = 13;

    private static final int GRID_START_X = 16;
    private static final int GRID_START_Y = 44;
    private static final int CELL_STRIDE_X = 24;
    private static final int CELL_STRIDE_Y = 20;
    private static final int CELL_W = 22;
    private static final int CELL_H = 18;

    private static final int TILE_SIZE = 18;
    private static final int TILE_STRIDE = 19;
    private static final int PRESETS_X = 16;
    private static final int RECENTS_X = 140;
    private static final int QUICK_Y = 218;

    private record MarkerPreset(String nameKey, GlowMarkerData data) {}

    private static final List<MarkerPreset> PRESETS = List.of(
        new MarkerPreset("gui.loottickets.glow_marker.preset.forward",
            new GlowMarkerData(GlowMarkerData.MODE_SYMBOL, GlowMarkerSymbol.ARROW_FORWARD.getId(), DyeColor.YELLOW.getId(), "", GlowMarkerData.SIZE_LARGE)),
        new MarkerPreset("gui.loottickets.glow_marker.preset.exit_stairs",
            new GlowMarkerData(GlowMarkerData.MODE_SYMBOL, GlowMarkerSymbol.STAIRS.getId(), DyeColor.LIME.getId(), "", GlowMarkerData.SIZE_LARGE)),
        new MarkerPreset("gui.loottickets.glow_marker.preset.cleared",
            new GlowMarkerData(GlowMarkerData.MODE_SYMBOL, GlowMarkerSymbol.CHECK.getId(), DyeColor.CYAN.getId(), "", GlowMarkerData.SIZE_LARGE)),
        new MarkerPreset("gui.loottickets.glow_marker.preset.dead_end",
            new GlowMarkerData(GlowMarkerData.MODE_SYMBOL, GlowMarkerSymbol.CROSS.getId(), DyeColor.RED.getId(), "", GlowMarkerData.SIZE_LARGE)),
        new MarkerPreset("gui.loottickets.glow_marker.preset.danger",
            new GlowMarkerData(GlowMarkerData.MODE_SYMBOL, GlowMarkerSymbol.CREEPER.getId(), DyeColor.ORANGE.getId(), "", GlowMarkerData.SIZE_LARGE)),
        new MarkerPreset("gui.loottickets.glow_marker.preset.exit_sign",
            new GlowMarkerData(GlowMarkerData.MODE_TEXT, GlowMarkerSymbol.ARROW_FORWARD.getId(), DyeColor.LIME.getId(), "EXIT", GlowMarkerData.SIZE_XL))
    );

    private final InteractionHand hand;
    @Nullable
    private final BlockPos editingPos;
    private final List<GlowMarkerData> recentEntries;

    private int mode;
    private String selectedSymbolId;
    private int selectedDyeId;
    private String wallText;
    private int size;

    private int leftPos;
    private int topPos;

    private Button symbolsTabBtn;
    private Button textTabBtn;
    private MultiLineEditBox textInput;
    private Button clearTextBtn;
    private final Button[] sizeBtns = new Button[4];
    private Button doneBtn;
    private Button cancelBtn;
    private boolean savedOnClose = false;

    public GlowMarkerScreen(InteractionHand hand, GlowMarkerData initial) {
        this(hand, initial, List.of(), null);
    }

    public GlowMarkerScreen(
        InteractionHand hand,
        GlowMarkerData initial,
        List<GlowMarkerData> recents,
        @Nullable BlockPos editingPos
    ) {
        super(Component.translatable("gui.loottickets.glow_marker.title"));
        GlowMarkerData clean = initial == null ? GlowMarkerData.DEFAULT : initial.sanitized();
        this.hand = hand;
        this.editingPos = editingPos;
        this.recentEntries = new ArrayList<>(GlowMarkerItem.MAX_RECENTS);
        if (recents != null) {
            for (GlowMarkerData entry : recents) {
                if (entry != null) {
                    GlowMarkerData sanitized = entry.sanitized();
                    if (!this.recentEntries.contains(sanitized)) {
                        this.recentEntries.add(sanitized);
                        if (this.recentEntries.size() >= GlowMarkerItem.MAX_RECENTS) {
                            break;
                        }
                    }
                }
            }
        }
        this.mode = clean.mode();
        this.selectedSymbolId = clean.symbolId();
        this.selectedDyeId = clean.dyeColorId();
        this.wallText = clean.text();
        this.size = clean.size();
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PANEL_W) / 2;
        this.topPos = (this.height - PANEL_H) / 2;

        // Top mode tabs: Symbols | Text
        this.symbolsTabBtn = this.addRenderableWidget(Button.builder(
            Component.translatable("gui.loottickets.glow_marker.tab_symbols"),
            btn -> setMode(GlowMarkerData.MODE_SYMBOL)
        ).bounds(leftPos + 138, topPos + 6, 62, 16).build());

        this.textTabBtn = this.addRenderableWidget(Button.builder(
            Component.translatable("gui.loottickets.glow_marker.tab_text"),
            btn -> setMode(GlowMarkerData.MODE_TEXT)
        ).bounds(leftPos + 203, topPos + 6, 53, 16).build());

        // Text tab controls: full-width multiline sign editor + Clear button
        this.clearTextBtn = this.addRenderableWidget(Button.builder(
            Component.translatable("gui.loottickets.glow_marker.clear"),
            btn -> {
                this.wallText = "";
                if (this.textInput != null) {
                    this.textInput.setValue("");
                }
                refreshWidgetStates();
            }
        ).bounds(leftPos + 214, topPos + 43, 42, 14).build());

        this.textInput = this.addRenderableWidget(new MultiLineEditBox(
            this.font,
            leftPos + 16, topPos + 59, 240, 64,
            Component.translatable("gui.loottickets.glow_marker.text_placeholder"),
            Component.translatable("gui.loottickets.glow_marker.text_label")
        ));
        this.textInput.setCharacterLimit(GlowMarkerData.MAX_TEXT_LENGTH);
        this.textInput.setValue(this.wallText);
        this.textInput.setValueListener(val -> {
            this.wallText = val;
            refreshWidgetStates();
        });

        // Size buttons (S / M / L / XL) + Save/Apply buttons
        String[] sizeLabels = { "S", "M", "L", "XL" };
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            this.sizeBtns[i] = this.addRenderableWidget(Button.builder(
                Component.literal(sizeLabels[i]),
                btn -> {
                    this.size = idx;
                    refreshWidgetStates();
                }
            ).bounds(leftPos + 46 + i * 24, topPos + 128, 22, 16).build());
        }

        if (this.editingPos != null) {
            this.cancelBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.cancel"),
                btn -> cancelAndClose()
            ).bounds(leftPos + 146, topPos + 128, 48, 16).build());

            this.doneBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.loottickets.glow_marker.apply"),
                btn -> saveAndClose()
            ).bounds(leftPos + 197, topPos + 128, 59, 16).build());
        } else {
            this.cancelBtn = null;
            this.doneBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.done"),
                btn -> saveAndClose()
            ).bounds(leftPos + 186, topPos + 128, 70, 16).build());
        }

        refreshWidgetStates();
        if (this.mode == GlowMarkerData.MODE_TEXT) {
            this.setFocused(this.textInput);
            this.textInput.setFocused(true);
        }
    }

    private void setMode(int newMode) {
        this.mode = newMode;
        refreshWidgetStates();
        if (this.mode == GlowMarkerData.MODE_TEXT && this.textInput != null) {
            this.setFocused(this.textInput);
            this.textInput.setFocused(true);
        }
    }

    private void applyQuickData(GlowMarkerData quickData) {
        GlowMarkerData clean = quickData.sanitized();
        this.mode = clean.mode();
        this.selectedDyeId = clean.dyeColorId();
        this.size = clean.size();
        if (clean.isSymbolMode()) {
            this.selectedSymbolId = clean.symbolId();
        } else {
            this.wallText = clean.text();
            if (this.textInput != null) {
                this.textInput.setValue(this.wallText);
            }
        }
        refreshWidgetStates();
        if (this.mode == GlowMarkerData.MODE_TEXT && this.textInput != null) {
            this.setFocused(this.textInput);
            this.textInput.setFocused(true);
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void refreshWidgetStates() {
        boolean isText = (this.mode == GlowMarkerData.MODE_TEXT);
        if (this.symbolsTabBtn != null) {
            this.symbolsTabBtn.active = isText;
        }
        if (this.textTabBtn != null) {
            this.textTabBtn.active = !isText;
        }
        if (this.textInput != null) {
            this.textInput.visible = isText;
            this.textInput.active = isText;
            if (!isText) {
                this.textInput.setFocused(false);
            }
        }
        if (this.clearTextBtn != null) {
            this.clearTextBtn.visible = isText;
            this.clearTextBtn.active = isText;
        }
        for (int i = 0; i < 4; i++) {
            if (this.sizeBtns[i] != null) {
                this.sizeBtns[i].active = (this.size != i);
            }
        }
        if (this.doneBtn != null) {
            boolean blankEditText = this.editingPos != null && isText && (this.wallText == null || this.wallText.isBlank());
            this.doneBtn.active = !blankEditText;
        }
    }

    private GlowMarkerData buildCurrentData() {
        return new GlowMarkerData(
            this.mode,
            this.selectedSymbolId,
            this.selectedDyeId,
            this.wallText,
            this.size
        ).sanitized();
    }

    private boolean matchesCurrentConfig(GlowMarkerData other) {
        GlowMarkerData clean = other.sanitized();
        if (clean.mode() != this.mode || clean.dyeColorId() != this.selectedDyeId || clean.size() != this.size) {
            return false;
        }
        if (this.mode == GlowMarkerData.MODE_SYMBOL) {
            return clean.symbolId().equals(this.selectedSymbolId);
        }
        String currentText = this.wallText == null ? "" : this.wallText.replace("\r\n", "\n").replace('\r', '\n');
        return clean.text().equals(currentText);
    }

    private void sendUpdate() {
        if (this.savedOnClose) {
            return;
        }
        this.savedOnClose = true;
        PacketDistributor.sendToServer(new UpdateGlowMarkerPayload(
            this.hand == InteractionHand.MAIN_HAND,
            buildCurrentData(),
            Optional.ofNullable(this.editingPos)
        ));
    }

    private void saveAndClose() {
        if (this.editingPos != null && this.mode == GlowMarkerData.MODE_TEXT
                && (this.wallText == null || this.wallText.isBlank())) {
            return;
        }
        sendUpdate();
        this.onClose();
    }

    private void cancelAndClose() {
        this.savedOnClose = true;
        this.onClose();
    }

    @Override
    public void onClose() {
        if (this.editingPos == null) {
            sendUpdate();
        }
        super.onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean isEnter = (keyCode == 257 || keyCode == 335); // Enter / KP Enter
        if (isEnter) {
            // In Text tab, Enter inserts a newline; Ctrl+Enter saves & closes!
            if (this.mode == GlowMarkerData.MODE_TEXT && !Screen.hasControlDown()) {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            if (this.doneBtn == null || this.doneBtn.active) {
                saveAndClose();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // 16 vanilla dye swatches
            for (int i = 0; i < 16; i++) {
                int sx = leftPos + SWATCH_START_X + i * SWATCH_STRIDE;
                int sy = topPos + SWATCH_Y;
                if (mouseX >= sx && mouseX < sx + SWATCH_SIZE && mouseY >= sy && mouseY < sy + SWATCH_SIZE) {
                    this.selectedDyeId = i;
                    return true;
                }
            }

            // 10x4 symbol grid (only when Symbols tab is active)
            if (this.mode == GlowMarkerData.MODE_SYMBOL) {
                for (GlowMarkerSymbol sym : GlowMarkerSymbol.values()) {
                    int cx = leftPos + GRID_START_X + sym.getCol() * CELL_STRIDE_X;
                    int cy = topPos + GRID_START_Y + sym.getRow() * CELL_STRIDE_Y;
                    if (mouseX >= cx && mouseX < cx + CELL_W && mouseY >= cy && mouseY < cy + CELL_H) {
                        this.selectedSymbolId = sym.getId();
                        return true;
                    }
                }
            }

            // Quick Presets row
            for (int i = 0; i < PRESETS.size(); i++) {
                int tx = leftPos + PRESETS_X + i * TILE_STRIDE;
                int ty = topPos + QUICK_Y;
                if (mouseX >= tx && mouseX < tx + TILE_SIZE && mouseY >= ty && mouseY < ty + TILE_SIZE) {
                    applyQuickData(PRESETS.get(i).data());
                    return true;
                }
            }

            // Recent entries row
            for (int i = 0; i < this.recentEntries.size(); i++) {
                int tx = leftPos + RECENTS_X + i * TILE_STRIDE;
                int ty = topPos + QUICK_Y;
                if (mouseX >= tx && mouseX < tx + TILE_SIZE && mouseY >= ty && mouseY < ty + TILE_SIZE) {
                    applyQuickData(this.recentEntries.get(i));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private DyeColor hoveredDye;
    private GlowMarkerSymbol hoveredSymbol;
    private MarkerPreset hoveredPreset;
    private GlowMarkerData hoveredRecent;
    private int hoveredRecentIndex = -1;
    private boolean hoveringEmptyRecent = false;

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);

        // Librarian dark slate + brass framed panel (drawn AFTER super.renderBackground so 1.21 menu blur stays behind the GUI!)
        graphics.fill(leftPos - 2, topPos - 2, leftPos + PANEL_W + 2, topPos + PANEL_H + 2, 0xFF1A1412);
        graphics.fill(leftPos - 1, topPos - 1, leftPos + PANEL_W + 1, topPos + PANEL_H + 1, 0xFFB88A2C);
        graphics.fill(leftPos, topPos, leftPos + PANEL_W, topPos + PANEL_H, 0xFF1E202B);

        // Header title (highlighted aqua when editing an existing wall mark in-place)
        Component headerTitle = this.editingPos != null
            ? Component.translatable("gui.loottickets.glow_marker.title_edit")
            : this.title;
        int headerColor = this.editingPos != null ? 0xFF56E6FF : 0xFFF4CE5C;
        graphics.drawString(this.font, headerTitle, leftPos + 16, topPos + 10, headerColor, true);

        // 16 Vanilla Dye Swatches
        this.hoveredDye = null;
        for (int i = 0; i < 16; i++) {
            DyeColor dye = DyeColor.byId(i);
            int sx = leftPos + SWATCH_START_X + i * SWATCH_STRIDE;
            int sy = topPos + SWATCH_Y;
            boolean hovered = mouseX >= sx && mouseX < sx + SWATCH_SIZE && mouseY >= sy && mouseY < sy + SWATCH_SIZE;
            if (hovered) {
                this.hoveredDye = dye;
            }
            int borderCol = (i == this.selectedDyeId) ? 0xFFFFFFFF : (hovered ? 0xFFD0D8E8 : 0xFF0E1018);
            graphics.fill(sx - 1, sy - 1, sx + SWATCH_SIZE + 1, sy + SWATCH_SIZE + 1, borderCol);
            graphics.fill(sx, sy, sx + SWATCH_SIZE, sy + SWATCH_SIZE, 0xFF000000 | GlowMarkerData.getGlowRgbForDye(dye));
        }

        int activeRgb = GlowMarkerData.getGlowRgbForDye(DyeColor.byId(this.selectedDyeId));
        float r = ((activeRgb >> 16) & 0xFF) / 255.0F;
        float g = ((activeRgb >> 8) & 0xFF) / 255.0F;
        float b = (activeRgb & 0xFF) / 255.0F;

        this.hoveredSymbol = null;
        if (this.mode == GlowMarkerData.MODE_SYMBOL) {
            for (GlowMarkerSymbol sym : GlowMarkerSymbol.values()) {
                int cx = leftPos + GRID_START_X + sym.getCol() * CELL_STRIDE_X;
                int cy = topPos + GRID_START_Y + sym.getRow() * CELL_STRIDE_Y;
                boolean selected = sym.getId().equals(this.selectedSymbolId);
                boolean hovered = mouseX >= cx && mouseX < cx + CELL_W && mouseY >= cy && mouseY < cy + CELL_H;
                if (hovered) {
                    this.hoveredSymbol = sym;
                }

                int border = selected ? (0xFF000000 | activeRgb) : (hovered ? 0xFF7B859E : 0xFF2F3446);
                int bg = selected ? 0xFF2D3244 : (hovered ? 0xFF272B3A : 0xFF171923);
                graphics.fill(cx, cy, cx + CELL_W, cy + CELL_H, border);
                graphics.fill(cx + 1, cy + 1, cx + CELL_W - 1, cy + CELL_H - 1, bg);

                RenderSystem.enableBlend();
                RenderSystem.setShaderColor(r, g, b, 1.0F);
                graphics.blit(
                    SYMBOL_ATLAS,
                    cx + 3, cy + 1,
                    16, 16,
                    sym.getTexX(), sym.getTexY(),
                    GlowMarkerSymbol.CELL_SIZE, GlowMarkerSymbol.CELL_SIZE,
                    GlowMarkerSymbol.ATLAS_WIDTH, GlowMarkerSymbol.ATLAS_HEIGHT
                );
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        } else {
            graphics.drawString(
                this.font,
                Component.translatable("gui.loottickets.glow_marker.text_label"),
                leftPos + 16, topPos + 46,
                0xFFB8C2D8,
                false
            );
        }

        // Size label
        graphics.drawString(this.font, Component.translatable("gui.loottickets.glow_marker.size_label"), leftPos + 16, topPos + 132, 0xFFB8C2D8, false);

        // Live 1x1 cave wall preview
        renderWallPreview(graphics, activeRgb, r, g, b);

        // Bottom Quick Presets & Recent strip
        renderQuickStrip(graphics, mouseX, mouseY);
    }

    private void renderQuickStrip(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(leftPos + 135, topPos + 207, leftPos + 136, topPos + 237, 0xFF33384A);

        graphics.drawString(
            this.font,
            Component.translatable("gui.loottickets.glow_marker.presets_label"),
            leftPos + PRESETS_X, topPos + 207, 0xFFB8C2D8, false
        );
        graphics.drawString(
            this.font,
            Component.translatable("gui.loottickets.glow_marker.recent_label"),
            leftPos + RECENTS_X, topPos + 207, 0xFFB8C2D8, false
        );

        this.hoveredPreset = null;
        for (int i = 0; i < PRESETS.size(); i++) {
            MarkerPreset preset = PRESETS.get(i);
            int tx = leftPos + PRESETS_X + i * TILE_STRIDE;
            int ty = topPos + QUICK_Y;
            boolean hovered = mouseX >= tx && mouseX < tx + TILE_SIZE && mouseY >= ty && mouseY < ty + TILE_SIZE;
            if (hovered) {
                this.hoveredPreset = preset;
            }
            renderQuickTile(graphics, tx, ty, preset.data(), hovered);
        }

        this.hoveredRecent = null;
        this.hoveredRecentIndex = -1;
        this.hoveringEmptyRecent = false;
        for (int i = 0; i < GlowMarkerItem.MAX_RECENTS; i++) {
            int tx = leftPos + RECENTS_X + i * TILE_STRIDE;
            int ty = topPos + QUICK_Y;
            boolean hovered = mouseX >= tx && mouseX < tx + TILE_SIZE && mouseY >= ty && mouseY < ty + TILE_SIZE;
            if (i < this.recentEntries.size()) {
                GlowMarkerData entry = this.recentEntries.get(i);
                if (hovered) {
                    this.hoveredRecent = entry;
                    this.hoveredRecentIndex = i;
                }
                renderQuickTile(graphics, tx, ty, entry, hovered);
            } else {
                if (hovered) {
                    this.hoveringEmptyRecent = true;
                }
                int border = hovered ? 0xFF3E4458 : 0xFF252938;
                graphics.fill(tx, ty, tx + TILE_SIZE, ty + TILE_SIZE, border);
                graphics.fill(tx + 1, ty + 1, tx + TILE_SIZE - 1, ty + TILE_SIZE - 1, 0xFF14161F);
                graphics.fill(tx + 8, ty + 8, tx + 10, ty + 10, 0xFF2A2F42);
            }
        }
    }

    private void renderQuickTile(GuiGraphics graphics, int tx, int ty, GlowMarkerData tileData, boolean hovered) {
        int rgb = tileData.getGlowRgb();
        boolean matched = matchesCurrentConfig(tileData);
        int border = matched ? (0xFF000000 | rgb) : (hovered ? 0xFFD0D8E8 : 0xFF2F3446);
        int bg = matched ? 0xFF2D3244 : (hovered ? 0xFF272B3A : 0xFF171923);

        graphics.fill(tx, ty, tx + TILE_SIZE, ty + TILE_SIZE, border);
        graphics.fill(tx + 1, ty + 1, tx + TILE_SIZE - 1, ty + TILE_SIZE - 1, bg);

        if (tileData.isTextMode()) {
            graphics.drawCenteredString(this.font, "T", tx + TILE_SIZE / 2, ty + 4, 0xFF000000 | rgb);
            graphics.fill(tx + 4, ty + 13, tx + TILE_SIZE - 4, ty + 15, 0xFF000000 | rgb);
        } else {
            GlowMarkerSymbol sym = tileData.getSymbol();
            float tr = ((rgb >> 16) & 0xFF) / 255.0F;
            float tg = ((rgb >> 8) & 0xFF) / 255.0F;
            float tb = (rgb & 0xFF) / 255.0F;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(tr, tg, tb, 1.0F);
            graphics.blit(
                SYMBOL_ATLAS,
                tx + 2, ty + 2,
                14, 14,
                sym.getTexX(), sym.getTexY(),
                GlowMarkerSymbol.CELL_SIZE, GlowMarkerSymbol.CELL_SIZE,
                GlowMarkerSymbol.ATLAS_WIDTH, GlowMarkerSymbol.ATLAS_HEIGHT
            );
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        if (this.hoveredDye != null) {
            graphics.renderTooltip(
                this.font,
                Component.literal(GlowMarkerData.formatDyeName(this.hoveredDye)),
                mouseX, mouseY
            );
        } else if (this.hoveredSymbol != null) {
            graphics.renderTooltip(
                this.font,
                Component.literal(this.hoveredSymbol.getDisplayName()),
                mouseX, mouseY
            );
        } else if (this.hoveredPreset != null) {
            graphics.renderTooltip(
                this.font,
                buildQuickTooltip(
                    Component.translatable(this.hoveredPreset.nameKey()).withStyle(ChatFormatting.GOLD),
                    this.hoveredPreset.data()
                ),
                Optional.empty(),
                mouseX, mouseY
            );
        } else if (this.hoveredRecent != null) {
            graphics.renderTooltip(
                this.font,
                buildQuickTooltip(
                    Component.translatable("gui.loottickets.glow_marker.recent_slot", this.hoveredRecentIndex + 1)
                        .withStyle(ChatFormatting.AQUA),
                    this.hoveredRecent
                ),
                Optional.empty(),
                mouseX, mouseY
            );
        } else if (this.hoveringEmptyRecent) {
            graphics.renderTooltip(
                this.font,
                Component.translatable("gui.loottickets.glow_marker.recent_empty").withStyle(ChatFormatting.GRAY),
                mouseX, mouseY
            );
        }
    }

    private static List<Component> buildQuickTooltip(Component titleLine, GlowMarkerData data) {
        List<Component> lines = new ArrayList<>();
        lines.add(titleLine);

        String dyeName = GlowMarkerData.formatDyeName(data.getDyeColor());
        String sizeLabel = GlowMarkerData.getSizeLabel(data.size());
        if (data.isTextMode()) {
            String compact = data.text().trim().replaceAll("\\n+", " / ");
            if (compact.length() > 28) {
                compact = compact.substring(0, 27) + "\u2026";
            }
            lines.add(Component.literal("Text: \"" + compact + "\" [" + sizeLabel + " \u2022 " + dyeName + "]")
                .withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(data.getGlowRgb())));
        } else {
            lines.add(Component.literal("Symbol: " + data.getSymbol().getDisplayName() + " [" + sizeLabel + " \u2022 " + dyeName + "]")
                .withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(data.getGlowRgb())));
        }

        lines.add(Component.translatable("gui.loottickets.glow_marker.click_to_load")
            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        return lines;
    }

    private void renderWallPreview(GuiGraphics graphics, int activeRgb, float r, float g, float b) {
        int boxX = leftPos + 16;
        int boxY = topPos + 150;
        int boxW = 240;
        int boxH = 52;

        graphics.fill(boxX - 1, boxY - 1, boxX + boxW + 1, boxY + boxH + 1, 0xFF3E4458);
        graphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xFF161922);

        // 1x1 block preview = 44x44 px centered inside the cave stone strip
        int blockPx = 44;
        int centerX = boxX + boxW / 2;
        int centerY = boxY + boxH / 2;
        int bx0 = centerX - blockPx / 2;
        int by0 = centerY - blockPx / 2;

        // Flanking neighboring stone block seams
        graphics.fill(bx0 - blockPx, boxY, bx0 - blockPx + 1, boxY + boxH, 0xFF212636);
        graphics.fill(bx0 + blockPx * 2, boxY, bx0 + blockPx * 2 + 1, boxY + boxH, 0xFF212636);

        // Highlighted center 1x1 block face
        graphics.fill(bx0, by0, bx0 + blockPx, by0 + blockPx, 0xFF252B3C);
        graphics.fill(bx0, by0, bx0 + blockPx, by0 + 1, 0xFF566080);
        graphics.fill(bx0, by0 + blockPx - 1, bx0 + blockPx, by0 + blockPx, 0xFF566080);
        graphics.fill(bx0, by0, bx0 + 1, by0 + blockPx, 0xFF566080);
        graphics.fill(bx0 + blockPx - 1, by0, bx0 + blockPx, by0 + blockPx, 0xFF566080);

        graphics.enableScissor(bx0 + 1, by0 + 1, bx0 + blockPx - 1, by0 + blockPx - 1);
        if (this.mode == GlowMarkerData.MODE_SYMBOL) {
            GlowMarkerSymbol sym = GlowMarkerSymbol.byId(this.selectedSymbolId);
            int drawPx = Math.max(12, Math.round(GlowMarkerData.getSymbolWorldSize(this.size) * blockPx));
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(r, g, b, 1.0F);
            graphics.blit(
                SYMBOL_ATLAS,
                centerX - drawPx / 2, centerY - drawPx / 2,
                drawPx, drawPx,
                sym.getTexX(), sym.getTexY(),
                GlowMarkerSymbol.CELL_SIZE, GlowMarkerSymbol.CELL_SIZE,
                GlowMarkerSymbol.ATLAS_WIDTH, GlowMarkerSymbol.ATLAS_HEIGHT
            );
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            List<FormattedCharSequence> lines = GlowTextMarkBlockEntityRenderer.layoutLines(this.font, this.wallText);
            if (lines.isEmpty()) {
                graphics.disableScissor();
                graphics.drawCenteredString(this.font, Component.literal("Type sign text above"), centerX, centerY - 4, 0xFF66708A);
                return;
            }
            drawWrappedPreviewText(graphics, lines, centerX, centerY, 0xFF000000 | activeRgb, blockPx);
        }
        graphics.disableScissor();
    }

    private void drawWrappedPreviewText(GuiGraphics graphics, List<FormattedCharSequence> lines, int cx, int cy, int color, int blockPx) {
        int maxLineW = 1;
        for (FormattedCharSequence line : lines) {
            maxLineW = Math.max(maxLineW, this.font.width(line));
        }
        int lineH = 10;
        int totalH = Math.max(9, lines.size() * lineH - 1);

        float worldScale = switch (this.size) {
            case GlowMarkerData.SIZE_SMALL -> 0.013F;
            case GlowMarkerData.SIZE_MEDIUM -> 0.022F;
            case GlowMarkerData.SIZE_XL -> 0.056F;
            default -> 0.036F;
        };
        float pxScale = worldScale * blockPx;
        float scale = Math.min(pxScale, Math.min((blockPx - 4.0F) / maxLineW, (blockPx - 4.0F) / totalH));
        scale = Math.max(0.32F, scale);

        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        float startY = -totalH / 2.0F;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int lw = this.font.width(line);
            graphics.drawString(this.font, line, -lw / 2, Math.round(startY + i * lineH), color, true);
        }
        graphics.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
