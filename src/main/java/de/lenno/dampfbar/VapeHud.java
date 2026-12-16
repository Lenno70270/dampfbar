package de.lenno.dampfbar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import de.lenno.dampfbar.compat.Gfx;
import net.minecraft.network.chat.Component;

/**
 * The vape game on screen: at the left edge the vape itself, in its neon colour, stands as the
 * bar. Inside, the fields (jellyfish in the middle, rings, ghost, the rest plain) and a white
 * marker that runs up and down while drawing. Letting go flashes what came out.
 */
public final class VapeHud {

    static final int JELLY_C = 0xFFFF2FD0, RINGS_C = 0xFF00E5FF, GHOST_C = 0xFFB388FF;
    private static final long SHOW_RESULT_MS = 1300, FADE_MS = 180;

    /** When it last started to show, and until when it was last wanted (both real times). */
    private static long showFrom = -1, wantedAt = -1;

    private VapeHud() {
    }

    public static void extract(Gfx g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        SmokeState s = Smokers.local();
        long now = DampfBarClient.now();
        boolean vape = s.item == Smokable.VAPE && s.active();
        boolean playing = vape && s.drawing && !s.vapeEmpty() && Config.get().vapeGame;
        boolean result = vape && !s.drawing && VapeGame.lastResult >= 0 && now - VapeGame.lastResultAt < SHOW_RESULT_MS;
        // Fade from timestamps only, so it never flickers from frame to frame.
        if (playing || result) {
            if (showFrom < 0 || now - wantedAt > FADE_MS) showFrom = now;
            wantedAt = now;
        }
        if (wantedAt < 0) return;
        float in = Math.min(1f, (now - showFrom) / (float) FADE_MS);
        float out = 1f - Math.min(1f, Math.max(0, now - wantedAt) / (float) FADE_MS);
        float a = Math.min(in, out);
        if (a <= 0.01f) {
            if (out <= 0f) showFrom = wantedAt = -1;
            return;
        }
        int col = s.vapeColor | 0xFF000000;
        int h = Math.min(170, Math.max(90, g.guiHeight() * 45 / 100));
        int w = 16;
        int x = 8;
        int y = (g.guiHeight() - h) / 2;

        // neon glow behind it
        for (int i = 4; i >= 1; i--) round(g, x - i * 2, y - i * 2, w + i * 4, h + i * 4, 6 + i * 2, alpha(col, a * 0.07f));
        // mouthpiece, shell, dark window
        round(g, x + 3, y - 12, w - 6, 14, 3, alpha(0xFF121214, a));
        round(g, x, y, w, h, 5, alpha(col, a));
        round(g, x + 3, y + 3, w - 6, h - 6, 3, alpha(0xF00C0C10, a));
        // chrome bottom with the cyan LED
        round(g, x + 2, y + h - 2, w - 4, 6, 2, alpha(0xFFB8BCC4, a));
        g.fill(x + w / 2 - 2, y + h + 1, x + w / 2 + 2, y + h + 3, alpha(RINGS_C, a));

        // fields, from the centre out
        int top = y + 5, bot = y + h - 5, ix0 = x + 5, ix1 = x + w - 5;
        int span = bot - top;
        g.fill(ix0, top, ix1, bot, alpha(0xFFFFFFFF, a * 0.12f));
        band(g, ix0, ix1, top, span, VapeGame.GHOST, alpha(GHOST_C, a));
        band(g, ix0, ix1, top, span, VapeGame.RINGS, alpha(RINGS_C, a));
        band(g, ix0, ix1, top, span, VapeGame.JELLY, alpha(JELLY_C, a));

        Font font = mc.font;
        float pos;
        int field;
        if (playing) {
            pos = VapeGame.marker(now - s.drawChange);
            field = now - s.drawChange < VapeGame.MIN_DRAW_MS ? 0 : VapeGame.fieldAt(pos);
        } else {
            pos = VapeGame.lastPos;
            field = VapeGame.lastResult;
        }
        int my = top + Math.round(pos * span);
        // marker: a white pill across the window, with a small arrow sticking out on the right
        boolean blink = result && (now - VapeGame.lastResultAt) / 120 % 2 == 0;
        int mc_ = blink && field != 0 ? color(field) : 0xFFFFFFFF;
        g.fill(x + 1, my - 1, x + w - 1, my + 2, alpha(0xC0000000, a));
        g.fill(x + 2, my - 1, x + w - 2, my + 1, alpha(mc_, a));
        for (int i = 0; i < 4; i++) g.fill(x + w + 1 + i, my - 3 + i, x + w + 2 + i, my + 4 - i, alpha(mc_, a));

        // legend
        battery(g, font, x, y + h + 8, w, s.charge(), now, a);

        int lx = x + w + 10, ly = y + h / 2 - 22;
        legend(g, font, lx, ly, JELLY_C, name(SmokeState.TRICK_JELLY) + " 5%", a, field == SmokeState.TRICK_JELLY);
        legend(g, font, lx, ly + 11, RINGS_C, name(SmokeState.TRICK_RINGS) + " 10%", a, field == SmokeState.TRICK_RINGS);
        legend(g, font, lx, ly + 22, GHOST_C, name(SmokeState.TRICK_GHOST) + " 20%", a, field == SmokeState.TRICK_GHOST);
        legend(g, font, lx, ly + 33, 0xFFE6E6E6, name(0) + " 65%", a, field == 0);

        if (result) {
            String name = VapeGame.lastShort ? Component.translatable("dampfbar.trick.short").getString()
                    : Component.translatable("dampfbar.trick." + VapeGame.lastResult).getString();
            float k = Math.min(1f, (now - VapeGame.lastResultAt) / 150f);
            g.pose().pushMatrix();
            g.pose().translate(lx, y - 4);
            g.pose().scale(1f + 0.4f * (1 - k));
            g.text(font, name, 0, 0, alpha(field == 0 ? 0xFFFFFFFF : color(field), a), true);
            g.pose().popMatrix();
        }
    }


