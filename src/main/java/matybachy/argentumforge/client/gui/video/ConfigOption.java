package matybachy.argentumforge.client.gui.video;

import matybachy.argentumforge.ArgentumConfig;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;


final class ConfigOption {
    enum Kind { TOGGLE, CYCLE, SLIDER }

    final String key;


    final boolean reload;

    final boolean overlayOnly;

    private ConfigOption(String key, boolean reload, boolean overlayOnly) {
        this.key = key;
        this.reload = reload;
        this.overlayOnly = overlayOnly;
    }

    static ConfigOption of(String key) {
        return new ConfigOption(key, false, false);
    }

    static ConfigOption reload(String key) {
        return new ConfigOption(key, true, false);
    }

    static ConfigOption overlayOnly(String key) {
        return new ConfigOption(key, false, true);
    }


    Property property() {
        Configuration cfg = ArgentumConfig.getConfiguration();
        if (cfg == null) return null;
        for (String category : cfg.getCategoryNames()) {
            Property property = cfg.getCategory(category).get(key);
            if (property != null) return property;
        }
        return null;
    }

    static Kind kindOf(Property property) {
        if (property.getType() == Property.Type.BOOLEAN) return Kind.TOGGLE;
        if (property.getType() == Property.Type.INTEGER) return Kind.SLIDER;
        String[] valid = property.getValidValues();
        return valid != null && valid.length > 0 ? Kind.CYCLE : null;
    }

    static int min(Property property) {
        return parse(property.getMinValue(), Integer.MIN_VALUE);
    }

    static int max(Property property) {
        return parse(property.getMaxValue(), Integer.MAX_VALUE);
    }

    private static int parse(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (RuntimeException e) {
            return fallback;
        }
    }


    static boolean pendingIntegratedMode() {
        Property mode = of("terrainMode").property();
        return mode == null || !ArgentumConfig.TERRAIN_MODE_OVERLAY.equalsIgnoreCase(mode.getString());
    }
}
