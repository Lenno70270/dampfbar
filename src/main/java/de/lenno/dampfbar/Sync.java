package de.lenno.dampfbar;

import com.google.gson.JsonObject;
import de.lenno.dampfbar.net.Relay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Tells the other players with the mod what we do, through the relay (the Minecraft server does
 * not need the mod). Messages: light, draw on/off, out, and a full snapshot for newcomers.
 */
public final class Sync {

    private static final Set<UUID> WITH_MOD = new HashSet<>();

    private Sync() {
    }

    static void tick(Minecraft mc) {
        Set<UUID> watch = new HashSet<>();
        ClientPacketListener con = mc.getConnection();
        if (con != null) watch.addAll(con.getOnlinePlayerIds());
        if (mc.level != null) mc.level.players().forEach(p -> watch.add(p.getUUID()));
        if (mc.player != null) watch.remove(mc.player.getUUID());
        Relay.tick(watch);
    }

    static void light(Smokable s, int vapeColor, UUID shareWith) {
        SmokeState st = Smokers.local();
        JsonObject o = msg("light");
        o.addProperty("i", s.id);
        o.addProperty("c", vapeColor);
        if (st.misfire) o.addProperty("m", true);
        if (st.liquid != 0) o.addProperty("l", st.liquid);
        if (shareWith != null) o.addProperty("w", shareWith.toString());
        broadcast(o);
    }

    /** trick: what the breath out becomes (0 plain cloud, see SmokeState.TRICK_*); we roll, all see the same. */
    static void draw(boolean on, int trick) {
        JsonObject o = msg("draw");
        o.addProperty("on", on);
        if (trick != 0) o.addProperty("t", trick);
        broadcast(o);
    }

    static void out() {
        out(false);
    }

    /** given: handed over to someone, not flicked away. */
    static void out(boolean given) {
        JsonObject o = msg("out");
        if (given) o.addProperty("g", true);
        broadcast(o);
    }

    /** Hand what we smoke to {@code to}; it arrives lit and burnt as far as ours. */
    static void pass(UUID to, Smokable s, float burn, boolean back) {
        JsonObject o = msg("pass");
        o.addProperty("i", s.id);
        o.addProperty("b", burn);
        if (back) o.addProperty("back", true);
        Relay.send(to, o);
    }

    /** Our nicotine stage changed (shock: {@code age} ms into it). */
    static void nicotine(int stage, long age) {
        JsonObject o = msg("nic");
        o.addProperty("s", stage);
        o.addProperty("a", age);
        broadcast(o);
    }

    static boolean hasMod(UUID u) {
        return WITH_MOD.contains(u);
    }

    /** Test hook: treat this player as having the mod. */
    public static void pretendMod(UUID u) {
        WITH_MOD.add(u);
    }

    /** Everyone sees us with the new thing (after taking one over). */
    static void announce(boolean taken) {
        JsonObject o = snapshot();
        if (taken) o.addProperty("r", true);
        broadcast(o);
    }

    private static JsonObject snapshot() {
        SmokeState s = Smokers.local();
        JsonObject o = msg("state");
        o.addProperty("i", s.item == null ? "" : s.item.id);
        o.addProperty("age", s.item == null ? 0 : DampfBarClient.now() - s.since);
        o.addProperty("d", s.drawing);
        o.addProperty("b", s.burn);
        o.addProperty("c", s.vapeColor);
        o.addProperty("u", s.vapeUsedMs);
        o.addProperty("l", s.liquid);
        o.addProperty("n", s.nicStage);
        if (s.shareWith != null) o.addProperty("w", s.shareWith.toString());
        return o;
    }

    private static UUID uuid(JsonObject d, String key) {
        try {
            return d.has(key) ? UUID.fromString(d.get(key).getAsString()) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static JsonObject msg(String e) {
        JsonObject o = new JsonObject();
        o.addProperty("e", e);
        return o;
    }

    private static void broadcast(JsonObject o) {
        for (UUID u : WITH_MOD) Relay.send(u, o);
    }

    static void onConnected() {
    }

    static void onPresence(UUID uuid, boolean online) {
        if (online) {
            WITH_MOD.add(uuid);
            if (Smokers.local().active()) Relay.send(uuid, snapshot());
            else if (Smokers.local().nicStage != 0) {
                JsonObject o = msg("nic");
                o.addProperty("s", Smokers.local().nicStage);
                Relay.send(uuid, o);
            }
        } else {
            WITH_MOD.remove(uuid);
            Smokers.forget(uuid);
        }
    }

    static void onMessage(Relay.Sender from, JsonObject d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        SmokeState s = Smokers.of(from.uuid());
        Player p = mc.level.getPlayerByUUID(from.uuid());
        long now = DampfBarClient.now();
        String e = d.has("e") ? d.get("e").getAsString() : "";
        switch (e) {
            case "light" -> {
                Smokable it = Smokable.byId(d.get("i").getAsString());
                if (it != null && it != Smokable.AUS) {
                    s.light(it, now, d.has("c") ? d.get("c").getAsInt() : 0xFFFFFFFF);
                    s.shareWith = uuid(d, "w");
                    s.misfire = d.has("m") && d.get("m").getAsBoolean();
                    s.liquid = d.has("l") ? d.get("l").getAsInt() : 0;
                }
            }
            case "draw" -> {
                if (!s.active()) return;
                boolean on = d.get("on").getAsBoolean();
                int trick = d.has("t") ? d.get("t").getAsInt() : 0;
                if (p != null) Smokers.setDrawing(p, s, on, now, trick);
                else s.setDrawing(on, now);
            }
            case "out" -> {
                if (d.has("g") && d.get("g").getAsBoolean()) {
                    s.giveAway(now);
                } else {
                    s.putOut(now);
                    if (p != null) Smokers.onPutOut(p, s);
                }
            }
            case "pass" -> {
                Smokable it = Smokable.byId(d.get("i").getAsString());
                if (it == null || it == Smokable.AUS) return;
                float b = d.has("b") ? d.get("b").getAsFloat() : 0f;
                boolean back = d.has("back") && d.get("back").getAsBoolean();
                Smokers.received(mc, from, it, b, back);
            }
            case "state" -> {
                Smokable it = Smokable.byId(d.get("i").getAsString());
                if (it == null || it == Smokable.AUS) {
                    s.item = null;
                    return;
                }
                long age = Math.max(0, d.get("age").getAsLong());
                s.lightAged(it, now - age, now, d.has("c") ? d.get("c").getAsInt() : 0xFFFFFFFF);
                if (d.has("b")) s.burn = Math.max(0f, Math.min(1f, d.get("b").getAsFloat()));
                if (d.has("u")) s.vapeUsedMs = d.get("u").getAsLong();
                s.liquid = d.has("l") ? d.get("l").getAsInt() : 0;
                if (d.has("n")) s.setNic(d.get("n").getAsInt(), now);
                s.shareWith = uuid(d, "w");
                if (d.has("r")) s.takenAt = now;
                if (d.get("d").getAsBoolean()) s.setDrawing(true, now);
            }
            case "nic" -> s.setNic(d.has("s") ? d.get("s").getAsInt() : 0, now - (d.has("a") ? Math.max(0, d.get("a").getAsLong()) : 0));
            default -> {
            }
        }
    }
}
