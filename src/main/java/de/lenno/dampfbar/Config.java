package de.lenno.dampfbar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/** The settings, kept in config/dampfbar.json. */
public final class Config {

    /** Vape liquids: the cloud is only lightly tinted with the colour. */
    public enum Liquid {
        NEUTRAL(0xFFFFFF), MANGO(0xFFB347), ICE(0x8FE3FF), COLA(0xC9A27E), BEERE(0xC58CFF), MELONE(0xFF7A9A);

        public final int rgb;

        Liquid(int rgb) {
            this.rgb = rgb;
        }

        public Component title() {
            return Component.translatable("dampfbar.liquid." + name().toLowerCase());
        }

        public static Liquid byIndex(int i) {
            Liquid[] all = values();
            return i >= 0 && i < all.length ? all[i] : NEUTRAL;
        }
    }

    /** 0 little, 1 normal, 2 a lot of smoke. */
    public int smoke = 1;
    /** Our own sounds, 0..100 %. */
    public int volume = 100;
    public boolean vapeGame = true;
    public boolean nicotine = true;
    public Liquid liquid = Liquid.MANGO;
    public boolean wind = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config current;

    public static Config get() {
        if (current == null) current = load();
        return current;
    }

    public float smokeFactor() {
        return smoke == 0 ? 0.55f : smoke == 2 ? 1.5f : 1f;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("dampfbar.json");
    }

    private static Config load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                Config c = GSON.fromJson(Files.readString(f), Config.class);
                if (c != null) {
                    if (c.liquid == null) c.liquid = Liquid.MANGO;
                    c.smoke = Math.clamp(c.smoke, 0, 2);
                    c.volume = Math.clamp(c.volume, 0, 100);
                    return c;
                }
            }
        } catch (Exception e) {
            DampfBarClient.LOG.warn("Could not read dampfbar.json, using defaults", e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (Exception e) {
            DampfBarClient.LOG.warn("Could not save dampfbar.json", e);
        }
    }
}
