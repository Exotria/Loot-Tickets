package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.block.GlowMarkBlock;
import com.leclowndu93150.loottickets.block.GlowSymbolMarkBlockEntity;
import com.leclowndu93150.loottickets.block.GlowTextMarkBlockEntity;
import com.leclowndu93150.loottickets.client.GlowMarkerClientHelper;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.List;

/**
 * Upgraded Endless Glowberry Torch housed in a librarian's brass stylus case.
 * - Shift-right-click: Opens the two-tab Glow Marker GUI (Symbols | Text), 16 vanilla dye colors, and S/M/L/XL sizing.
 * - Right-click on any wall, floor, or ceiling: Places a chunk-baked glowing symbol mark (zero BER cost)
 *   or an optimized 1x1 glowing text mark (light level 15, waterloggable, infinite use).
 */
public class GlowMarkerItem extends Item {

    public GlowMarkerItem(Properties properties) {
        super(properties);
    }

    public static GlowMarkerData getData(ItemStack stack) {
        GlowMarkerData data = stack.get(ModDataComponents.GLOW_MARKER_DATA.get());
        return data != null ? data.sanitized() : GlowMarkerData.DEFAULT;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (player.isShiftKeyDown()) {
            openConfigGui(level, player, usedHand, stack);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        InteractionHand hand = context.getHand();
        ItemStack stack = context.getItemInHand();

        if (player == null) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            openConfigGui(level, player, hand, stack);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        GlowMarkerData data = getData(stack);
        if (data.isTextMode() && !data.hasText()) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.glow_marker.empty_text")
                        .withStyle(ChatFormatting.YELLOW),
                    true
                );
            }
            return InteractionResult.FAIL;
        }

        BlockPos clickedPos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        BlockState clickedState = level.getBlockState(clickedPos);
        Direction orientation = player.getDirection();

        // Repaint an existing GlowMarkBlock in-place (seamlessly swapping symbol <-> text block if mode changed)
        if (clickedState.getBlock() instanceof GlowMarkBlock) {
            if (!level.isClientSide) {
                placeOrRepaintMark(
                    level, clickedPos,
                    clickedState.getValue(GlowMarkBlock.FACING),
                    clickedState.getValue(GlowMarkBlock.WATERLOGGED),
                    data, orientation
                );
                playMarkEffects(level, clickedPos, clickedState.getValue(GlowMarkBlock.FACING));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos placePos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(clickedFace);
        BlockState existing = level.getBlockState(placePos);

        // If target space already has a GlowMarkBlock on the same face, repaint it!
        if (existing.getBlock() instanceof GlowMarkBlock && existing.getValue(GlowMarkBlock.FACING) == clickedFace) {
            if (!level.isClientSide) {
                placeOrRepaintMark(
                    level, placePos,
                    clickedFace,
                    existing.getValue(GlowMarkBlock.WATERLOGGED),
                    data, orientation
                );
                playMarkEffects(level, placePos, clickedFace);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!existing.isAir() && !existing.canBeReplaced()) {
            return InteractionResult.FAIL;
        }

        FluidState fluidState = level.getFluidState(placePos);
        if (!fluidState.isEmpty() && fluidState.getType() != Fluids.WATER) {
            return InteractionResult.FAIL;
        }

        boolean waterlogged = fluidState.getType() == Fluids.WATER;
        Block targetBlock = data.isTextMode() ? ModBlocks.GLOW_TEXT_MARK.get() : ModBlocks.GLOW_SYMBOL_MARK.get();
        BlockState newState = targetBlock.defaultBlockState()
            .setValue(GlowMarkBlock.FACING, clickedFace)
            .setValue(GlowMarkBlock.WATERLOGGED, waterlogged);

        if (!newState.canSurvive(level, placePos)) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            placeOrRepaintMark(level, placePos, clickedFace, waterlogged, data, orientation);
            level.gameEvent(player, GameEvent.BLOCK_PLACE, placePos);
            playMarkEffects(level, placePos, clickedFace);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void placeOrRepaintMark(
        Level level, BlockPos pos, Direction facing, boolean waterlogged,
        GlowMarkerData data, Direction orientation
    ) {
        Block targetBlock = data.isTextMode() ? ModBlocks.GLOW_TEXT_MARK.get() : ModBlocks.GLOW_SYMBOL_MARK.get();
        BlockState current = level.getBlockState(pos);
        if (!current.is(targetBlock)
            || current.getValue(GlowMarkBlock.FACING) != facing
            || current.getValue(GlowMarkBlock.WATERLOGGED) != waterlogged) {
            BlockState nextState = targetBlock.defaultBlockState()
                .setValue(GlowMarkBlock.FACING, facing)
                .setValue(GlowMarkBlock.WATERLOGGED, waterlogged);
            level.setBlock(pos, nextState, Block.UPDATE_ALL);
        }

        if (data.isTextMode()) {
            if (level.getBlockEntity(pos) instanceof GlowTextMarkBlockEntity be) {
                be.setMark(data, orientation);
            }
        } else {
            if (level.getBlockEntity(pos) instanceof GlowSymbolMarkBlockEntity be) {
                be.setMark(data, orientation);
            }
        }
    }

    private static void openConfigGui(Level level, Player player, InteractionHand hand, ItemStack stack) {
        if (level.isClientSide) {
            GlowMarkerClientHelper.openScreen(hand, getData(stack));
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.7F, 1.15F);
        }
    }

    private static void playMarkEffects(Level level, BlockPos pos, Direction facing) {
        level.playSound(
            null, pos, SoundEvents.GLOW_INK_SAC_USE, SoundSource.BLOCKS,
            0.8F, 0.95F + level.random.nextFloat() * 0.2F
        );
        if (level instanceof ServerLevel serverLevel) {
            double px = pos.getX() + 0.5 - facing.getStepX() * 0.38;
            double py = pos.getY() + 0.5 - facing.getStepY() * 0.38;
            double pz = pos.getZ() + 0.5 - facing.getStepZ() * 0.38;
            serverLevel.sendParticles(ParticleTypes.GLOW, px, py, pz, 7, 0.18, 0.18, 0.18, 0.02);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String flavor = Component.translatable("item.loottickets.glow_marker.flavor").getString();
        for (String line : wrapText(flavor, 44)) {
            tooltipComponents.add(Component.literal(line).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }

        GlowMarkerData data = getData(stack);
        String dyeName = GlowMarkerData.formatDyeName(data.getDyeColor());
        String sizeLabel = GlowMarkerData.getSizeLabel(data.size());
        Style colorStyle = Style.EMPTY.withColor(data.getGlowRgb());

        if (data.isTextMode()) {
            String preview;
            if (data.hasText()) {
                String compact = data.text().trim().replaceAll("\\n+", " / ");
                if (compact.length() > 36) {
                    compact = compact.substring(0, 35) + "…";
                }
                preview = "\"" + compact + "\"";
            } else {
                preview = "(No text set)";
            }
            tooltipComponents.add(
                Component.literal("Text: " + preview + " [" + sizeLabel + " • " + dyeName + "]")
                    .withStyle(colorStyle)
            );
        } else {
            tooltipComponents.add(
                Component.literal("Symbol: " + data.getSymbol().getDisplayName() + " [" + sizeLabel + " • " + dyeName + "]")
                    .withStyle(colorStyle)
            );
        }

        tooltipComponents.add(Component.translatable("item.loottickets.glow_marker.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.glow_marker.tooltip_gui")
            .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static List<String> wrapText(String text, int maxLineLength) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            if (!current.isEmpty() && current.length() + 1 + word.length() > maxLineLength) {
                lines.add(current.toString());
                current.setLength(0);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(word);
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }
}
