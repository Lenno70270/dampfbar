package de.lenno.dampfbar;

import net.minecraft.network.chat.Component;

/**
 * Everything the bar offers, left to right. {@link #AUS} puts out whatever is lit.
 * lighter: lit with a lighter held in the main hand. lightMs: how long the lighting takes.
 * cloud: how much smoke one full draw blows out. tip: whether the far end glows and smokes.
 */
public enum Smokable {
    ZIGARETTE("zigarette", true, 2400, 1.0f, true),
    ZIGARRE("zigarre", true, 2600, 1.5f, true),
    JOINT("joint", true, 2200, 1.1f, true),
    VAPE("vape", false, 1500, 2.4f, false),
    PFEIFE("pfeife", true, 2600, 1.2f, true),
    SHISHA("shisha", false, 1500, 2.0f, false),
    BONG("bong", false, 1500, 2.8f, false),
    AUS("aus", false, 0, 0f, false);

    public final String id;
    public final boolean lighter;
    public final int lightMs;
    public final float cloud;
    public final boolean tip;

    Smokable(String id, boolean lighter, int lightMs, float cloud, boolean tip) {
        this.id = id;
        this.lighter = lighter;
        this.lightMs = lightMs;
        this.cloud = cloud;
        this.tip = tip;
    }

    /** How long it lasts just glowing (ms), or 0 if it never runs out. */
    public int burnMs() {
        return this == ZIGARETTE ? 480_000 : this == ZIGARRE ? 1_500_000 : this == JOINT ? 360_000 : 0;
    }

    /** How long it lasts if drawn on the whole time (ms). */
    public int drawBurnMs() {
        return this == ZIGARETTE ? 70_000 : this == ZIGARRE ? 180_000 : this == JOINT ? 55_000 : 0;
    }

    /** Goes into the corner of the mouth when the player is away for a while (AFK pose). */
    public boolean corner() {
        return this == ZIGARETTE;
    }

    public Component title() {
        return Component.translatable("dampfbar.item." + id);
    }

    public Component subtitle() {
        return Component.translatable("dampfbar.sub." + id);
    }

    public String icon() {
        return "textures/gui/" + id + ".png";
    }

    public static Smokable byId(String id) {
        for (Smokable s : values()) if (s.id.equals(id)) return s;
        return null;
    }
}
