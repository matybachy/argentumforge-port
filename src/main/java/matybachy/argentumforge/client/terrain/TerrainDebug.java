package matybachy.argentumforge.client.terrain;

import matybachy.argentumforge.ArgentumConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;


final class TerrainDebug {
    private static final Logger LOGGER = LogManager.getLogger("ArgentumForge");
    private static final int MAX_LOGGED = 10;
    private static final AtomicLong VIOLATIONS = new AtomicLong();

    private TerrainDebug() {
    }

    static boolean isEnabled() {
        return ArgentumConfig.debugSnapshotBounds;
    }

    static void reportOutOfRegion(String access, int x, int y, int z, SectionSnapshot snapshot) {
        long count = VIOLATIONS.incrementAndGet();
        if (count <= MAX_LOGGED) {
            LOGGER.error("[debugSnapshotBounds] {} at {},{},{} is outside snapshot region {} ({} of first {} logged)",
                    access, x, y, z, snapshot.describeRegion(), count, MAX_LOGGED, new Throwable("caller"));
        }
    }

    static void appendDebugLines(List<String> lines) {
        if (!isEnabled()) return;
        lines.add("[Argentum] debugSnapshotBounds: " + VIOLATIONS.get() + " out-of-region reads logged");
    }
}
