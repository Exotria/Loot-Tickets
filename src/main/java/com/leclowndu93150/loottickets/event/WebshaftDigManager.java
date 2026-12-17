package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.WebshaftBlock;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Manages active upward-burrowing Webshaft Weaver spiders on the server without spawning
 * a physical colliding entity. Each spider digs at a visible pace, leaves climbable non-sticky
 * Webshaft blocks behind, deletes common terrain filler while dropping ores/crafted blocks,
 * stops safely at block entities / interesting blocks / lava, and halts 2 blocks above a surface
 * when open sky or tall open air is detected overhead.
 */
@EventBusSubscriber(modid = LootTickets.MODID)
public class WebshaftDigManager {

    public static final int MAX_HEIGHT = 64;
    private static final int SURFACE_OVERHANG_BLOCKS = 2;
    private static final int OPEN_AIR_STOP_THRESHOLD = 12;
    private static final float MAX_MINEABLE_HARDNESS = 22.0F;

    private static final DustParticleOptions SPIDER_BODY_DUST = new DustParticleOptions(new Vector3f(0.08F, 0.42F, 0.46F), 1.0F);
    private static final DustParticleOptions SPIDER_EYE_DUST = new DustParticleOptions(new Vector3f(0.95F, 0.14F, 0.18F), 0.65F);
    private static final DustParticleOptions SILK_DUST = new DustParticleOptions(new Vector3f(0.88F, 0.96F, 0.99F), 0.75F);

    private static final Set<Block> PROTECTED_BLOCKS = Set.of(
        Blocks.SPAWNER,
        Blocks.TRIAL_SPAWNER,
        Blocks.VAULT,
        Blocks.BUDDING_AMETHYST,
        Blocks.DRAGON_EGG,
        Blocks.NETHER_PORTAL,
        Blocks.END_PORTAL,
        Blocks.END_GATEWAY,
        Blocks.LODESTONE,
        Blocks.ENCHANTING_TABLE,
        Blocks.BEACON,
        Blocks.ANVIL,
        Blocks.CHIPPED_ANVIL,
        Blocks.DAMAGED_ANVIL,
        Blocks.BELL,
        Blocks.CONDUIT,
        Blocks.HEAVY_CORE,
        Blocks.REINFORCED_DEEPSLATE,
        Blocks.OBSIDIAN,
        Blocks.CRYING_OBSIDIAN,
        Blocks.RESPAWN_ANCHOR,
        Blocks.ANCIENT_DEBRIS
    );

    private static final Set<Block> DELETED_FILLER_BLOCKS = Set.of(
        Blocks.STONE,
        Blocks.COBBLESTONE,
        Blocks.MOSSY_COBBLESTONE,
        Blocks.DEEPSLATE,
        Blocks.COBBLED_DEEPSLATE,
        Blocks.TUFF,
        Blocks.CALCITE,
        Blocks.DRIPSTONE_BLOCK,
        Blocks.POINTED_DRIPSTONE,
        Blocks.ANDESITE,
        Blocks.DIORITE,
        Blocks.GRANITE,
        Blocks.DIRT,
        Blocks.COARSE_DIRT,
        Blocks.ROOTED_DIRT,
        Blocks.GRASS_BLOCK,
        Blocks.PODZOL,
        Blocks.MYCELIUM,
        Blocks.MUD,
        Blocks.PACKED_MUD,
        Blocks.GRAVEL,
        Blocks.SAND,
        Blocks.RED_SAND,
        Blocks.SANDSTONE,
        Blocks.RED_SANDSTONE,
        Blocks.CLAY,
        Blocks.TERRACOTTA,
        Blocks.NETHERRACK,
        Blocks.BASALT,
        Blocks.SMOOTH_BASALT,
        Blocks.BLACKSTONE,
        Blocks.SOUL_SAND,
        Blocks.SOUL_SOIL,
        Blocks.END_STONE,
        Blocks.SNOW,
        Blocks.SNOW_BLOCK,
        Blocks.ICE,
        Blocks.PACKED_ICE,
        Blocks.COBWEB,
        Blocks.SHORT_GRASS,
        Blocks.TALL_GRASS,
        Blocks.FERN,
        Blocks.LARGE_FERN,
        Blocks.DEAD_BUSH,
        Blocks.VINE,
        Blocks.GLOW_LICHEN,
        Blocks.SCULK,
        Blocks.SCULK_VEIN
    );

    private static final List<ActiveShaft> ACTIVE_SHAFTS = new ArrayList<>();

