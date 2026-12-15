package matybachy.argentumforge.client.entity;

import matybachy.argentumforge.ArgentumConfig;
import matybachy.argentumforge.ArgentumForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderArrow;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.renderer.entity.RenderXPOrb;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.item.EntityExpBottle;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


public final class NonLivingEntityCulling {
    private static final Object[][] TARGETS = {
            {EntityArrow.class, RenderArrow.class},
            {EntityXPOrb.class, RenderXPOrb.class},
            {EntitySnowball.class, RenderSnowball.class},
            {EntityEgg.class, RenderSnowball.class},
            {EntityEnderPearl.class, RenderSnowball.class},
            {EntityExpBottle.class, RenderSnowball.class},
    };
    private static final Set<Class<?>> EXACT = Collections.newSetFromMap(new IdentityHashMap<Class<?>, Boolean>());

    static {
        for (Object[] target : TARGETS) EXACT.add((Class<?>) target[0]);
    }

    private static final Logger LOGGER = LogManager.getLogger("ArgentumForge");
    private static final List<Class<?>> wrappedKeys = new ArrayList<Class<?>>();
    private static Field renderMapField;
    private static boolean failed;
    private static volatile boolean active;
    private static volatile double maxDistanceSq;

    private NonLivingEntityCulling() {
    }

    private static boolean isRequested() {
        return ArgentumForge.ENABLE_EXPERIMENTAL_CHUNK_RENDERER
                && ArgentumConfig.enableEntityHooks
                && ArgentumConfig.enableNonLivingEntityCulling;
    }


    public static void onClientTick() {
        double distance = ArgentumConfig.nonLivingEntityCullingDistance;
        maxDistanceSq = distance * distance;
        boolean requested = isRequested() && !failed;
        if (requested && wrappedKeys.isEmpty()) install();
        else if (!requested && !wrappedKeys.isEmpty()) uninstall();
        active = requested && !wrappedKeys.isEmpty();
    }

    static boolean shouldSkip(Entity entity, double camX, double camY, double camZ) {
        if (!active || entity == null || !EXACT.contains(entity.getClass())) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (entity.worldObj != mc.theWorld) return false;
        if (entity.riddenByEntity != null || entity.ridingEntity != null) return false;
        if (entity.hasCustomName() || entity.getAlwaysRenderNameTag()) return false;
        double dx = entity.posX - camX;
        double dy = entity.posY - camY;
        double dz = entity.posZ - camZ;
        return dx * dx + dy * dy + dz * dz > maxDistanceSq;
    }

    @SuppressWarnings("unchecked")
    private static Map<Class<?>, Render<?>> renderMap(RenderManager manager) throws IllegalAccessException {
        if (renderMapField == null) {
            renderMapField = ReflectionHelper.findField(RenderManager.class, "entityRenderMap", "field_78729_o");
        }
        return (Map<Class<?>, Render<?>>) renderMapField.get(manager);
    }

    @SuppressWarnings("unchecked")
    private static void install() {
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        if (manager == null) return;
        try {
            Map<Class<?>, Render<?>> map = renderMap(manager);
            for (Object[] target : TARGETS) {
                Class<?> key = (Class<?>) target[0];
                Render<?> current = map.get(key);

                if (current == null || current.getClass() != target[1]) continue;
                map.put(key, new DistanceCulledEntityRenderer(manager, (Render<Entity>) current));
                wrappedKeys.add(key);
            }
        } catch (RuntimeException e) {
            fail(e);
        } catch (IllegalAccessException e) {
            fail(e);
        }
    }

    private static void uninstall() {
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        try {
            if (manager != null) {
                Map<Class<?>, Render<?>> map = renderMap(manager);
                for (Class<?> key : wrappedKeys) {
                    Render<?> current = map.get(key);
                    if (current instanceof DistanceCulledEntityRenderer) {
                        map.put(key, ((DistanceCulledEntityRenderer) current).getDelegate());
                    }
                }
            }
        } catch (RuntimeException e) {
            fail(e);
        } catch (IllegalAccessException e) {
            fail(e);
        } finally {
            wrappedKeys.clear();
            active = false;
        }
    }

    private static void fail(Exception e) {
        failed = true;
        active = false;
        LOGGER.warn("ArgentumForge non-living entity culling disabled: {}", e.toString());
    }
}
