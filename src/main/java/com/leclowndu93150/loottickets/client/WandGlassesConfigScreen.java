package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.RechargeableChargeData;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.component.WandUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.item.GlowMarkerItem;
import com.leclowndu93150.loottickets.item.TicketExtractorItem;
import com.leclowndu93150.loottickets.network.UpdateWandGlassesPayload;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Unified two-tab Shift-right-click configuration GUI for the modular Ticket Wand and Chilled Sunglasses.
 * Shift-right-clicking the Wand lets you configure both the held Wand and your worn Sunglasses in one screen;
 * Shift-right-clicking Sunglasses opens directly onto the Glasses tab. Zero custom keybinds required.
 */
@OnlyIn(Dist.CLIENT)
public class WandGlassesConfigScreen extends Screen {

    private static final int PANEL_W = 286;
    private static final int PANEL_H = 224;

    private final InteractionHand hand;
    private boolean onGlassesTab;

    private boolean hasWand;
    private boolean hasGlasses;
    private WandUpgrades wandState = WandUpgrades.EMPTY;
    private SunglassesUpgrades glassesState = SunglassesUpgrades.EMPTY;
    private int currentCharges = 0;
    private int maxCharges = 128;

    private int leftPos;
    private int topPos;

    public WandGlassesConfigScreen(InteractionHand hand, boolean startOnGlassesTab) {
        super(Component.translatable("screen.loottickets.wand_glasses.title"));
        this.hand = hand;
        this.onGlassesTab = startOnGlassesTab;
        refreshFromPlayer();
        if (this.onGlassesTab && !this.hasGlasses && this.hasWand) {
            this.onGlassesTab = false;
        } else if (!this.onGlassesTab && !this.hasWand && this.hasGlasses) {
            this.onGlassesTab = true;
        }
    }

    private void refreshFromPlayer() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            hasWand = false;
            hasGlasses = false;
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        hasWand = held.is(ModItems.TICKET_EXTRACTOR.get());
        if (hasWand) {
            wandState = TicketExtractorItem.getUpgrades(held);
            maxCharges = Math.max(16, Config.wandMaxCharges);
            RechargeableChargeData chargeData = held.get(com.leclowndu93150.loottickets.registry.ModDataComponents.ITEM_CHARGES.get());
            long gameTime = player.level().getGameTime();
            int rechargeTicks = Math.max(1, Config.wandRechargeSeconds) * 20;
            currentCharges = chargeData != null
                ? chargeData.computeCurrentCharges(gameTime, maxCharges, rechargeTicks)
                : maxCharges;
        }
        ItemStack glassesStack = held.is(ModItems.CHILLED_SUNGLASSES.get())
            ? held
            : ChilledSunglassesItem.getEquippedSunglasses(player);
        hasGlasses = !glassesStack.isEmpty();
        if (hasGlasses) {
            glassesState = ChilledSunglassesItem.getUpgrades(glassesStack);
        }
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.leftPos = (this.width - PANEL_W) / 2;
        this.topPos = (this.height - PANEL_H) / 2;

        // Top tabs
        Button wandTabBtn = Button.builder(
            Component.translatable("screen.loottickets.wand_glasses.tab_wand"),
            btn -> {
                if (hasWand) {
                    onGlassesTab = false;
                    init();
                }
            }
        ).bounds(leftPos + 8, topPos + 8, 130, 18).build();
        wandTabBtn.active = hasWand && onGlassesTab;
        addRenderableWidget(wandTabBtn);

        Button glassesTabBtn = Button.builder(
            Component.translatable("screen.loottickets.wand_glasses.tab_glasses"),
            btn -> {
                if (hasGlasses) {
                    onGlassesTab = true;
                    init();
                }
            }
        ).bounds(leftPos + 148, topPos + 8, 130, 18).build();
        glassesTabBtn.active = hasGlasses && !onGlassesTab;
        addRenderableWidget(glassesTabBtn);

        if (onGlassesTab) {
            buildGlassesTab();
        } else {
            buildWandTab();
        }