    public static void deploy(ServerLevel level, BlockPos startPos, @Nullable ServerPlayer owner) {
        ACTIVE_SHAFTS.add(new ActiveShaft(level, startPos.immutable(), owner != null ? owner.getUUID() : null));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE_SHAFTS.isEmpty()) {
            return;
        }
        Iterator<ActiveShaft> it = ACTIVE_SHAFTS.iterator();
        while (it.hasNext()) {
            ActiveShaft shaft = it.next();
            if (!shaft.tick()) {
                it.remove();
            }
        }
    }

    private static final double WEBSHAFT_CLIMB_SPEED = 0.28D; // ~5.6 blocks/sec (~2.4x vanilla ladder speed 0.1176)

    @SubscribeEvent
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        if (player.getAbilities().flying || player.isShiftKeyDown() || !player.onClimbable()) {
            return;
        }
        if (!player.getInBlockState().is(ModBlocks.WEBSHAFT.get())
                && !player.level().getBlockState(player.blockPosition()).is(ModBlocks.WEBSHAFT.get())) {
            return;
        }
        net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
        // Vanilla climb sets post-travel y to ~0.1176 when actively ascending; boost smoothly to 0.28 without affecting normal jumps
        if (motion.y > 0.05D && motion.y < WEBSHAFT_CLIMB_SPEED) {
            player.setDeltaMovement(motion.x, WEBSHAFT_CLIMB_SPEED, motion.z);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_SHAFTS.clear();
    }

    private static boolean isProtectedOrInteresting(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.hasBlockEntity() || level.getBlockEntity(pos) != null) {
            return true;
        }
        if (PROTECTED_BLOCKS.contains(state.getBlock())) {
            return true;
        }
        float hardness = state.getDestroySpeed(level, pos);
        return hardness < 0.0F || hardness > MAX_MINEABLE_HARDNESS;
    }

    private static boolean isDeletedFillerBlock(BlockState state) {
        // Never delete ores (vanilla or modded)
        if (state.is(Tags.Blocks.ORES)) {
            return false;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (path.contains("_ore") || path.endsWith("ore")) {
            return false;
        }

        if (DELETED_FILLER_BLOCKS.contains(state.getBlock())) {
            return true;
        }

        return state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(BlockTags.BASE_STONE_NETHER)
            || state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.TERRACOTTA)
            || state.is(Tags.Blocks.STONES)
            || state.is(Tags.Blocks.COBBLESTONES)
            || state.is(Tags.Blocks.GRAVELS)
            || state.is(Tags.Blocks.SANDSTONE_BLOCKS)
            || state.is(Tags.Blocks.END_STONES)
            || state.is(Tags.Blocks.NETHERRACKS);
    }

    private static boolean isOpenAirAbove(ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        if (above.getY() >= level.getMaxBuildHeight()) {
            return true;
        }
        if (level.canSeeSky(above)) {
            return true;
        }
        for (int i = 1; i <= OPEN_AIR_STOP_THRESHOLD; i++) {
            BlockPos checkPos = pos.above(i);
            if (checkPos.getY() >= level.getMaxBuildHeight()) {
                return true;
            }
            if (!level.isLoaded(checkPos)) {
                return false;
            }
            BlockState s = level.getBlockState(checkPos);
            FluidState f = level.getFluidState(checkPos);
            if (s.blocksMotion() || !f.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static void spawnSpiderParticles(ServerLevel level, BlockPos pos, @Nullable BlockState brokenState) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.55;
        double cz = pos.getZ() + 0.5;

        // Cave-spider teal body cluster + twin red eye glints + silk wisps
        level.sendParticles(SPIDER_BODY_DUST, cx, cy, cz, 6, 0.18, 0.14, 0.18, 0.01);
        level.sendParticles(SPIDER_EYE_DUST, cx, cy + 0.15, cz, 2, 0.10, 0.05, 0.10, 0.0);
        level.sendParticles(SILK_DUST, cx, cy - 0.15, cz, 5, 0.28, 0.18, 0.28, 0.02);

        if (brokenState != null && !brokenState.isAir()) {
            level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, brokenState),
                cx, cy + 0.1, cz, 8, 0.24, 0.20, 0.24, 0.08
            );
        }
    }

    private static void spawnStopParticles(ServerLevel level, BlockPos pos, boolean hitObstacle) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        if (hitObstacle) {
            level.sendParticles(ParticleTypes.SMOKE, cx, cy, cz, 6, 0.2, 0.15, 0.2, 0.02);
            level.sendParticles(SPIDER_EYE_DUST, cx, cy, cz, 4, 0.15, 0.1, 0.15, 0.0);
        } else {
            level.sendParticles(SILK_DUST, cx, cy + 0.2, cz, 10, 0.3, 0.2, 0.3, 0.03);
            level.sendParticles(SPIDER_BODY_DUST, cx, cy + 0.2, cz, 5, 0.2, 0.15, 0.2, 0.02);
        }
    }

    private static final class ActiveShaft {
        private final ServerLevel level;
        @Nullable
        private final UUID ownerId;
        private BlockPos currentPos;
        private int stepsTaken = 0;
        private int consecutiveAir = 0;
        private int waitTicks = 0;

        ActiveShaft(ServerLevel level, BlockPos startPos, @Nullable UUID ownerId) {
            this.level = level;
            this.currentPos = startPos;
            this.ownerId = ownerId;
        }

        /**
         * Advances this burrowing spider. Returns true while active, false when finished.
         */
        boolean tick() {
            if (waitTicks > 0) {
                waitTicks--;
                return true;
            }

            if (stepsTaken >= MAX_HEIGHT
                    || currentPos.getY() >= level.getMaxBuildHeight()
                    || !level.isLoaded(currentPos)) {
                spawnStopParticles(level, currentPos.below(), false);
                return false;
            }

            ServerPlayer owner = ownerId != null ? level.getServer().getPlayerList().getPlayer(ownerId) : null;
            if (owner != null && !level.mayInteract(owner, currentPos)) {
                spawnStopParticles(level, currentPos, true);
                return false;
            }

            BlockState state = level.getBlockState(currentPos);
            FluidState fluidState = level.getFluidState(currentPos);

            // Stop safely on lava
            if (fluidState.is(FluidTags.LAVA)) {
                level.playSound(null, currentPos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.45F, 1.4F);
                spawnStopParticles(level, currentPos, true);
                return false;
            }

            // Climb smoothly past existing Webshaft blocks
            if (state.is(ModBlocks.WEBSHAFT.get())) {
                spawnSpiderParticles(level, currentPos, null);
                if (stepsTaken % 2 == 0) {
                    level.playSound(null, currentPos, SoundEvents.SPIDER_STEP, SoundSource.BLOCKS, 0.35F, 1.45F);
                }
                consecutiveAir++;
                stepsTaken++;
                if (consecutiveAir >= SURFACE_OVERHANG_BLOCKS && isOpenAirAbove(level, currentPos)) {
                    spawnStopParticles(level, currentPos, false);
                    return false;
                }
                currentPos = currentPos.above();
                waitTicks = 1;
                return true;
            }

            // Stop completely on any BlockEntity (chests, spawners, furnaces, etc.) or protected/interesting blocks
            if (isProtectedOrInteresting(state, level, currentPos)) {
                level.playSound(null, currentPos, SoundEvents.SPIDER_HURT, SoundSource.BLOCKS, 0.45F, 1.5F);
                spawnStopParticles(level, currentPos, true);
                return false;
            }

            boolean isSolid = state.blocksMotion();

            // Don't break the final solid seal block right underneath a lava pool!
            if (isSolid && currentPos.getY() + 1 < level.getMaxBuildHeight()
                    && level.getFluidState(currentPos.above()).is(FluidTags.LAVA)) {
                level.playSound(null, currentPos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.45F, 1.3F);
                spawnStopParticles(level, currentPos, true);
                return false;
            }

            // Drop non-filler blocks (ores, planks, rails, torches, bricks, etc.) with a virtual Diamond Pickaxe
            if (!state.isAir() && !state.is(Blocks.WATER) && !isDeletedFillerBlock(state)) {
                ItemStack virtualPick = new ItemStack(Items.DIAMOND_PICKAXE);
                Block.dropResources(state, level, currentPos, null, owner, virtualPick);
            }

            // Place the non-sticky climbable Webshaft block (preserving waterlogging if in water)
            BlockState webState = ModBlocks.WEBSHAFT.get().defaultBlockState()
                .setValue(WebshaftBlock.WATERLOGGED, fluidState.getType() == Fluids.WATER);
            level.setBlock(currentPos, webState, Block.UPDATE_ALL);
            level.gameEvent(owner, GameEvent.BLOCK_PLACE, currentPos);

            // Particles & sounds for a fun visible digging pace
            spawnSpiderParticles(level, currentPos, isSolid ? state : null);

            if (isSolid) {
                SoundType soundType = state.getSoundType(level, currentPos, owner);
                level.playSound(
                    null, currentPos, soundType.getBreakSound(), SoundSource.BLOCKS,
                    0.55F, 0.95F + level.random.nextFloat() * 0.25F
                );
            }
            if (stepsTaken % 2 == 0) {
                level.playSound(
                    null, currentPos, SoundEvents.SPIDER_STEP, SoundSource.BLOCKS,
                    0.35F, 1.35F + level.random.nextFloat() * 0.3F
                );
            }
            if (stepsTaken % 3 == 0) {
                level.playSound(
                    null, currentPos, SoundEvents.COBWEB_PLACE, SoundSource.BLOCKS,
                    0.45F, 1.1F + level.random.nextFloat() * 0.2F
                );
            }

            if (isSolid) {
                consecutiveAir = 0;
                waitTicks = 3; // 1 block every 4 ticks (~5 blocks/sec) through solid rock
            } else {
                consecutiveAir++;
                waitTicks = 1; // 1 block every 2 ticks (~10 blocks/sec) through open space
            }

            stepsTaken++;

            // Stop 2 blocks above a surface if open sky or a tall open air column is overhead
            if (consecutiveAir >= SURFACE_OVERHANG_BLOCKS && isOpenAirAbove(level, currentPos)) {
                level.playSound(null, currentPos, SoundEvents.SPIDER_AMBIENT, SoundSource.BLOCKS, 0.35F, 1.7F);
                spawnStopParticles(level, currentPos, false);
                return false;
            }

            currentPos = currentPos.above();
            return true;
        }
    }
}
