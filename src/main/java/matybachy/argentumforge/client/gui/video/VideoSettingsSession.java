package matybachy.argentumforge.client.gui.video;

import matybachy.argentumforge.ArgentumConfig;
import matybachy.argentumforge.client.terrain.IntegratedTerrain;
import net.minecraft.client.Minecraft;


final class VideoSettingsSession {
    private static boolean reloadPending;

    private VideoSettingsSession() {
    }


    static void onChanged(boolean reloadOption) {
        if (reloadOption) reloadPending = true;

        ArgentumConfig.sync(false, false);
    }


    static void onLeft(Minecraft mc) {
        ArgentumConfig.sync(true, true);
        if (!reloadPending) return;
        reloadPending = false;
        IntegratedTerrain.onClientTick(mc);
    }
}
