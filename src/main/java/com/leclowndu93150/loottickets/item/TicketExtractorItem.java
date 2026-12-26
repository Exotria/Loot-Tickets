package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.block.GlowMarkBlock;
import com.leclowndu93150.loottickets.block.GlowSymbolMarkBlockEntity;
import com.leclowndu93150.loottickets.block.GlowTextMarkBlockEntity;
import com.leclowndu93150.loottickets.block.GlowberrySplotchBlock;
import com.leclowndu93150.loottickets.block.TrailFlagBlock;
import com.leclowndu93150.loottickets.client.GlowMarkerClientHelper;
import com.leclowndu93150.loottickets.client.WandGlassesClientHelper;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.RechargeableChargeData;
import com.leclowndu93150.loottickets.component.WandUpgrades;
import com.leclowndu93150.loottickets.entity.SilklineSpiderEntity;
import com.leclowndu93150.loottickets.event.WebshaftDigManager;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.ArrayList;
import java.util.List;

/**
 * Modular Ticket Wand ({@code loottickets:ticket_extractor}).
 * Extracts Loot Tickets from unopened chests by default, and can be upgraded at the Prize Counter
 * with Brush Power, absorbed cave exploration tools, Trail Flags, unenchantable multi-tool mining
 * (capped at Diamond tier) + Spider Silk Touch, all powered by a shared rechargeable charge pool.
 */
public class TicketExtractorItem extends Item {

    public static final int COST_MINING = 1;
    public static final int COST_LIGHT_OR_FLAG = 1;
    public static final int COST_SPIDER_TOOL = 4;

    public TicketExtractorItem(Properties properties) {
        super(properties);
    }

    public static WandUpgrades getUpgrades(ItemStack stack) {
        WandUpgrades upgrades = stack.get(ModDataComponents.WAND_UPGRADES.get());
        return upgrades != null ? upgrades.sanitized() : WandUpgrades.EMPTY;
    }

    public static void setUpgrades(ItemStack stack, WandUpgrades upgrades) {
        if (upgrades == null || (!upgrades.hasAnyUpgrade() && upgrades.chestExtractionEnabled())) {
            stack.remove(ModDataComponents.WAND_UPGRADES.get());
            return;
        }
        stack.set(ModDataComponents.WAND_UPGRADES.get(), upgrades.sanitized());
    }

    public static int getMaxCharges() {
        return Math.max(0, Config.wandMaxCharges);
    }

    public static int getRechargeTicksPerCharge() {
        return Math.max(20, Config.wandRechargeSeconds * 20);
    }

    public static int getCachedCharges(ItemStack stack) {
        int max = getMaxCharges();
        if (max <= 0) {
            return Integer.MAX_VALUE;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        return data == null ? max : Mth.clamp(data.charges(), 0, max);
    }

    public static int getCurrentCharges(ItemStack stack, Level level) {
        int max = getMaxCharges();
        if (max <= 0) {
            return Integer.MAX_VALUE;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        return data == null ? max : data.computeCurrentCharges(level.getGameTime(), max, getRechargeTicksPerCharge());
    }

    public static boolean tryConsumeCharges(ItemStack stack, Level level, Player player, int cost) {
        if (cost <= 0) {
            return true;
        }
        int max = getMaxCharges();
        if (max <= 0 || (player != null && player.getAbilities().instabuild)) {
            return true;
        }
        int rechargeTicks = getRechargeTicksPerCharge();
        RechargeableChargeData existing = stack.get(ModDataComponents.ITEM_CHARGES.get());
        int available = existing == null
            ? max
            : existing.computeCurrentCharges(level.getGameTime(), max, rechargeTicks);

        if (available < cost) {
            if (!level.isClientSide && player != null) {
                int ticksLeft = existing != null
                    ? existing.ticksUntilNextCharge(level.getGameTime(), max, rechargeTicks)
                    : rechargeTicks;
                int secondsLeft = Math.max(1, (ticksLeft + 19) / 20);
                player.displayClientMessage(
                    Component.translatable("message.loottickets.wand.low_charges", cost, available, secondsLeft)
                        .withStyle(ChatFormatting.GOLD),
                    true
                );
                level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 0.5F);
            }
            return false;
        }

        if (!level.isClientSide) {
            RechargeableChargeData updated = existing;
            for (int i = 0; i < cost; i++) {
                updated = RechargeableChargeData.consumeOne(updated, level.getGameTime(), max, rechargeTicks);
                if (updated == null) break;
            }
            if (updated != null) {
                stack.set(ModDataComponents.ITEM_CHARGES.get(), updated);
            }
        }
        return true;
    }

    // --- Unenchantable + Multi-Tool + Spider Silk Touch ---

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }

