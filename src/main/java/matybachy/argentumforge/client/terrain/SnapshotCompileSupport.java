package matybachy.argentumforge.client.terrain;

import net.minecraft.client.renderer.RegionRenderCache;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.World;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicReference;


final class SnapshotCompileSupport {
    private static final ThreadLocal<ChunkCompileTaskGenerator> ACTIVE_TASK = new ThreadLocal<ChunkCompileTaskGenerator>();
    private static final ThreadLocal<SectionSnapshot> ACTIVE_SNAPSHOT = new ThreadLocal<SectionSnapshot>();
    private static final Set<SnapshotCompileSupport> LIVE =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<SnapshotCompileSupport, Boolean>()));

    private final AtomicReference<Pending> pending = new AtomicReference<Pending>();

    private final Map<CompiledChunk, GeometryBounds[]> finishedBounds =
            Collections.synchronizedMap(new WeakHashMap<CompiledChunk, GeometryBounds[]>());

    private volatile ActiveBounds activeBounds;

    SnapshotCompileSupport() {
        LIVE.add(this);
    }


    void onCompileTaskCreated(ChunkCompileTaskGenerator task, World world, BlockPos origin) {
        discardPending();
        if (task == null || world == null || origin == null) return;
        if (!IntegratedTerrain.tryReserveSnapshot()) return;

        boolean stored = false;
        try {
            SectionSnapshot snapshot = SectionSnapshot.capture(world, origin);
            if (snapshot != null) {
                BlockPos from = origin.add(-1, -1, -1);
                BlockPos to = origin.add(16, 16, 16);
                SnapshotRegionRenderCache cache = new SnapshotRegionRenderCache(world, from, to, 1, snapshot);
                pending.set(new Pending(task, snapshot, cache, from, to));
                stored = true;
            }
        } catch (RuntimeException failure) {
            IntegratedTerrain.onSnapshotFailure(failure);
        } finally {
            if (!stored) IntegratedTerrain.releaseSnapshot();
        }
    }

    void beginRebuild(ChunkCompileTaskGenerator task) {
        ACTIVE_TASK.set(task);
        ACTIVE_SNAPSHOT.remove();
    }


    RegionRenderCache createCache(World world, BlockPos from, BlockPos to, int subtract) {
        ChunkCompileTaskGenerator task = ACTIVE_TASK.get();
        Pending candidate = pending.get();
        if (task == null || candidate == null || candidate.task != task || !pending.compareAndSet(candidate, null)) {
            TerrainStats.recordVanillaRegionBuild();
            return null;
        }
        IntegratedTerrain.releaseSnapshot();
        if (subtract != 1 || candidate.snapshot.world != world || !candidate.from.equals(from) || !candidate.to.equals(to)) {
            TerrainStats.recordVanillaRegionBuild();
            return null;
        }
        ACTIVE_SNAPSHOT.set(candidate.snapshot);
        TerrainStats.recordSnapshotBuild();
        return candidate.cache;
    }

    void finishRebuild(ChunkCompileTaskGenerator task) {
        try {
            SectionSnapshot used = ACTIVE_SNAPSHOT.get();
            CompiledChunk compiled = task != null ? task.getCompiledChunk() : null;
            if (compiled != null && used != null) finishedBounds.put(compiled, used.layerBounds);

            Pending leftover = pending.get();
            if (leftover != null && leftover.task == task && pending.compareAndSet(leftover, null)) {
                IntegratedTerrain.releaseSnapshot();
            }
        } finally {
            ACTIVE_TASK.remove();
            ACTIVE_SNAPSHOT.remove();
        }
    }


    void onCompiledChunkInstalled(CompiledChunk compiled) {
        GeometryBounds[] bounds = compiled == null ? null : finishedBounds.remove(compiled);
        if (bounds != null) {
            activeBounds = new ActiveBounds(compiled, bounds);
            return;
        }

        ActiveBounds current = activeBounds;
        if (current != null && current.owner != compiled) activeBounds = null;
    }


    GeometryBounds boundsFor(CompiledChunk compiled, EnumWorldBlockLayer layer) {
        ActiveBounds current = activeBounds;
        if (current == null || compiled == null || current.owner != compiled) return null;
        return current.bounds[layer.ordinal()];
    }

    void discardPending() {
        if (pending.getAndSet(null) != null) IntegratedTerrain.releaseSnapshot();
    }

    void dispose() {
        discardPending();
        finishedBounds.clear();
        activeBounds = null;
        LIVE.remove(this);
    }


    static void discardAll() {
        SnapshotCompileSupport[] supports;
        synchronized (LIVE) {
            supports = LIVE.toArray(new SnapshotCompileSupport[0]);
        }
        for (SnapshotCompileSupport support : supports) {
            if (support != null) support.discardPending();
        }
    }

    private static final class Pending {
        private final ChunkCompileTaskGenerator task;
        private final SectionSnapshot snapshot;
        private final SnapshotRegionRenderCache cache;
        private final BlockPos from;
        private final BlockPos to;

        private Pending(ChunkCompileTaskGenerator task, SectionSnapshot snapshot, SnapshotRegionRenderCache cache,
                        BlockPos from, BlockPos to) {
            this.task = task;
            this.snapshot = snapshot;
            this.cache = cache;
            this.from = from;
            this.to = to;
        }
    }

    private static final class ActiveBounds {
        private final CompiledChunk owner;
        private final GeometryBounds[] bounds;

        private ActiveBounds(CompiledChunk owner, GeometryBounds[] bounds) {
            this.owner = owner;
            this.bounds = bounds;
        }
    }
}
