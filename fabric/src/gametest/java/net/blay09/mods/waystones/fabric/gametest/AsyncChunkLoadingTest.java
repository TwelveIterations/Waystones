package net.blay09.mods.waystones.fabric.gametest;

import net.blay09.mods.waystones.api.WaystoneOrigin;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.core.WaystoneImpl;
import net.blay09.mods.waystones.core.WaystoneTeleportContextImpl;
import net.blay09.mods.waystones.core.WaystoneTeleportManager;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;

import java.util.UUID;

public class AsyncChunkLoadingTest implements FabricGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
    public void destinationChunksLoadWithoutBlocking(GameTestHelper helper) {
        final var level = helper.getLevel();
        final var destination = new BlockPos(1000008, 100, 1000008); // very far away chunk
        final var chunkPos = new ChunkPos(destination);
        final var chunks = level.getChunkSource();
        helper.assertTrue(chunks.getChunkNow(chunkPos.x, chunkPos.z) == null, "Destination chunk must be unloaded at start of test");

        final var entity = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        final var waystone = new WaystoneImpl(WaystoneTypes.WAYSTONE, UUID.randomUUID(), level.dimension(), destination, WaystoneOrigin.PLAYER, null);
        final var context = new WaystoneTeleportContextImpl(entity, waystone).setPlaysSound(false).setPlaysEffect(false).setAppliesModifiers(false);
        final var startTick = level.getGameTime();

        final var future = WaystoneTeleportManager.forceTeleportAsync(context);
        helper.assertTrue(chunks.getChunkNow(chunkPos.x, chunkPos.z) == null, "Destination chunk loading must be asynchronous");

        helper.succeedWhen(() -> {
            helper.assertTrue(level.getGameTime() > startTick, "Server must continue ticking while chunks load");
            helper.assertTrue(future.isDone(), "Waiting for asynchronous teleport completion");
            helper.assertTrue(!future.isCompletedExceptionally(), "Asynchronous teleport failed exceptionally");
            helper.assertTrue(future.join().isSuccessful(), "Teleport to the loaded destination must succeed");
            helper.assertTrue(chunks.getChunkNow(chunkPos.x, chunkPos.z) != null, "Destination chunk must actually be loaded");
            entity.discard();
        });
    }
}