    private boolean isSpiderSilkActive(ItemStack stack) {
        WandUpgrades u = getUpgrades(stack);
        return u.silkTouch() && u.silkTouchEnabled() && getCachedCharges(stack) > 0;
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        if (enchantment.is(Enchantments.SILK_TOUCH) && isSpiderSilkActive(stack)) {
            return 1;
        }
        return super.getEnchantmentLevel(stack, enchantment);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        ItemEnchantments base = super.getAllEnchantments(stack, lookup);
        if (!isSpiderSilkActive(stack)) {
            return base;
        }
        var silkOpt = lookup.get(Enchantments.SILK_TOUCH);
        if (silkOpt.isEmpty()) {
            return base;
        }
        ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(base);
        mut.upgrade(silkOpt.get(), 1);
        return mut.toImmutable();
    }

    private boolean matchesUnlockedTool(WandUpgrades u, BlockState state) {
        if (u.toolPickaxe() && state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return true;
        if (u.toolShovel() && state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return true;
        if (u.toolAxe() && state.is(BlockTags.MINEABLE_WITH_AXE)) return true;
        if (u.toolShears() && u.shearsEnabled() && isShearsTarget(state)) return true;
        return false;
    }

    private static boolean isShearsTarget(BlockState state) {
        return state.is(Blocks.COBWEB) || state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL)
            || state.is(Blocks.VINE) || state.is(Blocks.GLOW_LICHEN) || state.is(ModBlocks.WEBSHAFT.get());
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        WandUpgrades u = getUpgrades(stack);
        if (!u.hasAnyMiningTool() || getCachedCharges(stack) <= 0) {
            return super.getDestroySpeed(stack, state);
        }
        if (u.toolShears() && u.shearsEnabled()) {
            if (state.is(Blocks.COBWEB) || state.is(BlockTags.LEAVES)) {
                return 15.0F;
            }
            if (state.is(BlockTags.WOOL)) {
                return 5.0F;
            }
        }
        if (matchesUnlockedTool(u, state)) {
            return switch (u.toolTier()) {
                case WandUpgrades.TIER_DIAMOND -> 8.5F;
                case WandUpgrades.TIER_IRON -> 6.5F;
                default -> 4.5F;
            };
        }
        return super.getDestroySpeed(stack, state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        WandUpgrades u = getUpgrades(stack);
        if (!u.hasAnyMiningTool() || getCachedCharges(stack) <= 0) {
            return super.isCorrectToolForDrops(stack, state);
        }
        if (u.toolShears() && u.shearsEnabled() && (state.is(Blocks.COBWEB) || state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL))) {
            return true;
        }
        if (!matchesUnlockedTool(u, state)) {
            return false;
        }
        return switch (u.toolTier()) {
            case WandUpgrades.TIER_DIAMOND -> !state.is(BlockTags.INCORRECT_FOR_DIAMOND_TOOL);
            case WandUpgrades.TIER_IRON -> !state.is(BlockTags.INCORRECT_FOR_IRON_TOOL) && !state.is(BlockTags.NEEDS_DIAMOND_TOOL);
            default -> !state.is(BlockTags.INCORRECT_FOR_STONE_TOOL)
                && !state.is(BlockTags.NEEDS_IRON_TOOL)
                && !state.is(BlockTags.NEEDS_DIAMOND_TOOL);
        };
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility itemAbility) {
        WandUpgrades u = getUpgrades(stack);
        if (getCachedCharges(stack) <= 0) {
            return super.canPerformAction(stack, itemAbility);
        }
        if (u.toolPickaxe() && itemAbility == ItemAbilities.PICKAXE_DIG) return true;
        if (u.toolShovel() && itemAbility == ItemAbilities.SHOVEL_DIG) return true;
        if (u.toolAxe() && itemAbility == ItemAbilities.AXE_DIG) return true;
        if (u.toolShears() && u.shearsEnabled() && (itemAbility == ItemAbilities.SHEARS_DIG || itemAbility == ItemAbilities.SHEARS_HARVEST)) return true;
        return super.canPerformAction(stack, itemAbility);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miningEntity) {
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0.0F && miningEntity instanceof Player player) {
            WandUpgrades u = getUpgrades(stack);
            if (u.hasAnyMiningTool() && (matchesUnlockedTool(u, state) || isSpiderSilkActive(stack))) {
                tryConsumeCharges(stack, level, player, COST_MINING);
            }
        }
        return super.mineBlock(stack, level, state, pos, miningEntity);
    }

