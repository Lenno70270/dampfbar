package de.lenno.dampfbar.gametest;

import com.mojang.authlib.GameProfile;
import de.lenno.dampfbar.DampfBarClient;
import de.lenno.dampfbar.SmokeState;
import de.lenno.dampfbar.Smokable;
import de.lenno.dampfbar.Smokers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.RemotePlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Fake players smoke in front of the camera; the clock is stepped by hand so every screenshot
 * shows a known moment of the animation. Run: ./gradlew runClientGameTest
 */
public class DampfGameTest implements FabricClientGameTest {

    private static final Logger LOG = LoggerFactory.getLogger("DampfBar GameTest");
    private int shots = 0;
    private long clock = 1_000_000L;
    private final List<UUID> fakes = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> {
            c.options.pauseOnLostFocus = false;
            c.options.languageCode = "de_de";
        });
        ctx.getInput().resizeWindow(1280, 720);
        ctx.runOnClient(c -> {
            c.options.guiScale().set(2);
            // 26.x: resizeGui, 1.21.11: resizeDisplay.
            for (String name : new String[]{"resizeGui", "resizeDisplay"}) {
                try {
                    c.getClass().getMethod(name).invoke(c);
                    break;
                } catch (ReflectiveOperationException ignored) {
                }
            }
        });
        DampfBarClient.clockOverride = clock;
        DampfBarClient.MISFIRE_CHANCE = 0f;
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            waitForChunks(world);
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamerule advance_time false");
            world.getServer().runCommand("weather clear");

            // Particles on minimal: our smoke must show anyway.
            ctx.runOnClient(c -> c.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL));

            // --- Close-ups: every item held, from the front, at an angle and from the side ---------
            for (Smokable it : new Smokable[]{Smokable.ZIGARETTE, Smokable.ZIGARRE, Smokable.VAPE, Smokable.PFEIFE, Smokable.SHISHA}) {
                UUID u = spawn(ctx, "Nah" + it.id, 0, it == Smokable.SHISHA ? 2.4 : 1.7, 180f);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(24f);
                    SmokeState s = Smokers.of(u);
                    s.lightAged(it, clock - 5000, clock);
                    s.lastDraw = 0;
                });
                advance(ctx, 1500);
                shot(ctx, "nah " + it.id + " vorne");
                if (it == Smokable.ZIGARETTE) check("Rauch bei Partikel minimal", ctx.computeOnClient(c -> de.lenno.dampfbar.render.Smoke.count() > 10));
                turn(ctx, u, 135f);
                advance(ctx, 300);
                shot(ctx, "nah " + it.id + " schraeg");
                turn(ctx, u, 90f);
                advance(ctx, 300);
                shot(ctx, "nah " + it.id + " seitlich");
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(u), Smokers.of(u), true, clock));
                advance(ctx, 900);
                shot(ctx, "nah " + it.id + " seitlich zieht");
                if (it == Smokable.SHISHA) {
                    turn(ctx, u, 0f);
                    advance(ctx, 300);
                    shot(ctx, "nah shisha ruecken");
                }
                remove(ctx, u);
            }

            // --- Vape tricks: rings and the jellyfish, seen from the side ---------------------------
            for (int trick : new int[]{SmokeState.TRICK_RINGS, SmokeState.TRICK_JELLY, SmokeState.TRICK_GHOST}) {
                String name = trick == SmokeState.TRICK_RINGS ? "ringe" : trick == SmokeState.TRICK_JELLY ? "jellyfish" : "ghost";
                UUID v = spawn(ctx, "Vaper", -1.7, 3.0, -128f);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(8f);
                    Smokers.of(v).lightAged(Smokable.VAPE, clock - 5000, clock);
                    Smokers.setDrawing(c.level.getPlayerByUUID(v), Smokers.of(v), true, clock);
                });
                advance(ctx, 1500);
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(v), Smokers.of(v), false, clock, trick));
                int last = 0;
                for (int ms : trick == SmokeState.TRICK_RINGS ? new int[]{700, 1500, 2300} : trick == SmokeState.TRICK_GHOST ? new int[]{300, 900, 1300, 1550, 1800} : new int[]{500, 1200, 2000, 3200, 4600}) {
                    advance(ctx, ms - last);
                    last = ms;
                    shot(ctx, "vape " + name + " " + ms + "ms");
                }
                remove(ctx, v);
            }

            // --- Passing the joint: look at a friend, press G; and getting one handed back ---------
            {
                UUID k = spawn(ctx, "Kumpel2", 0.0, 1.6, 180f);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(12f);
                    de.lenno.dampfbar.Sync.pretendMod(k);
                    DampfBarClient.choose(Smokable.JOINT);
                });
                advance(ctx, 3500);
                shot(ctx, "joint vor weitergeben");
                ctx.runOnClient(c -> Smokers.tryPass(c));
                advance(ctx, 250);
                shot(ctx, "joint weitergeben 250ms");
                advance(ctx, 900);
                shot(ctx, "joint weitergegeben");
                check("Joint ist weg", ctx.computeOnClient(c -> !Smokers.local().active()));
                check("Kumpel hat den Joint", ctx.computeOnClient(c -> Smokers.of(k).item == Smokable.JOINT));
                advance(ctx, 1500);
                // He hands it back.
                ctx.runOnClient(c -> {
                    Smokers.of(k).giveAway(clock);
                    Smokers.received(c, new de.lenno.dampfbar.net.Relay.Sender(k, "Kumpel2"), Smokable.JOINT, 0.35f, false);
                });
                advance(ctx, 150);
                shot(ctx, "joint bekommen 150ms");
                advance(ctx, 900);
                shot(ctx, "joint bekommen");
                check("Joint zurueck", ctx.computeOnClient(c -> Smokers.local().item == Smokable.JOINT && Smokers.local().burn > 0.3f));
                ctx.runOnClient(c -> DampfBarClient.choose(Smokable.AUS));
                advance(ctx, 1200);
                remove(ctx, k);
            }

            // --- Empty disposable: LED blinks red, nearly nothing comes out, no game ----------
            {
                ctx.runOnClient(c -> {
                    c.player.setXRot(0f);
                    DampfBarClient.choose(Smokable.VAPE);
                });
                advance(ctx, 2800);
                ctx.runOnClient(c -> Smokers.local().vapeUsedMs = SmokeState.VAPE_MS - 300);
                ctx.getInput().holdKey(o -> o.keySwapOffhand);
                advance(ctx, 1200);
                shot(ctx, "vape leer zieht");
                ctx.getInput().releaseKey(o -> o.keySwapOffhand);
                advance(ctx, 300);
                shot(ctx, "vape leer pustet");
                check("Vape leer", ctx.computeOnClient(c -> Smokers.local().vapeEmpty()));
                ctx.runOnClient(c -> DampfBarClient.choose(Smokable.AUS));
                advance(ctx, 1000);
                UUID v = spawn(ctx, "Leer", 0.0, 1.3, 180f);
                ctx.runOnClient(c -> {
                    c.player.setXRot(25f);
                    Smokers.of(v).lightAged(Smokable.VAPE, clock - 5000, clock);
                    Smokers.of(v).vapeUsedMs = SmokeState.VAPE_MS;
                });
                advance(ctx, 100);
                shot(ctx, "vape leer led an");
                advance(ctx, 130);
                shot(ctx, "vape leer led aus");
                remove(ctx, v);
                ctx.runOnClient(c -> c.player.setXRot(0f));
            }

            // --- The apes on the disposables: one per colour, close up ---------------------------
            {
                UUID v = spawn(ctx, "Affen", 0.0, 1.1, 180f);
                ctx.runOnClient(c -> c.player.setXRot(32f));
                for (int i = 0; i < 4; i++) {
                    int col = SmokeState.VAPE_COLORS[i];
                    ctx.runOnClient(c -> Smokers.of(v).lightAged(Smokable.VAPE, clock - 5000, clock, col));
                    advance(ctx, 100);
                    shot(ctx, "vape affe " + i);
                }
                remove(ctx, v);
                ctx.runOnClient(c -> c.player.setXRot(0f));
            }

            // --- Hookah for two: we sit down at a friend's hookah and take the second hose ----
            {
                UUID h = spawn(ctx, "Gastgeber", 0.0, 2.6, 180f);
                ctx.runOnClient(c -> Smokers.of(h).lightAged(Smokable.SHISHA, clock - 5000, clock));
                advance(ctx, 600);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(30f);
                    DampfBarClient.choose(Smokable.SHISHA);
                });
                check("Shisha geteilt", ctx.computeOnClient(c -> h.equals(Smokers.local().shareWith)));
                advance(ctx, 2500);
                shot(ctx, "shisha zu zweit ego");
                ctx.getInput().holdKey(o -> o.keySwapOffhand);
                advance(ctx, 1200);
                shot(ctx, "shisha zu zweit ego zieht");
                ctx.getInput().releaseKey(o -> o.keySwapOffhand);
                advance(ctx, 600);
                // The host gets up: we get up too.
                ctx.runOnClient(c -> Smokers.of(h).putOut(clock));
                advance(ctx, 300);
                check("Mit aufgestanden", ctx.computeOnClient(c -> Smokers.local().item == null));
                advance(ctx, 1200);
                // Seen from the side: host and a guest on the second hose.
                ctx.runOnClient(c -> {
                    Smokers.of(h).lightAged(Smokable.SHISHA, clock - 5000, clock);
                    Smokers.of(h).anchored = false;
                });
                UUID g = spawn(ctx, "Gast", 1.1, 1.0, 90f);
                ctx.runOnClient(c -> {
                    SmokeState gs = Smokers.of(g);
                    gs.lightAged(Smokable.SHISHA, clock - 5000, clock);
                    gs.shareWith = h;
                    c.player.setYRot(-20f);
                    c.player.setXRot(25f);
                });
                advance(ctx, 600);
                ctx.runOnClient(c -> c.player.setPos(c.player.getX() - 2.5, c.player.getY(), c.player.getZ()));
                ctx.waitTicks(5);
                ctx.runOnClient(c -> {
                    c.player.setYRot(-50f);
                    c.player.setXRot(28f);
                });
                advance(ctx, 400);
                shot(ctx, "shisha zu zweit seite");
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(g), Smokers.of(g), true, clock));
                advance(ctx, 1200);
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(g), Smokers.of(g), false, clock));
                advance(ctx, 500);
                shot(ctx, "shisha zu zweit gast pustet");
                remove(ctx, g);
                remove(ctx, h);
                world.getServer().runCommand("tp @p ~2.5 ~ ~");
                ctx.waitTicks(5);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(0f);
                });
            }

            // --- Smoke in front of water: the water must still be there behind it ----------------
            world.getServer().runCommand("execute at @p run fill ~-3 ~-1 ~2 ~3 ~-1 ~7 minecraft:water");
            ctx.waitTicks(20);
            ctx.runOnClient(c -> {
                c.player.setYRot(0f);
                c.player.setXRot(28f);
                var eye = c.player.getEyePosition();
                for (int i = 0; i < 40; i++) {
                    de.lenno.dampfbar.render.Smoke.blow(eye.add((i % 8 - 3.5) * 0.12, -0.9 + (i / 8) * 0.1, 2.2),
                            new net.minecraft.world.phys.Vec3(0, 0, 0), 0.16f, 0.6f);
                }
            });
            advance(ctx, 400);
            shot(ctx, "rauch vor wasser");
            ctx.runOnClient(c -> de.lenno.dampfbar.render.Smoke.clear());
            world.getServer().runCommand("execute at @p run fill ~-3 ~-1 ~2 ~3 ~-1 ~7 minecraft:grass_block");
            ctx.waitTicks(10);

            // --- Liquids: the vape cloud lightly tinted, one per flavour --------------------------
            for (de.lenno.dampfbar.Config.Liquid lq : de.lenno.dampfbar.Config.Liquid.values()) {
                UUID v = spawn(ctx, "Vaper", -1.2, 2.6, -150f);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(10f);
                    SmokeState vs = Smokers.of(v);
                    vs.lightAged(Smokable.VAPE, clock - 5000, clock);
                    vs.liquid = lq.ordinal();
                    Smokers.setDrawing(c.level.getPlayerByUUID(v), vs, true, clock);
                });
                advance(ctx, 2500);
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(v), Smokers.of(v), false, clock, 0));
                advance(ctx, 900);
                shot(ctx, "liquid " + lq.name().toLowerCase());
                remove(ctx, v);
                advance(ctx, 2500);
            }

            // --- Wind and rain: the same breath, calm and in a thunderstorm ----------------------
            for (String weather : new String[]{"clear", "thunder"}) {
                world.getServer().runCommand("weather " + weather);
                ctx.waitTicks(60);
                UUID r = spawn(ctx, "Raucher", 0, 2.6, 180f);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(5f);
                    Smokers.of(r).lightAged(Smokable.ZIGARRE, clock - 5000, clock);
                    Smokers.setDrawing(c.level.getPlayerByUUID(r), Smokers.of(r), true, clock);
                });
                advance(ctx, 2500);
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(r), Smokers.of(r), false, clock, 0));
                advance(ctx, 1600);
                shot(ctx, "wetter " + weather);
                remove(ctx, r);
                advance(ctx, 3000);
            }
            world.getServer().runCommand("weather clear");
            ctx.waitTicks(60);

            // --- The lighter does not catch the first time ------------------------------------
            {
                UUID f = spawn(ctx, "Feuer", 0, 1.9, 150f);
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(10f);
                    SmokeState fs = Smokers.of(f);
                    fs.light(Smokable.ZIGARETTE, clock);
                    fs.misfire = true;
                });
                long st = clock;
                for (int ms : new int[]{820, 1200, 1500, 1900, 3200}) {
                    advanceTo(ctx, st + ms);
                    shot(ctx, "feuerzeug fehlzuendung " + ms + "ms");
                }
                check("Fehlzuendung dauert laenger", ctx.computeOnClient(c -> Smokers.of(f).lightMs() == Smokable.ZIGARETTE.lightMs + 650));
                remove(ctx, f);
            }

            // --- Nicotine: buzz, flash and the shock, first person and from the front ----------
            {
                ctx.runOnClient(c -> {
                    c.player.setYRot(0f);
                    c.player.setXRot(5f);
                    DampfBarClient.choose(Smokable.VAPE);
                });
                advance(ctx, 2000);
                ctx.runOnClient(c -> de.lenno.dampfbar.Nicotine.level = 0.6f);
                advance(ctx, 400);
                shot(ctx, "nikotin buzz");
                ctx.runOnClient(c -> de.lenno.dampfbar.Nicotine.level = 0.86f);
                advance(ctx, 400);
                shot(ctx, "nikotin flash");
                check("Stufe Flash", ctx.computeOnClient(c -> de.lenno.dampfbar.Nicotine.stage(clock) == de.lenno.dampfbar.Nicotine.FLASH));
                ctx.runOnClient(c -> de.lenno.dampfbar.Nicotine.level = 0.99f);
                ctx.getInput().holdKey(o -> o.keySwapOffhand);
                advance(ctx, 1500);
                check("Nikotinschock", ctx.computeOnClient(c -> de.lenno.dampfbar.Nicotine.shocked(clock)));
                check("Ziehen gesperrt", ctx.computeOnClient(c -> !Smokers.local().drawing));
                advance(ctx, 600);
                shot(ctx, "nikotin schock ego");
                ctx.getInput().releaseKey(o -> o.keySwapOffhand);
                advance(ctx, 1500);
                shot(ctx, "nikotin schock ego spaeter");
                ctx.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                advance(ctx, 600);
                shot(ctx, "nikotin schock vorne");
                advance(ctx, 700);
                shot(ctx, "nikotin schock vorne 2");
                ctx.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
                // nearly over
                ctx.runOnClient(c -> de.lenno.dampfbar.Nicotine.shockAt = clock - de.lenno.dampfbar.Nicotine.SHOCK_MS + 800);
                advance(ctx, 1500);
                check("Schock vorbei", ctx.computeOnClient(c -> !de.lenno.dampfbar.Nicotine.shocked(clock)));
                shot(ctx, "nikotin nach schock");
                ctx.runOnClient(c -> {
                    DampfBarClient.choose(Smokable.AUS);
                    de.lenno.dampfbar.Nicotine.reset();
                    Smokers.local().setNic(0, clock);
                });
                advance(ctx, 1500);

                // someone else in a shock: holds the head, sways, coughs
                UUID n = spawn(ctx, "Kumpel", 0, 1.9, 180f);
                ctx.runOnClient(c -> {
                    c.player.setXRot(10f);
                    SmokeState ns = Smokers.of(n);
                    ns.lightAged(Smokable.ZIGARETTE, clock - 5000, clock);
                    ns.setNic(de.lenno.dampfbar.Nicotine.SHOCK, clock);
                });
                for (int ms : new int[]{900, 1700, 2600}) {
                    advance(ctx, ms == 900 ? 900 : 800);
                    shot(ctx, "nikotin kumpel " + ms + "ms");
                }
                remove(ctx, n);

                // with the bong, head down / up, from the front and the side
                UUID b = spawn(ctx, "Bongkopf", 0, 1.9, 180f);
                ctx.runOnClient(c -> {
                    SmokeState bs = Smokers.of(b);
                    bs.lightAged(Smokable.BONG, clock - 5000, clock);
                    bs.setNic(de.lenno.dampfbar.Nicotine.SHOCK, clock);
                });
                advance(ctx, 900);
                for (float pitch : new float[]{0f, 45f, -30f}) {
                    for (float yaw : new float[]{180f, 120f, 90f}) {
                        ctx.runOnClient(c -> {
                            RemotePlayer k = (RemotePlayer) c.level.getPlayerByUUID(b);
                            k.absSnapTo(k.getX(), k.getY(), k.getZ(), yaw, pitch);
                            k.xRotO = pitch;
                            k.setYHeadRot(yaw);
                            k.yHeadRotO = yaw;
                            k.yBodyRot = yaw;
                            k.yBodyRotO = yaw;
                        });
                        advance(ctx, 200);
                        shot(ctx, "schock bong p" + (int) pitch + " y" + (int) yaw);
                    }
                }
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(b), Smokers.of(b), true, clock));
                advance(ctx, 700);
                shot(ctx, "schock bong zieht");
                remove(ctx, b);
            }

            // --- First person: the smoke must leave the tip we see, whichever way we look ------
            ctx.runOnClient(c -> DampfBarClient.choose(Smokable.ZIGARETTE));
            advance(ctx, 3500);
            for (float yaw : new float[]{0f, 90f, 200f, -60f}) {
                for (float pitch : new float[]{0f, 35f}) {
                    ctx.runOnClient(c -> {
                        c.player.setYRot(yaw);
                        c.player.setXRot(pitch);
                    });
                    advance(ctx, 1600);
                    shot(ctx, "ego rauch y" + (int) yaw + " p" + (int) pitch);
                }
            }
            ctx.runOnClient(c -> DampfBarClient.choose(Smokable.AUS));
            advance(ctx, 1500);

            // --- Settings ---------------------------------------------------------------------
            ctx.setScreen(() -> new de.lenno.dampfbar.SettingsScreen(null));
            advance(ctx, 600);
            shot(ctx, "einstellungen");
            ctx.setScreen(() -> null);

            // --- Lighting, close and at an angle ----------------------------------------------------
            UUID kumpel = spawn(ctx, "Kumpel", 0, 1.9, 150f);
            ctx.runOnClient(c -> c.player.setXRot(10f));
            ctx.waitTicks(5);
            ctx.runOnClient(c -> Smokers.of(kumpel).light(Smokable.ZIGARETTE, clock));
            long start = clock;
            for (int ms : new int[]{500, 1000, 1300, 2300}) {
                advanceTo(ctx, start + ms);
                shot(ctx, "anzuenden " + ms + "ms");
            }
            advance(ctx, 1500);
            ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(kumpel), Smokers.of(kumpel), true, clock));
            advance(ctx, 1000);
            ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(kumpel), Smokers.of(kumpel), false, clock));
            advance(ctx, 500);
            shot(ctx, "pustet");
            // AFK: a minute without doing anything puts it into the corner of the mouth...
            advance(ctx, 800);
            shot(ctx, "nicht afk");
            ctx.runOnClient(c -> Smokers.of(kumpel).lastActive = clock - 61_000);
            advance(ctx, 1000);
            shot(ctx, "afk mundwinkel");
            ctx.runOnClient(c -> {
                if (!Smokers.of(kumpel).afk) throw new AssertionError("Nach 1 min nicht AFK");
            });
            // ...and doing something takes it out again.
            ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(kumpel), Smokers.of(kumpel), true, clock));
            advance(ctx, 900);
            shot(ctx, "afk vorbei zieht");
            ctx.runOnClient(c -> {
                if (Smokers.of(kumpel).afk) throw new AssertionError("Beim Ziehen noch AFK");
                Smokers.setDrawing(c.level.getPlayerByUUID(kumpel), Smokers.of(kumpel), false, clock);
            });
            advance(ctx, 600);
            // Burns down, then gets flicked away.
            ctx.runOnClient(c -> Smokers.of(kumpel).burn = 0.55f);
            advance(ctx, 100);
            shot(ctx, "halb aufgeraucht");
            ctx.runOnClient(c -> Smokers.of(kumpel).burn = 1f);
            advance(ctx, 100);
            shot(ctx, "aufgeraucht");
            ctx.runOnClient(c -> {
                SmokeState st = Smokers.of(kumpel);
                st.putOut(clock);
                Smokers.onPutOut(c.level.getPlayerByUUID(kumpel), st);
            });
            advance(ctx, 250);
            shot(ctx, "schnipst");
            advance(ctx, 500);
            shot(ctx, "stummel fliegt");
            advance(ctx, 1200);
            shot(ctx, "stummel liegt");
            ctx.runOnClient(c -> {
                if (de.lenno.dampfbar.render.Stubs.count() == 0) throw new AssertionError("Kein Stummel geflogen");
            });
            int[] lastColor = {0};
            int n = 0;
            for (Smokable it : new Smokable[]{Smokable.JOINT, Smokable.BONG, Smokable.VAPE, Smokable.VAPE}) {
                ctx.runOnClient(c -> Smokers.of(kumpel).light(it, clock));
                advance(ctx, 3000);
                if (it == Smokable.VAPE) ctx.runOnClient(c -> {
                    int col = Smokers.of(kumpel).vapeColor;
                    if (col == lastColor[0]) throw new AssertionError("Vape hat wieder dieselbe Farbe");
                    lastColor[0] = col;
                });
                n++;
                shot(ctx, "nah " + it.id + (it == Smokable.VAPE ? " " + n : ""));
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(kumpel), Smokers.of(kumpel), true, clock));
                advance(ctx, 900);
                shot(ctx, "nah " + it.id + " zieht");
                ctx.runOnClient(c -> Smokers.setDrawing(c.level.getPlayerByUUID(kumpel), Smokers.of(kumpel), false, clock));
                advance(ctx, 400);
            }
            remove(ctx, kumpel);

            // --- Ourselves: first person ---------------------------------------------------------
            // Something in the main hand, so we can tell the swap key did not swap.
            world.getServer().runCommand("give @a minecraft:torch 1");
            ctx.waitTicks(5);
            ctx.runOnClient(c -> {
                c.player.setXRot(0f);
                DampfBarClient.choose(Smokable.ZIGARETTE);
            });
            start = clock;
            for (int ms : new int[]{300, 950, 1300, 2000}) {
                advanceTo(ctx, start + ms);
                shot(ctx, "ich ego " + ms + "ms");
            }
            advance(ctx, 1500);
            shot(ctx, "ich ego steady");
            ctx.getInput().holdKey(o -> o.keySwapOffhand);
            advance(ctx, 900);
            shot(ctx, "ich ego zieht");
            check("F zieht", ctx.computeOnClient(c -> Smokers.local().drawing));
            check("Offhand nicht getauscht", ctx.computeOnClient(c -> c.player.getOffhandItem().isEmpty() && !c.player.getMainHandItem().isEmpty()));
            ctx.getInput().releaseKey(o -> o.keySwapOffhand);
            advance(ctx, 500);
            shot(ctx, "ich ego pustet");
            advance(ctx, 1500);

            // --- The vape game: the marker runs while F is held, letting go decides -------------
            ctx.runOnClient(c -> DampfBarClient.choose(Smokable.VAPE));
            advance(ctx, 2800);
            ctx.getInput().holdKey(o -> o.keySwapOffhand);
            start = clock;
            for (int ms : new int[]{300, 650, 1000}) {
                advanceTo(ctx, start + ms);
                shot(ctx, "vape spiel " + ms + "ms");
            }
            check("Vape-Spiel: zieht", ctx.computeOnClient(c -> Smokers.local().drawing));
            ctx.getInput().releaseKey(o -> o.keySwapOffhand);
            advance(ctx, 100);
            shot(ctx, "vape spiel ergebnis");
            check("Vape-Spiel: Ergebnis gesetzt", ctx.computeOnClient(c -> de.lenno.dampfbar.VapeGame.lastResult >= 0));
            advance(ctx, 900);
            shot(ctx, "vape spiel ergebnis spaeter");
            advance(ctx, 1500);
            shot(ctx, "vape spiel weg");
            // more rounds: the fields sit elsewhere each time, the marker speeds up, battery runs low
            for (int round = 1; round <= 3; round++) {
                final int r = round;
                ctx.runOnClient(c -> Smokers.local().vapeUsedMs = r == 3 ? 39_000 : r * 9_000L);
                ctx.getInput().holdKey(o -> o.keySwapOffhand);
                long rs = clock;
                for (int ms : new int[]{400, 3600}) {
                    advanceTo(ctx, rs + ms);
                    shot(ctx, "vape spiel runde " + r + " " + ms + "ms");
                }
                final float c0 = r;
                ctx.getInput().releaseKey(o -> o.keySwapOffhand);
                advance(ctx, 2600);
            }
            check("Felder wandern", ctx.computeOnClient(c -> de.lenno.dampfbar.VapeGame.center != 0.5f));

            for (Smokable s : new Smokable[]{Smokable.ZIGARRE, Smokable.VAPE, Smokable.PFEIFE, Smokable.SHISHA}) {
                ctx.runOnClient(c -> DampfBarClient.choose(s));
                advance(ctx, 2800);
                shot(ctx, "ich ego " + s.id);
            }

            // --- Sitting with the hookah: cannot walk, camera low, seen from behind and front ----
            check("Shisha sitzt", ctx.computeOnClient(c -> Smokers.local().sit(DampfBarClient.now()) > 0.99f));
            double[] before = ctx.computeOnClient(c -> new double[]{c.player.getX(), c.player.getZ()});
            ctx.getInput().holdKey(o -> o.keyUp);
            advance(ctx, 1000);
            ctx.getInput().releaseKey(o -> o.keyUp);
            check("Sitzend nicht laufen", ctx.computeOnClient(c -> Math.abs(c.player.getX() - before[0]) + Math.abs(c.player.getZ() - before[1]) < 0.01));
            ctx.runOnClient(c -> c.player.setXRot(35f));
            advance(ctx, 200);
            shot(ctx, "shisha sitzt ego");
            ctx.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
            ctx.runOnClient(c -> c.player.setXRot(25f));
            advance(ctx, 300);
            shot(ctx, "shisha sitzt hinten");
            ctx.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            advance(ctx, 300);
            shot(ctx, "shisha sitzt vorne");
            ctx.runOnClient(c -> c.player.setYRot(c.player.getYRot() + 60f));
            advance(ctx, 300);
            shot(ctx, "shisha sitzt kopf gedreht");
            // The bar with all its pictures.
            ctx.setScreen(() -> new de.lenno.dampfbar.SmokeBarScreen());
            advance(ctx, 600);
            shot(ctx, "leiste");
            ctx.setScreen(() -> null);
            ctx.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            ctx.runOnClient(c -> DampfBarClient.choose(Smokable.AUS));
            advance(ctx, 1000);
            check("Aufgestanden", ctx.computeOnClient(c -> Smokers.local().sit(DampfBarClient.now()) == 0f));

        }
        DampfBarClient.clockOverride = -1;
        LOG.info("[GameTest] done, {} screenshots, failures: {}", shots, failures);
        if (!failures.isEmpty()) throw new AssertionError("Failed: " + failures);
    }

    /** 26.3 calls it getConnection(), 26.1.2 getClientLevel(); both have waitForChunksRender(). */
    private static void waitForChunks(TestSingleplayerContext world) {
        try {
            java.lang.reflect.Method m;
            try {
                m = TestSingleplayerContext.class.getMethod("getConnection");
            } catch (NoSuchMethodException e) {
                try {
                    m = TestSingleplayerContext.class.getMethod("getClientLevel");
                } catch (NoSuchMethodException e2) {
                    m = TestSingleplayerContext.class.getMethod("getClientWorld"); // 1.21.11
                }
            }
            Object ctx = m.invoke(world);
            m.getReturnType().getMethod("waitForChunksRender").invoke(ctx);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private void turn(ClientGameTestContext ctx, UUID u, float yaw) {
        ctx.runOnClient(c -> {
            RemotePlayer k = (RemotePlayer) c.level.getPlayerByUUID(u);
            k.absSnapTo(k.getX(), k.getY(), k.getZ(), yaw, 0f);
            k.setYHeadRot(yaw);
            k.yBodyRot = yaw;
            k.yBodyRotO = yaw;
            k.yHeadRotO = yaw;
            SmokeState s = Smokers.of(u);
            if (s.anchored) s.anchorYaw = yaw;
        });
    }

    private void remove(ClientGameTestContext ctx, UUID u) {
        ctx.runOnClient(c -> {
            c.level.removeEntity(c.level.getPlayerByUUID(u).getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            Smokers.forget(u);
            de.lenno.dampfbar.render.Smoke.clear();
        });
    }

    private UUID spawn(ClientGameTestContext ctx, String name, double dx, double dz, float yaw) {
        UUID id = UUID.nameUUIDFromBytes(("dampfbar-fake-" + name).getBytes());
        fakes.add(id);
        ctx.runOnClient(c -> {
            RemotePlayer f = new RemotePlayer(c.level, new GameProfile(id, name));
            var p = c.player;
            f.absSnapTo(p.getX() + dx, p.getY(), p.getZ() + dz, yaw, 0f);
            f.setYHeadRot(yaw);
            f.yBodyRot = yaw;
            f.yBodyRotO = yaw;
            f.yHeadRotO = yaw;
            f.setId(500000 + fakes.size());
            c.level.addEntity(f);
        });
        return id;
    }

    /** Move the clock forward in game-tick steps so particles and effects run as in play. */
    private void advance(ClientGameTestContext ctx, long ms) {
        advanceTo(ctx, clock + ms);
    }

    private void advanceTo(ClientGameTestContext ctx, long target) {
        while (clock < target) {
            clock = Math.min(target, clock + 50);
            DampfBarClient.clockOverride = clock;
            ctx.waitTick();
        }
    }

    private final List<String> failures = new ArrayList<>();

    private void check(String what, boolean ok) {
        LOG.info("[GameTest] {}: {}", what, ok ? "ok" : "FAILED");
        if (!ok) failures.add(what);
    }

    private void shot(ClientGameTestContext ctx, String name) {
        ctx.takeScreenshot(String.format("%02d %s", ++shots, name));
    }
}
