package matybachy.argentumforge.client.terrain;

import net.minecraft.client.renderer.RegionRenderCache;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.ListedRenderChunk;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;


final class ArgentumListedRenderChunk extends ListedRenderChunk implements SnapshotRenderChunk {

    private final SnapshotCompileSupport support = new SnapshotCompileSupport();
    private World snapshotWorld;

    ArgentumListedRenderChunk(World world, RenderGlobal renderGlobal, BlockPos pos, int index) {
        super(world, renderGlobal, pos, index);
        this.snapshotWorld = world;
    }

    @Override
    public ChunkCompileTaskGenerator makeCompileTaskChunk() {
        ChunkCompileTaskGenerator task = super.makeCompileTaskChunk();
        if (support != null) support.onCompileTaskCreated(task, snapshotWorld, getPosition());
        return task;
    }

    @Override
    public void rebuildChunk(float x, float y, float z, ChunkCompileTaskGenerator generator) {
        support.beginRebuild(generator);
        try {
            super.rebuildChunk(x, y, z, generator);
        } finally {
            support.finishRebuild(generator);
        }
    }

    @Override
    protected RegionRenderCache createRegionRenderCache(World world, BlockPos from, BlockPos to, int subtract) {
        RegionRenderCache cache = support.createCache(world, from, to, subtract);
        return cache != null ? cache : super.createRegionRenderCache(world, from, to, subtract);
    }

    @Override
    public void setCompiledChunk(CompiledChunk compiledChunkIn) {
        super.setCompiledChunk(compiledChunkIn);
        if (support != null) support.onCompiledChunkInstalled(compiledChunkIn);
    }

    @Override
    public void stopCompileTask() {
        super.stopCompileTask();
        if (support != null) support.discardPending();
    }

    @Override
    public void deleteGlResources() {
        super.deleteGlResources();
        if (support != null) support.dispose();
        snapshotWorld = null;
    }

    @Override
    public SnapshotCompileSupport getSnapshotSupport() {
        return support;
    }
}
