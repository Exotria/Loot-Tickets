package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.GlowMarkerSymbol;
import com.leclowndu93150.loottickets.network.UpdateGlowMarkerPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Two-tab configuration GUI for the Glow Marker (opened via Shift-right-click):
 *  - Symbols tab: 10x4 grid of 40 glowing icons (placed as zero-BER chunk-baked symbol marks)
 *  - Text tab: full multiline wall sign editor (Enter for line breaks + auto-wrap, up to 6 lines)
 * Shared across both tabs: 16 vanilla dye swatches, S/M/L/XL in-block sizing, and a live 1x1 cave wall preview.
 */
public class GlowMarkerScreen extends Screen {

    public static final ResourceLocation SYMBOL_ATLAS =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/block/glow_marker_symbols.png");

    private static final int PANEL_W = 272;
    private static final int PANEL_H = 220;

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

    private final InteractionHand hand;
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
    private boolean savedOnClose = false;

    public GlowMarkerScreen(InteractionHand hand, GlowMarkerData initial) {
        super(Component.translatable("gui.loottickets.glow_marker.title"));
        GlowMarkerData clean = initial == null ? GlowMarkerData.DEFAULT : initial.sanitized();
        this.hand = hand;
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
        this.textInput.setValueListener(val -> this.wallText = val);

        // Size buttons (S / M / L / XL) + Done button
        String[] sizeLabels = { "S", "M", "L", "XL" };
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            this.sizeBtns[i] = this.addRenderableWidget(Button.builder(
                Component.literal(sizeLabels[i]),
                btn -> {
                    this.size = idx;
                    refreshWidgetStates();
                }
            ).bounds(leftPos + 48 + i * 24, topPos + 130, 22, 16).build());
        }

        this.addRenderableWidget(Button.builder(
            Component.translatable("gui.done"),
            btn -> saveAndClose()
        ).bounds(leftPos + 186, topPos + 130, 70, 16).build());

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
    }

    private void sendUpdate() {
        if (this.savedOnClose) {
            return;
        }
        this.savedOnClose = true;
        GlowMarkerData payloadData = new GlowMarkerData(
            this.mode,
            this.selectedSymbolId,
            this.selectedDyeId,
            this.wallText,
            this.size
        ).sanitized();
        PacketDistributor.sendToServer(new UpdateGlowMarkerPayload(this.hand == InteractionHand.MAIN_HAND, payloadData));
    }

    private void saveAndClose() {
        sendUpdate();
        this.onClose();
    }

    @Override
    public void onClose() {
        sendUpdate();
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
            saveAndClose();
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
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private DyeColor hoveredDye;
    private GlowMarkerSymbol hoveredSymbol;

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);

        // Librarian dark slate + brass framed panel (drawn AFTER super.renderBackground so 1.21 menu blur stays behind the GUI!)
        graphics.fill(leftPos - 2, topPos - 2, leftPos + PANEL_W + 2, topPos + PANEL_H + 2, 0xFF1A1412);
        graphics.fill(leftPos - 1, topPos - 1, leftPos + PANEL_W + 1, topPos + PANEL_H + 1, 0xFFB88A2C);
        graphics.fill(leftPos, topPos, leftPos + PANEL_W, topPos + PANEL_H, 0xFF1E202B);

        // Header title
        graphics.drawString(this.font, this.title, leftPos + 16, topPos + 10, 0xFFF4CE5C, true);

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
        graphics.drawString(this.font, Component.translatable("gui.loottickets.glow_marker.size_label"), leftPos + 16, topPos + 134, 0xFFB8C2D8, false);

        // Live 1x1 cave wall preview
        renderWallPreview(graphics, activeRgb, r, g, b);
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
        }
    }

    private void renderWallPreview(GuiGraphics graphics, int activeRgb, float r, float g, float b) {
        int boxX = leftPos + 16;
        int boxY = topPos + 152;
        int boxW = 240;
        int boxH = 58;

        graphics.fill(boxX - 1, boxY - 1, boxX + boxW + 1, boxY + boxH + 1, 0xFF3E4458);
        graphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xFF161922);

        // 1x1 block preview = 48x48 px centered inside the cave stone strip
        int blockPx = 48;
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