    // --- Shift-Right-Click Unified Config GUI & Active Mode Dispatch ---

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        WandUpgrades upgrades = getUpgrades(stack);

        if (player.isShiftKeyDown()) {
            if (upgrades.hasAnyUpgrade() || ChilledSunglassesItem.isWearingSunglasses(player)) {
                openUnifiedGui(level, player, usedHand);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            return InteractionResultHolder.pass(stack);
        }

        return switch (upgrades.activeMode()) {
            case WEBSHAFT_WEAVER -> useWebshaftInAir(level, player, stack);
            case SILKLINE_SLINGER -> useSilkline(level, player, stack);
            default -> InteractionResultHolder.pass(stack);
        };
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        InteractionHand hand = context.getHand();
        WandUpgrades upgrades = getUpgrades(stack);

        if (player.isShiftKeyDown()) {
            // If aiming at a GlowMarkBlock while Glow Marker is installed, open Glow Marker in-place editor!
            if (upgrades.glowMarker() && upgrades.activeMode() == WandUpgrades.WandMode.GLOW_MARKER) {
                BlockPos clickedPos = context.getClickedPos();
                BlockState clickedState = level.getBlockState(clickedPos);
                BlockPos editPos = null;
                if (clickedState.getBlock() instanceof GlowMarkBlock) {
                    editPos = clickedPos;
                } else {
                    BlockPos adj = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(context.getClickedFace());
                    BlockState adjState = level.getBlockState(adj);
                    if (adjState.getBlock() instanceof GlowMarkBlock && adjState.getValue(GlowMarkBlock.FACING) == context.getClickedFace()) {
                        editPos = adj;
                    }
                }
                if (editPos != null && level.mayInteract(player, editPos)) {
                    GlowMarkerData initial = null;
                    if (level.getBlockEntity(editPos) instanceof GlowSymbolMarkBlockEntity symBe) {
                        initial = symBe.toMarkerData();
                    } else if (level.getBlockEntity(editPos) instanceof GlowTextMarkBlockEntity textBe) {
                        initial = textBe.toMarkerData();
                    }
                    if (initial != null) {
                        if (level.isClientSide) {
                            GlowMarkerClientHelper.openScreen(hand, initial, GlowMarkerItem.getRecents(stack), editPos);
                        } else {
                            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.7F, 1.15F);
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
            }

            if (upgrades.hasAnyUpgrade() || ChilledSunglassesItem.isWearingSunglasses(player)) {
                openUnifiedGui(level, player, hand);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return InteractionResult.PASS;
        }

        return switch (upgrades.activeMode()) {
            case GLOWBERRY_TORCH -> placeGlowberrySplotch(context, stack);
            case GLOW_MARKER -> placeGlowMarker(context, stack);
            case TRAIL_FLAG -> placeTrailFlag(context, stack);
            case WEBSHAFT_WEAVER -> useWebshaftOnBlock(context, stack);
            case SILKLINE_SLINGER -> {
                var res = useSilkline(level, player, stack);
                yield res.getResult();
            }
            case NONE -> InteractionResult.PASS;
        };
    }

    private static void openUnifiedGui(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            WandGlassesClientHelper.openScreen(hand, false);
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.65F, 1.2F);
        }
    }

    private InteractionResult placeGlowberrySplotch(UseOnContext context, ItemStack stack) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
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
        if (!tryConsumeCharges(stack, level, player, COST_LIGHT_OR_FLAG)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            level.setBlock(placePos, newState, Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(null, placePos, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 0.75F, 0.9F + level.random.nextFloat() * 0.25F);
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

    private InteractionResult placeGlowMarker(UseOnContext context, ItemStack stack) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        GlowMarkerData data = GlowMarkerItem.getData(stack);

        if (data.isTextMode() && !data.hasText()) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.glow_marker.empty_text").withStyle(ChatFormatting.YELLOW),
                    true
                );
            }
            return InteractionResult.FAIL;
        }

