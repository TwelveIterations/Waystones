package net.blay09.mods.waystones.mixin;

import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.concurrent.CompletableFuture;

@Mixin(ServerChunkCache.class)
public interface ServerChunkCacheInvoker {
    @Invoker
    CompletableFuture<ChunkResult<ChunkAccess>> callGetChunkFutureMainThread(int x, int z, ChunkStatus status, boolean load);
}
