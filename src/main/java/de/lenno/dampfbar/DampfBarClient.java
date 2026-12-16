package de.lenno.dampfbar;

import de.lenno.dampfbar.compat.Compat;
import com.mojang.blaze3d.platform.InputConstants;
import de.lenno.dampfbar.net.Relay;
import de.lenno.dampfbar.render.PropLayer;
import de.lenno.dampfbar.render.Hookahs;
import de.lenno.dampfbar.render.Smoke;
import de.lenno.dampfbar.render.Stubs;
import de.lenno.dampfbar.render.Tips;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * DampfBar: press R (rebindable), pick from the bar, and your character lights up. Hold the
 * swap-offhand key (F) to draw, let go to blow the smoke out. Other players with the mod see it.
 */
public class DampfBarClient implements ClientModInitializer {

    public static final String MOD_ID = "dampfbar";
    public static final Logger LOG = LoggerFactory.getLogger("DampfBar");
    private static final String DEFAULT_RELAY = "wss://dampf.lennosmp.duckdns.org/ws";

    private static KeyMapping menuKey, passKey;
    /** How often the lighter fails on the first strike (tests set it to 0 or 1). */
    public static float MISFIRE_CHANCE = 0.3f;

    /** Tests set this to step the animations by hand; -1 means the real clock. */
    public static volatile long clockOverride = -1;

    public static long now() {
        long o = clockOverride;
        return o >= 0 ? o : System.currentTimeMillis();
    }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "general"));
        menuKey = Compat.key(new KeyMapping("key.dampfbar.menu", InputConstants.KEY_R, category));
        passKey = Compat.key(new KeyMapping("key.dampfbar.pass", InputConstants.KEY_G, category));

        Compat.hud(Identifier.fromNamespaceAndPath(MOD_ID, "vape_game"), VapeHud::extract);
        Compat.hud(Identifier.fromNamespaceAndPath(MOD_ID, "nicotine"), NicotineHud::extract);
        Relay.handlers(Sync::onMessage, Sync::onPresence, Sync::onConnected);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> Relay.start());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Relay.stop();
            Smokers.clear();
            Nicotine.reset();
            Smoke.clear();
            Stubs.clear();
            Tips.clear();
        });

        // Before the game handles its own keys: while something is lit, the swap-offhand key
        // means "draw" instead of swapping items.
        ClientTickEvents.START_CLIENT_TICK.register(Smokers::handleDrawKey);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (passKey.consumeClick()) {
                if (Compat.screen(mc) == null) Smokers.tryPass(mc);
            }
            while (menuKey.consumeClick()) {
                if (Compat.screen(mc) == null && mc.player != null) Compat.setScreen(mc, new SmokeBarScreen());
            }
            Smokers.tick(mc);
            Smoke.tick(mc.level);
            Stubs.tick(mc.level);
            Sync.tick(mc);
        });

        // Our smoke is drawn with the level, not as particles, so particle settings cannot hide it.
        Compat.collect(Hookahs::render);
        Compat.collect(Stubs::render);
        Smoke.register();

        Compat.playerLayers(PropLayer::new);
    }

    public static boolean isMenuKey(KeyEvent e) {
        return menuKey != null && menuKey.matches(e);
    }

    public static Component menuKeyName() {
        return menuKey == null ? Component.literal("R") : menuKey.getTranslatedKeyMessage();
    }

    public static Component drawKeyName() {
        return Minecraft.getInstance().options.keySwapOffhand.getTranslatedKeyMessage();
    }

    /** What the local player has lit right now, or null. */
    public static Smokable current() {
        return Smokers.local().item;
    }

    /** Picked in the bar. */
    public static void choose(Smokable s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        SmokeState st = Smokers.local();
        long now = now();
        if (s == Smokable.AUS) {
            if (!st.active()) {
                overlay(Component.translatable("dampfbar.off"));
                return;
            }
            st.putOut(now);
            Smokers.onPutOut(mc.player, st);
            Sync.out();
            overlay(Component.translatable("dampfbar.off"));
            return;
        }
        st.light(s, now);
        // Now and then the lighter does not catch the first time.
        if (s.lighter && java.util.concurrent.ThreadLocalRandom.current().nextFloat() < MISFIRE_CHANCE) st.misfire = true;
        if (s == Smokable.VAPE) st.liquid = Config.get().liquid.ordinal();
        if (s == Smokable.SHISHA) {
            // Someone sits with a hookah right here: join them on the second hose.
            net.minecraft.world.entity.player.Player host = Hookahs.shareable(mc, mc.player);
            if (host != null) {
                st.shareWith = host.getUUID();
                Sync.light(s, st.vapeColor, st.shareWith);
                overlay(Component.translatable("dampfbar.share_join", host.getName().getString(), drawKeyName()));
                return;
            }
        }
        Sync.light(s, st.vapeColor, null);
        overlay(s == Smokable.SHISHA
                ? Component.translatable("dampfbar.now_sit", s.title(), drawKeyName(), menuKeyName())
                : Component.translatable("dampfbar.now", s.title(), drawKeyName()));
    }

    /** Plays a sound for us only (menu clicks). */
    public static void sound(net.minecraft.sounds.SoundEvent e, float pitch, float volume) {
        Compat.uiSound(e, pitch, volume);
    }

    static void overlay(Component text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) Compat.overlay(mc.player, text);
    }

    public static String relayUrl() {
        return System.getProperty("dampfbar.relay", DEFAULT_RELAY);
    }

    public static String version() {
        return FabricLoader.getInstance().getModContainer(MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }
}
