package com.leclowndu93150.loottickets.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.function.ToIntFunction;

/**
 * Cauldron-style composter lined with Magma Cube and inlaid with Nether Star trim.
 * Accepts enchanted gear & Enchanted Books via right-click or top hopper (30 total
 * enchantment levels per batch) and outputs Glimmering Gelatin out the bottom or on right-click.
 */
public class EnchantmentCrucibleBlock extends BaseEntityBlock {

    public static final MapCodec<EnchantmentCrucibleBlock> CODEC = simpleCodec(EnchantmentCrucibleBlock::new);
    public static final int FULL_LEVEL = 7;
    public static final int READY_LEVEL = 8;
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, READY_LEVEL);

    private static final VoxelShape INSIDE = Block.box(2.0, 4.0, 2.0, 14.0, 16.0, 14.0);
    private static final VoxelShape SHAPE = Shapes.join(
        Shapes.block(),
        Shapes.or(
            Block.box(0.0, 0.0, 4.0, 16.0, 3.0, 12.0),
            Block.box(4.0, 0.0, 0.0, 12.0, 3.0, 16.0),
            Block.box(2.0, 0.0, 2.0, 14.0, 3.0, 14.0),
            INSIDE
        ),
        BooleanOp.ONLY_FIRST
    );

    private static final DustParticleOptions AMBIENT_GELATIN =
        new DustParticleOptions(new Vector3f(0.85F, 0.36F, 0.96F), 0.7F);

    public EnchantmentCrucibleBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LEVEL, 0));
    }

    public static ToIntFunction<BlockState> lightEmission() {
        return state -> 5 + state.getValue(LEVEL);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnchantmentCrucibleBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return INSIDE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (state.getValue(LEVEL) == FULL_LEVEL && !level.isClientSide) {
            level.scheduleTick(pos, this, EnchantmentCrucibleBlockEntity.SIMMER_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof EnchantmentCrucibleBlockEntity crucible) {
            crucible.finishSimmer();
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hitResult
    ) {
        if (!(level.getBlockEntity(pos) instanceof EnchantmentCrucibleBlockEntity crucible)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // If a batch of output (Gelatin or Cursed Soda) is ready, always let right-click pop it out
        if (state.getValue(LEVEL) == READY_LEVEL || crucible.hasOutput()) {
            if (!level.isClientSide) {
                popOutOutput(level, pos, crucible);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        // Check if the held item has enchantments or curses (gear or Enchanted Book)
        EnchantmentCrucibleBlockEntity.MeltValue value = EnchantmentCrucibleBlockEntity.evaluateItem(stack);
        if (!value.isEmpty()) {
            if (!crucible.canAcceptInput()) {
                if (!level.isClientSide) {
                    sendSimmeringMessage(player, crucible);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }

            if (!level.isClientSide) {
                ItemStack single = stack.copyWithCount(1);
                EnchantmentCrucibleBlockEntity.MeltValue added = crucible.addEnchantedItem(single);
                if (!added.isEmpty()) {
                    stack.consume(1, player);
                    if (crucible.isSimmering()) {
                        if (crucible.getPendingSimmerOutput() == EnchantmentCrucibleBlockEntity.OutputKind.CURSED_SODA) {
                            player.displayClientMessage(
                                Component.translatable("message.loottickets.crucible.brewing_curse", added.curses())
                                    .withStyle(ChatFormatting.DARK_PURPLE),
                                true
                            );
                        } else {
                            player.displayClientMessage(
                                Component.translatable("message.loottickets.crucible.brewing", added.essence())
                                    .withStyle(ChatFormatting.LIGHT_PURPLE),
                                true
                            );
                        }
                    } else {
                        sendAddedProgressMessage(player, crucible, added);
                    }
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof EnchantmentCrucibleBlockEntity crucible)) {
            return InteractionResult.PASS;
        }

        if (state.getValue(LEVEL) == READY_LEVEL || crucible.hasOutput()) {
            if (!level.isClientSide) {
                popOutOutput(level, pos, crucible);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide) {
            if (crucible.isSimmering()) {
                sendSimmeringMessage(player, crucible);
            } else {
                int essence = crucible.getStoredEssence();
                int essenceBatch = EnchantmentCrucibleBlockEntity.getEssencePerBatch();
                int curses = crucible.getStoredCurses();
                int curseBatch = EnchantmentCrucibleBlockEntity.getCursesPerBatch();
                if (curses > 0) {
                    player.displayClientMessage(
                        Component.translatable(
                            "message.loottickets.crucible.progress_both",
                            essence, essenceBatch, curses, curseBatch
                        ).withStyle(ChatFormatting.GRAY),
                        true
                    );
                } else {
                    player.displayClientMessage(
                        Component.translatable(
                            "message.loottickets.crucible.progress",
                            essence, essenceBatch
                        ).withStyle(ChatFormatting.GRAY),
                        true
                    );
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void sendSimmeringMessage(Player player, EnchantmentCrucibleBlockEntity crucible) {
        if (crucible.getPendingSimmerOutput() == EnchantmentCrucibleBlockEntity.OutputKind.CURSED_SODA) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.crucible.simmering_curse")
                    .withStyle(ChatFormatting.DARK_PURPLE),
                true
            );
        } else {
            player.displayClientMessage(
                Component.translatable("message.loottickets.crucible.simmering")
                    .withStyle(ChatFormatting.LIGHT_PURPLE),
                true
            );
        }
    }

    private static void sendAddedProgressMessage(
        Player player,
        EnchantmentCrucibleBlockEntity crucible,
        EnchantmentCrucibleBlockEntity.MeltValue added
    ) {
        int essence = crucible.getStoredEssence();
        int essenceBatch = EnchantmentCrucibleBlockEntity.getEssencePerBatch();
        int curses = crucible.getStoredCurses();
        int curseBatch = EnchantmentCrucibleBlockEntity.getCursesPerBatch();

        if (added.curses() > 0 && added.essence() > 0) {
            player.displayClientMessage(
                Component.translatable(
                    "message.loottickets.crucible.progress_added_both",
                    essence, essenceBatch, added.essence(), curses, curseBatch, added.curses()
                ).withStyle(ChatFormatting.GOLD),
                true
            );
        } else if (added.curses() > 0) {
            player.displayClientMessage(
                Component.translatable(
                    "message.loottickets.crucible.progress_added_curse",
                    curses, curseBatch, added.curses()
                ).withStyle(ChatFormatting.DARK_PURPLE),
                true
            );
        } else {
            player.displayClientMessage(
                Component.translatable(
                    "message.loottickets.crucible.progress_added",
                    essence, essenceBatch, added.essence()
                ).withStyle(ChatFormatting.GOLD),
                true
            );
        }
    }

    private static void popOutOutput(Level level, BlockPos pos, EnchantmentCrucibleBlockEntity crucible) {
        EnchantmentCrucibleBlockEntity.OutputKind kind = crucible.getReadyOutput();
        ItemStack result = crucible.extractOutput();
        if (result.isEmpty()) {
            return;
        }
        Vec3 spawnPos = Vec3.atLowerCornerWithOffset(pos, 0.5, 1.05, 0.5)
            .offsetRandom(level.random, 0.25F);
        ItemEntity itemEntity = new ItemEntity(level, spawnPos.x, spawnPos.y, spawnPos.z, result);
        itemEntity.setDefaultPickUpDelay();
        itemEntity.setDeltaMovement(
            (level.random.nextDouble() - 0.5) * 0.08,
            0.18,
            (level.random.nextDouble() - 0.5) * 0.08
        );
        level.addFreshEntity(itemEntity);
        level.playSound(null, pos, SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1.0F, 1.05F);
        if (kind == EnchantmentCrucibleBlockEntity.OutputKind.CURSED_SODA) {
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.65F, 1.35F);
        } else {
            level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.65F, 1.25F);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof EnchantmentCrucibleBlockEntity crucible && crucible.hasOutput()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, crucible.extractOutput());
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(LEVEL);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int fill = state.getValue(LEVEL);
        double x = pos.getX() + 0.25 + random.nextDouble() * 0.5;
        double z = pos.getZ() + 0.25 + random.nextDouble() * 0.5;

        if (fill == 0) {
            if (random.nextInt(7) == 0) {
                level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 0.35, z, 0.0, 0.015, 0.0);
            }
        } else if (fill < READY_LEVEL) {
            double y = pos.getY() + 0.35 + (fill * 0.09);
            if (random.nextInt(4) == 0) {
                level.addParticle(AMBIENT_GELATIN, x, y, z, 0.0, 0.02, 0.0);
            }
            if (random.nextInt(6) == 0) {
                level.addParticle(ParticleTypes.ENCHANT, x, y + 0.35, z, 0.0, -0.15, 0.0);
            }
            if (fill == FULL_LEVEL && random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.04, 0.0);
            }
        } else {
            // Ready Glimmering Gelatin sparkles on top!
            if (random.nextInt(2) == 0) {
                level.addParticle(AMBIENT_GELATIN, x, pos.getY() + 1.06, z, 0.0, 0.025, 0.0);
            }
            if (random.nextInt(5) == 0) {
                level.addParticle(ParticleTypes.END_ROD, x, pos.getY() + 1.08, z, 0.0, 0.015, 0.0);
            }
        }
    }
}