        // Done button
        addRenderableWidget(Button.builder(
            Component.translatable("gui.done"),
            btn -> this.onClose()
        ).bounds(leftPos + (PANEL_W - 90) / 2, topPos + PANEL_H - 26, 90, 18).build());
    }

    private void buildWandTab() {
        if (!hasWand) {
            return;
        }
        int leftColX = leftPos + 10;
        int rightColX = leftPos + 148;
        int colW = 128;

        // Left column: Active Right-Click Mode selector
        List<WandUpgrades.WandMode> modes = wandState.getAvailableModes();
        int y = topPos + 44;
        for (WandUpgrades.WandMode mode : modes) {
            boolean selected = wandState.activeMode() == mode;
            Component label = Component.literal(selected ? "▶ " : "  ")
                .append(Component.translatable("screen.loottickets.wand_glasses.mode." + mode.id))
                .withStyle(selected ? ChatFormatting.GOLD : ChatFormatting.WHITE);
            addRenderableWidget(Button.builder(label, btn -> {
                wandState = wandState.withSettings(
                    mode,
                    wandState.chestExtractionEnabled(),
                    wandState.brushEnabled(),
                    wandState.silkTouchEnabled()
                );
                syncToServer(true, false);
                init();
            }).bounds(leftColX, y, colW, 18).build());
            y += 20;
        }

        // Right column: Toggles & Glow Marker shortcut (5 items max at 20px spacing fits above footer)
        int ry = topPos + 44;
        addRenderableWidget(Button.builder(
            toggleLabel("screen.loottickets.wand_glasses.toggle.chest_extract", wandState.chestExtractionEnabled()),
            btn -> {
                wandState = wandState.withSettings(
                    wandState.activeMode(),
                    !wandState.chestExtractionEnabled(),
                    wandState.brushEnabled(),
                    wandState.silkTouchEnabled(),
                    wandState.shearsEnabled()
                );
                syncToServer(true, false);
                init();
            }
        ).bounds(rightColX, ry, colW, 18).build());
        ry += 20;

        if (wandState.brushPower()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.brush_power", wandState.brushEnabled()),
                btn -> {
                    wandState = wandState.withSettings(
                        wandState.activeMode(),
                        wandState.chestExtractionEnabled(),
                        !wandState.brushEnabled(),
                        wandState.silkTouchEnabled(),
                        wandState.shearsEnabled()
                    );
                    syncToServer(true, false);
                    init();
                }
            ).bounds(rightColX, ry, colW, 18).build());
            ry += 20;
        }

        if (wandState.silkTouch()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.silk_touch", wandState.silkTouchEnabled()),
                btn -> {
                    wandState = wandState.withSettings(
                        wandState.activeMode(),
                        wandState.chestExtractionEnabled(),
                        wandState.brushEnabled(),
                        !wandState.silkTouchEnabled(),
                        wandState.shearsEnabled()
                    );
                    syncToServer(true, false);
                    init();
                }
            ).bounds(rightColX, ry, colW, 18).build());
            ry += 20;
        }

        if (wandState.toolShears()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.shears", wandState.shearsEnabled()),
                btn -> {
                    wandState = wandState.withSettings(
                        wandState.activeMode(),
                        wandState.chestExtractionEnabled(),
                        wandState.brushEnabled(),
                        wandState.silkTouchEnabled(),
                        !wandState.shearsEnabled()
                    );
                    syncToServer(true, false);
                    init();
                }
            ).bounds(rightColX, ry, colW, 18).build());
            ry += 20;
        }

        if (wandState.glowMarker()) {
            addRenderableWidget(Button.builder(
                Component.translatable("screen.loottickets.wand_glasses.edit_glow_marker")
                    .withStyle(ChatFormatting.YELLOW),
                btn -> {
                    Player player = Minecraft.getInstance().player;
                    if (player != null) {
                        ItemStack held = player.getItemInHand(hand);
                        if (held.is(ModItems.TICKET_EXTRACTOR.get())) {
                            GlowMarkerClientHelper.openScreen(
                                hand,
                                GlowMarkerItem.getData(held),
                                GlowMarkerItem.getRecents(held),
                                null
                            );
                        }
                    }
                }
            ).bounds(rightColX, ry, colW, 18).build());
        }
    }

    private void buildGlassesTab() {
        if (!hasGlasses) {
            return;
        }
        int x = leftPos + 12;
        int fullW = PANEL_W - 24;
        int splitLeftW = 166;
        int splitRightX = x + splitLeftW + 6;
        int splitRightW = fullW - splitLeftW - 6;
        int y = topPos + 42;

        // Night Vision (always available)
        addRenderableWidget(Button.builder(
            toggleLabel("screen.loottickets.wand_glasses.toggle.night_vision", glassesState.nightVisionEnabled()),
            btn -> {
                glassesState = glassesState.withToggles(
                    !glassesState.nightVisionEnabled(),
                    glassesState.mobOutlinesEnabled(),
                    glassesState.chestVisionEnabled(),
                    glassesState.chestVisionAllChests(),
                    glassesState.structureSightEnabled(),
                    glassesState.trailVisionEnabled(),
                    glassesState.trailFollowForward()
                );
                syncToServer(false, true);
                init();
            }
        ).bounds(x, y, fullW, 18).build());
        y += 22;

        // Echo Sight (Mob Outlines)
        if (glassesState.mobOutlines()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.mob_outlines", glassesState.mobOutlinesEnabled()),
                btn -> {
                    glassesState = glassesState.withToggles(
                        glassesState.nightVisionEnabled(),
                        !glassesState.mobOutlinesEnabled(),
                        glassesState.chestVisionEnabled(),
                        glassesState.chestVisionAllChests(),
                        glassesState.structureSightEnabled(),
                        glassesState.trailVisionEnabled(),
                        glassesState.trailFollowForward()
                    );
                    syncToServer(false, true);
                    init();
                }
            ).bounds(x, y, fullW, 18).build());
            y += 22;
        }

        // Chest Vision + [Loot Only / All Chests]
        if (glassesState.chestVision()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.chest_vision", glassesState.chestVisionEnabled()),
                btn -> {
                    glassesState = glassesState.withToggles(
                        glassesState.nightVisionEnabled(),
                        glassesState.mobOutlinesEnabled(),
                        !glassesState.chestVisionEnabled(),
                        glassesState.chestVisionAllChests(),
                        glassesState.structureSightEnabled(),
                        glassesState.trailVisionEnabled(),
                        glassesState.trailFollowForward()
                    );
                    syncToServer(false, true);
                    init();
                }
            ).bounds(x, y, splitLeftW, 18).build());

            Component modeText = Component.translatable(glassesState.chestVisionAllChests()
                    ? "screen.loottickets.wand_glasses.chest_mode.all"
                    : "screen.loottickets.wand_glasses.chest_mode.loot")
                .withStyle(glassesState.chestVisionAllChests() ? ChatFormatting.AQUA : ChatFormatting.GOLD);
            addRenderableWidget(Button.builder(modeText, btn -> {
                glassesState = glassesState.withToggles(
                    glassesState.nightVisionEnabled(),
                    glassesState.mobOutlinesEnabled(),
                    glassesState.chestVisionEnabled(),
                    !glassesState.chestVisionAllChests(),
                    glassesState.structureSightEnabled(),
                    glassesState.trailVisionEnabled(),
                    glassesState.trailFollowForward()
                );
                syncToServer(false, true);
                init();
            }).bounds(splitRightX, y, splitRightW, 18).build());
            y += 22;
        }

        // Trail Sight + [Follow Back / Follow Forward]
        if (glassesState.trailVision()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.trail_vision", glassesState.trailVisionEnabled()),
                btn -> {
                    glassesState = glassesState.withToggles(
                        glassesState.nightVisionEnabled(),
                        glassesState.mobOutlinesEnabled(),
                        glassesState.chestVisionEnabled(),
                        glassesState.chestVisionAllChests(),
                        glassesState.structureSightEnabled(),
                        !glassesState.trailVisionEnabled(),
                        glassesState.trailFollowForward()
                    );
                    syncToServer(false, true);
                    init();
                }
            ).bounds(x, y, splitLeftW, 18).build());

            Component dirText = Component.translatable(glassesState.trailFollowForward()
                    ? "screen.loottickets.wand_glasses.trail_dir.forward"
                    : "screen.loottickets.wand_glasses.trail_dir.back")
                .withStyle(glassesState.trailFollowForward() ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            addRenderableWidget(Button.builder(dirText, btn -> {
                glassesState = glassesState.withToggles(
                    glassesState.nightVisionEnabled(),
                    glassesState.mobOutlinesEnabled(),
                    glassesState.chestVisionEnabled(),
                    glassesState.chestVisionAllChests(),
                    glassesState.structureSightEnabled(),
                    glassesState.trailVisionEnabled(),
                    !glassesState.trailFollowForward()
                );
                syncToServer(false, true);
                init();
            }).bounds(splitRightX, y, splitRightW, 18).build());
            y += 22;
        }

        // Structure Sight
        if (glassesState.structureSight()) {
            addRenderableWidget(Button.builder(
                toggleLabel("screen.loottickets.wand_glasses.toggle.structure_sight", glassesState.structureSightEnabled()),
                btn -> {
                    glassesState = glassesState.withToggles(
                        glassesState.nightVisionEnabled(),
                        glassesState.mobOutlinesEnabled(),
                        glassesState.chestVisionEnabled(),
                        glassesState.chestVisionAllChests(),
                        !glassesState.structureSightEnabled(),
                        glassesState.trailVisionEnabled(),
                        glassesState.trailFollowForward()
                    );
                    syncToServer(false, true);
                    init();
                }
            ).bounds(x, y, fullW, 18).build());
        }
    }

    private Component toggleLabel(String key, boolean enabled) {
        return Component.translatable(key)
            .append(Component.literal(enabled ? ": ON" : ": OFF")
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private void syncToServer(boolean sendWand, boolean sendGlasses) {
        PacketDistributor.sendToServer(new UpdateWandGlassesPayload(
            hand == InteractionHand.MAIN_HAND,
            sendWand && hasWand ? Optional.of(wandState) : Optional.empty(),
            sendGlasses && hasGlasses ? Optional.of(glassesState) : Optional.empty()
        ));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        // Clean dark arcade panel frame
        graphics.fill(leftPos, topPos, leftPos + PANEL_W, topPos + PANEL_H, 0xEE181A24);
        graphics.renderOutline(leftPos, topPos, PANEL_W, PANEL_H, 0xFF4F5A78);
        // Active tab accent bar
        int tabX = onGlassesTab ? (leftPos + 148) : (leftPos + 8);
        graphics.fill(tabX, topPos + 27, tabX + 130, topPos + 29, onGlassesTab ? 0xFF55E0E0 : 0xFFFFC847);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        if (!onGlassesTab && hasWand) {
            graphics.drawString(font,
                Component.translatable("screen.loottickets.wand_glasses.section.active_mode"),
                leftPos + 12, topPos + 33, 0xFFD9C07A, false);
            graphics.drawString(font,
                Component.translatable("screen.loottickets.wand_glasses.section.passives"),
                leftPos + 150, topPos + 33, 0xFF8CD8FF, false);

            // Bottom summary strip for unlocked mining tools & charges
            int footerY = topPos + PANEL_H - 58;
            graphics.fill(leftPos + 10, footerY, leftPos + PANEL_W - 10, footerY + 28, 0xAA10121A);
            graphics.renderOutline(leftPos + 10, footerY, PANEL_W - 20, 28, 0xFF333B52);

            String toolsLine = buildToolsSummary();
            graphics.drawString(font, toolsLine, leftPos + 15, footerY + 5, 0xFFCDE5FF, false);

            String chargeLine = wandState.usesChargePool()
                ? "Charges: " + currentCharges + " / " + maxCharges + " (regrows automatically)"
                : "Add tools or utility upgrades at a Prize Counter";
            graphics.drawString(font, chargeLine, leftPos + 15, footerY + 16, 0xFF9EA8C0, false);
        } else if (onGlassesTab && hasGlasses) {
            graphics.drawString(font,
                Component.translatable("screen.loottickets.wand_glasses.section.optics"),
                leftPos + 12, topPos + 32, 0xFF7BE8E8, false);

            // Bottom passive upgrades summary box
            int footerY = topPos + PANEL_H - 58;
            graphics.fill(leftPos + 10, footerY, leftPos + PANEL_W - 10, footerY + 28, 0xAA10121A);
            graphics.renderOutline(leftPos + 10, footerY, PANEL_W - 20, 28, 0xFF333B52);

            String passives = buildGlassesPassivesSummary();
            graphics.drawString(font, "Passives: " + passives, leftPos + 15, footerY + 5, 0xFFCFFFE0, false);
            graphics.drawString(font,
                glassesState.hasAny()
                    ? "Right-click a Trail Flag with Trail Sight ON to view path"
                    : "Add upgrades to your Sunglasses at a Prize Counter",
                leftPos + 15, footerY + 16, 0xFF9EA8C0, false);
        } else {
            graphics.drawCenteredString(font,
                Component.translatable("screen.loottickets.wand_glasses.none_equipped"),
                leftPos + PANEL_W / 2, topPos + PANEL_H / 2 - 6, 0xFFAAAAAA);
        }
    }

    private String buildToolsSummary() {
        List<String> tools = new ArrayList<>();
        if (wandState.toolPickaxe()) tools.add("Pick");
        if (wandState.toolShovel()) tools.add("Shovel");
        if (wandState.toolAxe()) tools.add("Axe");
        if (wandState.toolShears()) tools.add("Shears");
        if (tools.isEmpty()) {
            return "Tools: None unlocked";
        }
        return "Tools (" + wandState.getTierName() + "): " + String.join(", ", tools);
    }

    private String buildGlassesPassivesSummary() {
        List<String> list = new ArrayList<>();
        if (glassesState.blindnessImmunity()) list.add("No Blindness");
        if (glassesState.clearUnderwater()) list.add("Clear Water");
        if (glassesState.clearLava()) list.add("Clear Lava");
        if (glassesState.gogglesOfRevealing()) list.add("Revealing");
        return list.isEmpty() ? "None yet" : String.join(" | ", list);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