        BlockState clickedState = level.getBlockState(clickedPos);
        Direction orientation = player != null ? player.getDirection() : Direction.NORTH;

        if (clickedState.getBlock() instanceof GlowMarkBlock) {
            if (!tryConsumeCharges(stack, level, player, COST_LIGHT_OR_FLAG)) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                GlowMarkerItem.placeOrRepaintMark(level, clickedPos,
                    clickedState.getValue(GlowMarkBlock.FACING),
                    clickedState.getValue(GlowMarkBlock.WATERLOGGED),
                    data, orientation);
                GlowMarkerItem.playMarkEffects(level, clickedPos, clickedState.getValue(GlowMarkBlock.FACING));
                GlowMarkerItem.recordRecent(stack, data);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos placePos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(clickedFace);
        BlockState existing = level.getBlockState(placePos);
        if (existing.getBlock() instanceof GlowMarkBlock && existing.getValue(GlowMarkBlock.FACING) == clickedFace) {
            if (!tryConsumeCharges(stack, level, player, COST_LIGHT_OR_FLAG)) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                GlowMarkerItem.placeOrRepaintMark(level, placePos, clickedFace, existing.getValue(GlowMarkBlock.WATERLOGGED), data, orientation);
                GlowMarkerItem.playMarkEffects(level, placePos, clickedFace);
                GlowMarkerItem.recordRecent(stack, data);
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
        if (!tryConsumeCharges(stack, level, player, COST_LIGHT_OR_FLAG)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            GlowMarkerItem.placeOrRepaintMark(level, placePos, clickedFace, waterlogged, data, orientation);
            level.gameEvent(player, GameEvent.BLOCK_PLACE, placePos);
            GlowMarkerItem.playMarkEffects(level, placePos, clickedFace);
            GlowMarkerItem.recordRecent(stack, data);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult placeTrailFlag(UseOnContext context, ItemStack stack) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPos placePos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(face);

        if (!TrailFlagBlock.canPlaceAt(level, placePos, player, stack)) {
            return InteractionResult.FAIL;
        }
        if (!tryConsumeCharges(stack, level, player, COST_LIGHT_OR_FLAG)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            TrailFlagBlock.placeFromWand(serverLevel, placePos, face, serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult useWebshaftOnBlock(UseOnContext context, ItemStack stack) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.PASS;
        }
        if (!tryConsumeCharges(stack, level, player, COST_SPIDER_TOOL)) {
            return InteractionResult.FAIL;
        }
        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPos startPos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(context.getClickedFace());
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            int cooldown = Math.max(0, Config.webshaftCooldownTicks);
            if (cooldown > 0) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            serverLevel.playSound(null, startPos, SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.55F, 1.55F);
            serverLevel.playSound(null, startPos, SoundEvents.COBWEB_PLACE, SoundSource.PLAYERS, 0.7F, 1.15F);
            WebshaftDigManager.deploy(serverLevel, startPos, player instanceof ServerPlayer sp ? sp : null);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResultHolder<ItemStack> useWebshaftInAir(Level level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!tryConsumeCharges(stack, level, player, COST_SPIDER_TOOL)) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            int cooldown = Math.max(0, Config.webshaftCooldownTicks);
            if (cooldown > 0) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            BlockPos startPos = player.blockPosition();
            serverLevel.playSound(null, startPos, SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.55F, 1.55F);
            serverLevel.playSound(null, startPos, SoundEvents.COBWEB_PLACE, SoundSource.PLAYERS, 0.7F, 1.15F);
            WebshaftDigManager.deploy(serverLevel, startPos, player instanceof ServerPlayer sp ? sp : null);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private InteractionResultHolder<ItemStack> useSilkline(Level level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        BlockPos anchorPos = null;
        if (player.onGround()) {
            BlockPos onPos = player.getOnPos();
            if (!level.getBlockState(onPos).isAir() && !level.getBlockState(onPos).canBeReplaced()) {
                anchorPos = onPos;
            } else {
                BlockPos below = player.blockPosition().below();
                if (!level.getBlockState(below).isAir() && !level.getBlockState(below).canBeReplaced()) {
                    anchorPos = below;
                }
            }
        }
        if (anchorPos == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.silkline_slinger.midair").withStyle(ChatFormatting.YELLOW),
                    true
                );
                level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.45F, 1.25F);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!tryConsumeCharges(stack, level, player, COST_SPIDER_TOOL)) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            int cooldown = Math.max(0, Config.silklineCooldownTicks);
            if (cooldown > 0) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            SilklineSpiderEntity spider = new SilklineSpiderEntity(serverLevel, player, anchorPos);
            spider.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.42F, 0.5F);
            serverLevel.addFreshEntity(spider);
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.65F, 0.9F + level.random.nextFloat() * 0.2F);
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.45F, 1.65F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    // --- Charge Pool Ticking & Durability Bar ---

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || level.getGameTime() % 20L != 0L) {
            return;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        if (data == null) {
            return;
        }
        int max = getMaxCharges();
        if (max <= 0) {
            stack.remove(ModDataComponents.ITEM_CHARGES.get());
            return;
        }
        RechargeableChargeData refreshed = data.refresh(level.getGameTime(), max, getRechargeTicksPerCharge());
        if (refreshed == null) {
            stack.remove(ModDataComponents.ITEM_CHARGES.get());
        } else if (!refreshed.equals(data)) {
            stack.set(ModDataComponents.ITEM_CHARGES.get(), refreshed);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        if (!getUpgrades(stack).usesChargePool() || getMaxCharges() <= 0) {
            return false;
        }
        RechargeableChargeData data = stack.get(ModDataComponents.ITEM_CHARGES.get());
        return data != null && data.charges() < getMaxCharges();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int max = getMaxCharges();
        if (max <= 0) return 13;
        return Math.round(13.0F * getCachedCharges(stack) / max);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int max = getMaxCharges();
        if (max <= 0) return 0x4CE8E0;
        float frac = (float) getCachedCharges(stack) / max;
        return Mth.hsvToRgb(0.06F + frac * 0.44F, 0.85F, 0.95F);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getUpgrades(stack).hasAnyUpgrade() || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        WandUpgrades u = getUpgrades(stack);
        tooltipComponents.add(Component.translatable("item.loottickets.ticket_extractor.tooltip")
            .withStyle(ChatFormatting.GRAY));

        if (u.hasAnyUpgrade()) {
            tooltipComponents.add(
                Component.translatable("item.loottickets.wand.active_mode",
                    Component.translatable("gui.loottickets.wand.mode." + u.activeMode().id))
                    .withStyle(ChatFormatting.AQUA)
            );

            if (u.hasAnyMiningTool()) {
                List<String> tools = new ArrayList<>();
                if (u.toolPickaxe()) tools.add("Pickaxe");
                if (u.toolShovel()) tools.add("Shovel");
                if (u.toolAxe()) tools.add("Axe");
                if (u.toolShears()) tools.add("Shears");
                tooltipComponents.add(
                    Component.literal(" • Multi-Tool (" + u.getTierName() + "): " + String.join(", ", tools))
                        .withStyle(ChatFormatting.GOLD)
                );
            }
            if (u.silkTouch()) {
                tooltipComponents.add(
                    Component.literal(" • Spider Silk Touch" + (u.silkTouchEnabled() ? " [ON]" : " [OFF]"))
                        .withStyle(u.silkTouchEnabled() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_GRAY)
                );
            }
            if (u.brushPower()) {
                tooltipComponents.add(
                    Component.literal(" • Archaeology Brush" + (u.brushEnabled() ? " [ON]" : " [OFF]"))
                        .withStyle(u.brushEnabled() ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY)
                );
            }
            if (u.usesChargePool() && getMaxCharges() > 0) {
                int current = getCachedCharges(stack);
                tooltipComponents.add(
                    Component.translatable("item.loottickets.wand.charges", current, getMaxCharges(), Config.wandRechargeSeconds)
                        .withStyle(current > 0 ? ChatFormatting.AQUA : ChatFormatting.RED)
                );
            }
            tooltipComponents.add(
                Component.translatable("item.loottickets.wand.config_hint").withStyle(ChatFormatting.DARK_GRAY)
            );
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
