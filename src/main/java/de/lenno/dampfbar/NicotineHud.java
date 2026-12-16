package de.lenno.dampfbar;

import de.lenno.dampfbar.compat.Gfx;
import net.minecraft.client.Minecraft;

/** Too much nicotine: the edges of the screen go a sickly green, pulsing during the shock. */
public final class NicotineHud {

    private static final int GREEN = 0x5FA83A;
    private static final int BANDS = 14;

    private NicotineHud() {
    }

    /** The level bar: shows while drawing (and in flash/shock), stays a moment after. */
    private static final long LINGER_MS = 1500, FADE_MS = 250;
    private static long barFrom = -1, barWanted = -1;
    private static float shown;

    public static void extract(Gfx g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        long now = DampfBarClient.now();
        vignette(g, now);
        bar(g, mc, now);
    }

    private static void bar(Gfx g, Minecraft mc, long now) {
        if (!Config.get().nicotine) return;
        SmokeState s = Smokers.local();
        boolean want = (s.active() && s.drawing) || Nicotine.stage(now) >= Nicotine.FLASH;
        if (want) {
            if (barFrom < 0 || now - barWanted > LINGER_MS + FADE_MS) barFrom = now;
            barWanted = now;
        }
        if (barWanted < 0) return;
        float in = Math.min(1f, (now - barFrom) / (float) FADE_MS);
        float out = 1f - Math.clamp((now - barWanted - LINGER_MS) / (float) FADE_MS, 0f, 1f);
        float a = Math.min(in, out);
        if (a <= 0.01f) {
            if (out <= 0f) barFrom = barWanted = -1;
            return;
        }
        boolean shock = Nicotine.shocked(now);
        float lv = shock ? 1f : Nicotine.level;
        // follows the level smoothly instead of jumping
        shown += (lv - shown) * 0.25f;
        int w = 90, h = 5;
        int x = g.guiWidth() / 2 - w / 2, y = g.guiHeight() - 56;
        int col = shock ? (now / 250 % 2 == 0 ? 0xFF6FCF3F : 0xFFB5F07A)
                : shown >= Nicotine.FLASH_AT ? 0xFFB5E05A : shown >= Nicotine.BUZZ_AT ? 0xFFE8E070 : 0xFFFFFFFF;
        SmokeBarScreen.round(g, x - 1, y - 1, w + 2, h + 2, 3, SmokeBarScreen.alpha(0x70000000, a));
        // marks where buzz and flash start
        int fill = Math.round(w * Math.clamp(shown, 0f, 1f));
        if (fill > 0) SmokeBarScreen.round(g, x, y, Math.max(3, fill), h, 2, SmokeBarScreen.alpha(col, a));
        for (float m : new float[]{Nicotine.BUZZ_AT, Nicotine.FLASH_AT}) {
            int mx = x + Math.round(w * m);
            g.fill(mx, y, mx + 1, y + h, SmokeBarScreen.alpha(0x60000000, a));
        }
        String label = net.minecraft.network.chat.Component.translatable("dampfbar.set.level").getString();
        g.pose().pushMatrix();
        g.pose().translate(x, y - 7);
        g.pose().scale(0.6f);
        g.text(mc.font, net.minecraft.util.FormattedCharSequence.forward(label, SmokeBarScreen.UI), 0, 0, SmokeBarScreen.alpha(0xC0FFFFFF, a), false);
        g.pose().popMatrix();
    }

    private static void vignette(Gfx g, long now) {
        float k = Nicotine.strength(now);
        if (k <= 0.01f) return;
        boolean shock = Nicotine.shocked(now);
        float pulse = shock ? 0.8f + 0.2f * (float) Math.sin(now / 260.0) : 1f;
        float max = 0.75f * k * pulse;
        int w = g.guiWidth(), h = g.guiHeight();
        int depth = Math.round(Math.min(w, h) * (0.2f + 0.16f * k));
        int step = Math.max(1, depth / BANDS);
        for (int i = 0; i < BANDS; i++) {
            float f = 1f - i / (float) BANDS;
            int a = Math.round(255 * max * f * f / 1.7f);
            if (a <= 0) continue;
            int c = a << 24 | GREEN;
            int o = i * step;
            // one ring: top, bottom, left, right
            g.fill(o, o, w - o, o + step, c);
            g.fill(o, h - o - step, w - o, h - o, c);
            g.fill(o, o + step, o + step, h - o - step, c);
            g.fill(w - o - step, o + step, w - o, h - o - step, c);
        }
        if (shock) {
            // a faint green veil over everything
            g.fill(0, 0, w, h, Math.round(255 * 0.1f * k) << 24 | GREEN);
        }
    }
}
