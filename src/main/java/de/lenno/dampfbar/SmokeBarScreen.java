package de.lenno.dampfbar;

import com.mojang.blaze3d.platform.InputConstants;
import de.lenno.dampfbar.compat.Gfx;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/**
 * The smoke bar: a row of glass slots like a hotbar, just below the crosshair. The world stays
 * clear behind it. Hovering a slot clicks and lifts it; click it, press its number key, or let go of the key
 * after holding it to pick.
 */
public class SmokeBarScreen extends de.lenno.dampfbar.compat.BarScreen {

    private static final Smokable[] ITEMS = Smokable.values();
    private static final int SLOT = 24, GAP = 4, PAD = 4, ICON = 16, SEP = 6;
    /** The gear after the items opens the settings. */
    private static final int GEAR = ITEMS.length, SLOTS = ITEMS.length + 1;
    /** Holding the key longer than this and letting go picks the hovered slot. */
    private static final long HOLD_MS = 220;

    static final Style UI = font("ui");
    static final Style BOLD = font("bold");

    private final long openedAt = System.currentTimeMillis();
    private final float[] hover = new float[SLOTS];
    private long lastFrame = System.nanoTime();
    private int hovered = -1;
    private float labelFade;
    private int labelIndex = -1;

    private int barX, barY, barW, barH;

    public SmokeBarScreen() {
        super(Component.translatable("key.category.dampfbar.general"));
    }

