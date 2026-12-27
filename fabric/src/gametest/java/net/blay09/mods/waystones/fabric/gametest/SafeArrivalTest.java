package net.blay09.mods.waystones.fabric.gametest;

import net.blay09.mods.waystones.api.TeleportDestination;
import net.blay09.mods.waystones.api.WaystoneOrigin;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.block.ModBlocks;
import net.blay09.mods.waystones.block.WaystoneBlock;
import net.blay09.mods.waystones.block.WaystoneBlockBase;
import net.blay09.mods.waystones.core.WaystoneImpl;
import net.blay09.mods.waystones.core.WaystoneTeleportContextImpl;
import net.blay09.mods.waystones.core.WaystoneTeleportManager;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.UUID;

public class SafeArrivalTest implements FabricGameTest {

    private static final int HEIGHT = 40;

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void arrivesInFrontOnFlatGround(GameTestHelper helper) {
        final var pos = placeWaystone(helper);
        for (final var direction : Direction.Plane.HORIZONTAL) {
            setBlock(helper, pos.relative(direction).below(), Blocks.STONE.defaultBlockState());
        }
        assertArrivesUnharmed(helper, pos, pos.north());
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void avoidsCliff(GameTestHelper helper) {
        final var pos = placeWaystone(helper);
        setBlock(helper, pos.south().below(), Blocks.STONE.defaultBlockState());
        assertArrivesUnharmed(helper, pos, pos.south());
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void avoidsLava(GameTestHelper helper) {
        final var pos = placeWaystone(helper);
        for (final var side : Direction.Plane.HORIZONTAL) {
            setBlock(helper, pos.north().below().relative(side), Blocks.STONE.defaultBlockState());
        }
        setBlock(helper, pos.north().below(2), Blocks.STONE.defaultBlockState());
        setBlock(helper, pos.north().below(), Blocks.LAVA.defaultBlockState());
        setBlock(helper, pos.south().below(), Blocks.STONE.defaultBlockState());
        assertArrivesUnharmed(helper, pos, pos.south());
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void standsOnWaystoneWhenSurroundedByVoid(GameTestHelper helper) {
        final var pos = placeWaystone(helper);
        assertArrivesUnharmed(helper, pos, pos.above(2));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void prefersClearSideOverFence(GameTestHelper helper) {
        final var pos = placeWaystone(helper);
        setBlock(helper, pos.east().below(), Blocks.STONE.defaultBlockState());
        setBlock(helper, pos.east(), Blocks.OAK_FENCE.defaultBlockState());
        setBlock(helper, pos.west().below(), Blocks.STONE.defaultBlockState());
        setBlock(helper, pos.west(), Blocks.GLASS.defaultBlockState());
        setBlock(helper, pos.south().below(), Blocks.STONE.defaultBlockState());
        assertArrivesUnharmed(helper, pos, pos.south());
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void doesNotArriveBehindWalls(GameTestHelper helper) {
        final var pos = placeWaystone(helper);
        for (final var wall : new Direction[]{Direction.EAST, Direction.WEST, Direction.SOUTH}) {
            setBlock(helper, pos.relative(wall), Blocks.STONE.defaultBlockState());
            setBlock(helper, pos.relative(wall).above(), Blocks.STONE.defaultBlockState());
        }
        setBlock(helper, pos.east().south().below(), Blocks.STONE.defaultBlockState());
        setBlock(helper, pos.west().south().below(), Blocks.STONE.defaultBlockState());
        assertArrivesUnharmed(helper, pos, pos.above(2));
    }

    private static BlockPos placeWaystone(GameTestHelper helper) {
        final var pos = helper.absolutePos(new BlockPos(4, HEIGHT, 4));
        final var state = ModBlocks.waystone.defaultBlockState().setValue(WaystoneBlock.FACING, Direction.NORTH);
        setBlock(helper, pos.below(), Blocks.STONE.defaultBlockState());
        setBlock(helper, pos, state.setValue(WaystoneBlockBase.HALF, DoubleBlockHalf.LOWER));
        setBlock(helper, pos.above(), state.setValue(WaystoneBlockBase.HALF, DoubleBlockHalf.UPPER));
        return pos;
    }

    private static void setBlock(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.getLevel().setBlock(pos, state, 2 | 16);
    }

    private static void assertArrivesUnharmed(GameTestHelper helper, BlockPos waystonePos, BlockPos expectedPos) {
        final var level = helper.getLevel();
        final var waystone = new WaystoneImpl(WaystoneTypes.WAYSTONE, UUID.randomUUID(), level.dimension(), waystonePos, WaystoneOrigin.PLAYER, null);
        final var destination = WaystoneTeleportManager.resolveDefaultDestination(level, waystone).map(TeleportDestination::location).map(BlockPos::containing).orElseThrow();
        final var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 2, 1));
        final var context = new WaystoneTeleportContextImpl(pig, waystone).setPlaysSound(false).setPlaysEffect(false).setAppliesModifiers(false);
        final var future = WaystoneTeleportManager.forceTeleportAsync(context);
        // Long enough to hit the ground from the test height
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(future.isDone() && future.join().isSuccessful(), "Teleport must succeed");
            helper.assertTrue(pig.isAlive() && pig.getHealth() == pig.getMaxHealth(), "Must arrive unharmed, but health is " + pig.getHealth() + " at " + pig.blockPosition().subtract(waystonePos));
            helper.assertTrue(destination.equals(expectedPos), "Expected offset " + expectedPos.subtract(waystonePos) + " but was " + destination.subtract(waystonePos));
            pig.discard();
            helper.succeed();
        });
    }
}