    /** The vape's battery under the bar: fills green, yellow, red; blinks when nearly empty. */
    private static void battery(Gfx g, Font font, int x, int y, int w, float charge, long now, float a) {
        int bw = w - 3, bh = 8;
        boolean low = charge < 0.2f;
        boolean off = low && now / 300 % 2 == 0;
        int col = charge >= 0.5f ? 0xFF4CE05A : charge >= 0.2f ? 0xFFF0D23C : 0xFFFF3B3B;
        round(g, x, y, bw, bh, 2, alpha(0xFFB8BCC4, a));
        g.fill(x + bw, y + 2, x + bw + 2, y + bh - 2, alpha(0xFFB8BCC4, a));
        g.fill(x + 1, y + 1, x + bw - 1, y + bh - 1, alpha(0xFF0C0C10, a));
        int fill = Math.round((bw - 4) * Math.clamp(charge, 0f, 1f));
        if (fill > 0 && !off) g.fill(x + 2, y + 2, x + 2 + fill, y + bh - 2, alpha(col, a));
        String pct = Math.round(charge * 100) + "%";
        g.pose().pushMatrix();
        g.pose().translate(x + bw + 5, y + 1);
        g.pose().scale(0.75f);
        g.text(font, pct, 0, 0, alpha(low ? 0xFFFF6B6B : 0xFFE6E6E6, a), true);
        g.pose().popMatrix();
    }

    private static String name(int field) {
        return Component.translatable("dampfbar.trick." + field).getString().replace("!", "");
    }

    private static int color(int field) {
        return field == SmokeState.TRICK_JELLY ? JELLY_C : field == SmokeState.TRICK_RINGS ? RINGS_C : field == SmokeState.TRICK_GHOST ? GHOST_C : 0xFFFFFFFF;
    }

    private static void band(Gfx g, int x0, int x1, int top, int span, float half, int argb) {
        float c = VapeGame.center;
        int a = top + Math.round((c - half) * span), b = top + Math.round((c + half) * span);
        g.fill(x0, a, x1, Math.max(a + 1, b), argb);
    }

    private static void legend(Gfx g, Font font, int x, int y, int col, String s, float a, boolean on) {
        g.fill(x, y + 1, x + 6, y + 7, alpha(col, a));
        g.pose().pushMatrix();
        g.pose().translate(x + 9, y);
        g.pose().scale(0.75f);
        g.text(font, s, 0, 0, alpha(on ? 0xFFFFFFFF : 0xFFBBBBBB, a * (on ? 1f : 0.75f)), true);
        g.pose().popMatrix();
    }

    private static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    private static void round(Gfx g, int x, int y, int w, int h, int r, int argb) {
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int row = 0; row < h; row++) {
            float d = Math.max(r - row - 0.5f, row + 0.5f - (h - r));
            int inset = d <= 0 ? 0 : Math.round(r - (float) Math.sqrt(Math.max(0f, r * r - d * d)));
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, argb);
        }
    }
}