    private static Style font(String name) {
        return Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(DampfBarClient.MOD_ID, name)));
    }

    @Override
    protected void init() {
        barW = SLOTS * SLOT + (SLOTS - 1) * GAP + SEP + PAD * 2;
        barH = SLOT + PAD * 2;
        barX = (width - barW) / 2;
        barY = height / 2 + 40;
    }

    private int slotX(int i) {
        return barX + PAD + i * (SLOT + GAP) + (i == GEAR ? SEP : 0);
    }

    /** Slot under the mouse; the gaps count to the nearer slot so moving along never flickers. */
    private int slotAt(double mx, double my) {
        if (my < barY - 10 || my > barY + barH + 10) return -1;
        if (mx < barX || mx >= barX + barW) return -1;
        int i = (int) ((mx - barX - PAD + GAP / 2.0) / (SLOT + GAP));
        return Math.max(0, Math.min(SLOTS - 1, i));
    }

    private void setHovered(int i) {
        if (i == hovered) return;
        hovered = i;
        if (i >= 0) {
            labelIndex = i;
            // Clean little tick, a bit higher to the right like keys on a xylophone.
            DampfBarClient.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.55f + i * 0.05f, 0.22f);
        }
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    protected void draw(Gfx g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;

        setHovered(slotAt(mouseX, mouseY));
        for (int i = 0; i < SLOTS; i++) {
            hover[i] = approach(hover[i], i == hovered ? 1f : 0f, dt * 14f);
        }
        labelFade = approach(labelFade, hovered >= 0 ? 1f : 0f, dt * 12f);

        float open = ease(Math.min(1f, (System.currentTimeMillis() - openedAt) / 160f));
        g.pose().pushMatrix();
        g.pose().translate(0, (1f - open) * 8f);

        // Bar body: dark glass.
        round(g, barX, barY, barW, barH, 7, alpha(0x5A000000, open));

        Smokable lit = DampfBarClient.current();
        // thin divider before the gear
        g.fill(slotX(GEAR) - SEP / 2 - GAP / 2 - 1, barY + PAD + 4, slotX(GEAR) - SEP / 2 - GAP / 2, barY + barH - PAD - 4, alpha(0x40FFFFFF, open));
        for (int i = 0; i < SLOTS; i++) {
            float h = hover[i];
            float cx = slotX(i) + SLOT / 2f;
            float cy = barY + PAD + SLOT / 2f - h * 3f;
            float s = 1f + h * 0.12f;

            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale(s);
            int fill = mix(0x1CFFFFFF, 0xF0FFFFFF, h);
            round(g, -SLOT / 2, -SLOT / 2, SLOT, SLOT, 5, alpha(fill, open));
            int tint = mix(0xFFFFFFFF, 0xFF151515, h);
            g.icon(Identifier.fromNamespaceAndPath(DampfBarClient.MOD_ID, i == GEAR ? "textures/gui/settings.png" : ITEMS[i].icon()),
                    -ICON / 2, -ICON / 2, ICON, alpha(tint, open));
            g.pose().popMatrix();

            // Slot number, tiny, top-left.
            small(g, String.valueOf(i == GEAR ? 9 : i + 1), slotX(i) + 2.5f, barY + PAD + 1.5f - h * 3f, 0.55f,
                    alpha(mix(0x70FFFFFF, 0x90151515, h), open), UI);

            // Dot under what is lit right now.
            if (i < GEAR && lit == ITEMS[i]) {
                round(g, (int) cx - 1, barY + barH - 3, 3, 2, 1, alpha(0xE0FFFFFF, open));
            }
        }

        // Name above the bar.
        if (labelIndex >= 0 && labelFade > 0.02f) {
            boolean gear = labelIndex == GEAR;
            String name = (gear ? Component.translatable("dampfbar.settings") : ITEMS[labelIndex].title()).getString();
            String sub = (gear ? Component.translatable("dampfbar.settings.sub") : ITEMS[labelIndex].subtitle()).getString();
            int nw = width(name, BOLD);
            int sw = (int) (width(sub, UI) * 0.75f);
            int pw = Math.max(nw, sw) + 16;
            int ph = 25;
            int px = width / 2 - pw / 2;
            int py = barY - ph - 6 + Math.round((1f - labelFade) * 3f);
            float a = labelFade * open;
            round(g, px, py, pw, ph, 6, alpha(0x5A000000, a));
            text(g, name, width / 2 - nw / 2, py + 4, alpha(0xFFFFFFFF, a), BOLD);
            small(g, sub, width / 2f - sw / 2f, py + 15.5f, 0.75f, alpha(0xB0FFFFFF, a), UI);
        }

        // Hint below.
        String hint = Component.translatable("dampfbar.hint", DampfBarClient.menuKeyName()).getString();
        float hw = width(hint, UI) * 0.7f;
        small(g, hint, width / 2f - hw / 2f, barY + barH + 5, 0.7f, alpha(0x8CFFFFFF, open), UI);

        g.pose().popMatrix();
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        // 26.3+ numbers mouse buttons from 1 (SDL), older versions from 0 (GLFW).
        if (e.button() == de.lenno.dampfbar.compat.Compat.LEFT_BUTTON) {
            int i = slotAt(e.x(), e.y());
            if (i >= 0) {
                pick(i);
                return true;
            }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (k >= InputConstants.KEY_1 && k < InputConstants.KEY_1 + ITEMS.length) {
            pick(k - InputConstants.KEY_1);
            return true;
        }
        if (k == InputConstants.KEY_9) {
            pick(GEAR);
            return true;
        }
        if (DampfBarClient.isMenuKey(e)) {
            onClose();
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean keyReleased(KeyEvent e) {
        if (DampfBarClient.isMenuKey(e) && System.currentTimeMillis() - openedAt > HOLD_MS) {
            if (hovered >= 0) pick(hovered);
            else onClose();
            return true;
        }
        return super.keyReleased(e);
    }

    private void pick(int i) {
        if (i == GEAR) {
            de.lenno.dampfbar.compat.Compat.setScreen(minecraft, new SettingsScreen(null));
            return;
        }
        DampfBarClient.choose(ITEMS[i]);
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- small drawing kit ----------------------------------------------------------------------

    private int width(String s, Style style) {
        return font.width(FormattedCharSequence.forward(s, style));
    }

    private void text(Gfx g, String s, int x, int y, int color, Style style) {
        g.text(font, FormattedCharSequence.forward(s, style), x, y, color, false);
    }

    private void small(Gfx g, String s, float x, float y, float scale, int color, Style style) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        text(g, s, 0, 0, color, style);
        g.pose().popMatrix();
    }

    /** Rounded box; corners are cut row by row so they read as round at GUI scale. */
    static void round(Gfx g, int x, int y, int w, int h, int r, int argb) {
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        int row = 0;
        while (row < h) {
            int inset = inset(row, h, r);
            int end = row + 1;
            while (end < h && inset(end, h, r) == inset) end++;
            g.fill(x + inset, y + row, x + w - inset, y + end, argb);
            row = end;
        }
    }

    private static int inset(int row, int h, int r) {
        if (r <= 0) return 0;
        float d = Math.max(r - row - 0.5f, row + 0.5f - (h - r));
        if (d <= 0) return 0;
        return Math.round(r - (float) Math.sqrt(Math.max(0f, r * r - d * d)));
    }

    static float approach(float v, float target, float step) {
        return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
    }

    private static float ease(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    static int alpha(int argb, float f) {
        int a = Math.round((argb >>> 24) * Math.max(0f, Math.min(1f, f)));
        return (Math.max(a, 0) << 24) | (argb & 0xFFFFFF);
    }

    static int mix(int a, int b, float t) {
        int r = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = (a >>> shift) & 0xFF, cb = (b >>> shift) & 0xFF;
            r |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return r;
    }
}
