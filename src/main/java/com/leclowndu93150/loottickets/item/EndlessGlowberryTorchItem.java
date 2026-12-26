package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.block.GlowberrySplotchBlock;
import com.leclowndu93150.loottickets.component.RechargeableChargeData;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

public class EndlessGlowberryTorchItem extends Item {

    public EndlessGlowberryTorchItem(Properties properties) {
        super(properties);
    }

    public static int getMaxCharges() {
        return Math.max(0, Config.glowberryMaxCharges);
    }

    public static int getRechargeTicksPerCharge() {
        return Math.max(20, Config.glowberryRechargeSeconds * 20);
    }

    public static int getCurrentCharges(ItemStack stack, Level level) {
        int max = getMaxCharges();
        if (max <= 0) {
            return Integer.MAX_VALUE;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        if (data == null) {
            return max;
        }
        return data.computeCurrentCharges(level.getGameTime(), max, getRechargeTicksPerCharge());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos clickedPos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        BlockPlaceContext placeContext = new BlockPlaceContext(context);

        GlowberrySplotchBlock splotchBlock = ModBlocks.GLOWBERRY_SPLOTCH.get();
        BlockState clickedState = level.getBlockState(clickedPos);

        BlockPos placePos;
        BlockState newState = null;

        if (clickedState.canBeReplaced(placeContext) && !clickedState.is(splotchBlock)) {
            placePos = clickedPos;
            newState = splotchBlock.getStateForPlacement(placeContext);
        } else {
            placePos = clickedPos.relative(clickedFace);
            BlockState existingState = level.getBlockState(placePos);
            if (existingState.is(splotchBlock) || existingState.canBeReplaced(placeContext)) {
                newState = splotchBlock.getStateForPlacement(existingState, level, placePos, clickedFace.getOpposite());
            }
            if (newState == null && clickedState.is(splotchBlock)) {
                placePos = clickedPos;
                newState = splotchBlock.getStateForPlacement(placeContext);
            }
        }

        if (newState == null) {
            return InteractionResult.PASS;
        }

        if (player != null && !player.mayUseItemAt(placePos, clickedFace, stack)) {
            return InteractionResult.FAIL;
        }

        int maxCharges = getMaxCharges();
        boolean useCharges = maxCharges > 0 && (player == null || !player.getAbilities().instabuild);
        if (useCharges) {
            int rechargeTicks = getRechargeTicksPerCharge();
            RechargeableChargeData existing = stack.get(ModDataComponents.ITEM_CHARGES.get());
            int available = existing == null
                ? maxCharges
                : existing.computeCurrentCharges(level.getGameTime(), maxCharges, rechargeTicks);

            if (available <= 0) {
                if (!level.isClientSide && player != null) {
                    int ticksLeft = existing != null
                        ? existing.ticksUntilNextCharge(level.getGameTime(), maxCharges, rechargeTicks)
                        : rechargeTicks;
                    int secondsLeft = Math.max(1, (ticksLeft + 19) / 20);
                    player.displayClientMessage(
                        Component.translatable("message.loottickets.glowberry_torch.recharging", secondsLeft)
                            .withStyle(ChatFormatting.GOLD),
                        true
                    );
                    level.playSound(
                        null, player.blockPosition(),
                        SoundEvents.CAVE_VINES_STEP, SoundSource.PLAYERS,
                        0.6F, 0.75F
                    );
                }
                return InteractionResult.FAIL;
            }

            if (!level.isClientSide) {
                RechargeableChargeData updated = RechargeableChargeData.consumeOne(
                    existing, level.getGameTime(), maxCharges, rechargeTicks
                );
                if (updated != null) {
                    stack.set(ModDataComponents.ITEM_CHARGES.get(), updated);
                }
            }
        }

        if (!level.isClientSide) {
            level.setBlock(placePos, newState, Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(
                null, placePos,
                SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS,
                0.75F, 0.9F + level.random.nextFloat() * 0.25F
            );
            level.gameEvent(player, GameEvent.BLOCK_PLACE, placePos);

            if (level instanceof ServerLevel serverLevel) {
                double px = placePos.getX() + 0.5 - clickedFace.getStepX() * 0.35;
                double py = placePos.getY() + 0.5 - clickedFace.getStepY() * 0.35;
                double pz = placePos.getZ() + 0.5 - clickedFace.getStepZ() * 0.35;
                serverLevel.sendParticles(ParticleTypes.GLOW, px, py, pz, 5, 0.16, 0.16, 0.16, 0.02);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || level.getGameTime() % 20L != 0L) {
            return;
        }
        int maxCharges = getMaxCharges();
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        if (data == null) {
            return;
        }
        if (maxCharges <= 0) {
            stack.remove(ModDataComponents.ITEM_CHARGES.get());
            return;
        }
        RechargeableChargeData refreshed = data.refresh(level.getGameTime(), maxCharges, getRechargeTicksPerCharge());
        if (refreshed == null) {
            stack.remove(ModDataComponents.ITEM_CHARGES.get());
        } else if (!refreshed.equals(data)) {
            stack.set(ModDataComponents.ITEM_CHARGES.get(), refreshed);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        int maxCharges = getMaxCharges();
        if (maxCharges <= 0) {
            return false;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        return data != null && data.charges() < maxCharges;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int maxCharges = getMaxCharges();
        if (maxCharges <= 0) {
            return 13;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        int current = data == null ? maxCharges : Mth.clamp(data.charges(), 0, maxCharges);
        return Math.round(13.0F * current / maxCharges);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int maxCharges = getMaxCharges();
        if (maxCharges <= 0) {
            return 0xFFCC33;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        int current = data == null ? maxCharges : Mth.clamp(data.charges(), 0, maxCharges);
        float frac = (float) current / maxCharges;
        // Hue shifts smoothly from deep red-orange (0.03) when empty to golden glowberry yellow (0.14) when full
        return Mth.hsvToRgb(0.03F + frac * 0.11F, 0.90F, 0.95F);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String flavor = Component.translatable("item.loottickets.endless_glowberry_torch.flavor").getString();
        for (String line : wrapText(flavor, 42)) {
            tooltipComponents.add(Component.literal(line).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        tooltipComponents.add(Component.translatable("item.loottickets.endless_glowberry_torch.tooltip")
            .withStyle(ChatFormatting.GRAY));
        int maxCharges = getMaxCharges();
        if (maxCharges > 0) {
            RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
            int current = data == null ? maxCharges : Mth.clamp(data.charges(), 0, maxCharges);
            tooltipComponents.add(Component.translatable(
                "item.loottickets.endless_glowberry_torch.charges",
                current, maxCharges, Config.glowberryRechargeSeconds
            ).withStyle(current > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static List<String> wrapText(String text, int maxLineLength) {
        List<String> lines = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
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
