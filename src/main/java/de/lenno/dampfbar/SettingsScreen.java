package de.lenno.dampfbar;

import com.mojang.blaze3d.platform.InputConstants;
import de.lenno.dampfbar.compat.Compat;
import de.lenno.dampfbar.compat.Gfx;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import static de.lenno.dampfbar.SmokeBarScreen.alpha;
import static de.lenno.dampfbar.SmokeBarScreen.approach;
import static de.lenno.dampfbar.SmokeBarScreen.mix;
import static de.lenno.dampfbar.SmokeBarScreen.round;

/** The settings, in the same dark glass as the bar. Click a row (or press its number) to change it. */
public class SettingsScreen extends de.lenno.dampfbar.compat.BarScreen {

    private static final int ROWS = 6, ROW_H = 20, W = 236, PAD = 10, HEAD = 26, FOOT = 34;

    private final Screen back;
    private final long openedAt = System.currentTimeMillis();
    private final float[] hover = new float[ROWS];
    private long lastFrame = System.nanoTime();
    private int hovered = -1;
    private int px, py, ph;

    public SettingsScreen(Screen back) {
        super(Component.translatable("dampfbar.settings"));
        this.back = back;
    }

    @Override
    protected void init() {
        ph = HEAD + ROWS * ROW_H + FOOT;
        px = (width - W) / 2;
        py = (height - ph) / 2;
    }

    private int rowAt(double mx, double my) {
        if (mx < px || mx >= px + W) return -1;
        int i = (int) Math.floor((my - py - HEAD) / ROW_H);
        return i >= 0 && i < ROWS ? i : -1;
    }

    private Component label(int i) {
        return Component.translatable(switch (i) {
            case 0 -> "dampfbar.set.smoke";
            case 1 -> "dampfbar.set.volume";
            case 2 -> "dampfbar.set.game";
            case 3 -> "dampfbar.set.liquid";
            case 4 -> "dampfbar.set.wind";
            default -> "dampfbar.set.nicotine";
        });
    }

    private Component value(int i) {
        Config c = Config.get();
        return switch (i) {
            case 0 -> Component.translatable("dampfbar.set.smoke." + c.smoke);
            case 1 -> Component.literal(c.volume + " %");
            case 2 -> onOff(c.vapeGame);
            case 3 -> c.liquid.title();
            case 4 -> onOff(c.wind);
            default -> onOff(c.nicotine);
        };
    }

    private static Component onOff(boolean b) {
        return Component.translatable(b ? "dampfbar.set.on" : "dampfbar.set.off");
    }

    private void change(int i) {
        Config c = Config.get();
        switch (i) {
            case 0 -> c.smoke = (c.smoke + 1) % 3;
            case 1 -> c.volume = c.volume >= 100 ? 0 : Math.min(100, c.volume + 25);
            case 2 -> c.vapeGame = !c.vapeGame;
            case 3 -> c.liquid = Config.Liquid.byIndex((c.liquid.ordinal() + 1) % Config.Liquid.values().length);
            case 4 -> c.wind = !c.wind;
            default -> {
                c.nicotine = !c.nicotine;
                if (!c.nicotine) Nicotine.reset();
            }
        }
        c.save();
        DampfBarClient.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.7f, 0.25f);
    }

    @Override
    protected void draw(Gfx g, int mouseX, int mouseY, float delta) {
        long nowN = System.nanoTime();
        float dt = Math.min(0.1f, (nowN - lastFrame) / 1e9f);
        lastFrame = nowN;
        int h = rowAt(mouseX, mouseY);
        if (h != hovered && h >= 0) DampfBarClient.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.55f + h * 0.05f, 0.18f);
        hovered = h;
        for (int i = 0; i < ROWS; i++) hover[i] = approach(hover[i], i == hovered ? 1f : 0f, dt * 14f);
        float open = Math.min(1f, (System.currentTimeMillis() - openedAt) / 160f);
        open = 1f - (1f - open) * (1f - open) * (1f - open);

        g.pose().pushMatrix();
        g.pose().translate(0, (1f - open) * 8f);
        round(g, px, py, W, ph, 8, alpha(0x78000000, open));
        String title = getTitle().getString();
        text(g, title, width / 2 - width(title, SmokeBarScreen.BOLD) / 2, py + 9, alpha(0xFFFFFFFF, open), SmokeBarScreen.BOLD);

        Config c = Config.get();
        for (int i = 0; i < ROWS; i++) {
            float hv = hover[i];
            int y = py + HEAD + i * ROW_H;
            round(g, px + PAD - 4, y + 1, W - 2 * PAD + 8, ROW_H - 2, 5, alpha(mix(0x12FFFFFF, 0xF0FFFFFF, hv), open));
            int fg = alpha(mix(0xE6FFFFFF, 0xFF151515, hv), open);
            small(g, (i + 1) + "", px + PAD, y + 7, 0.6f, alpha(mix(0x70FFFFFF, 0x90151515, hv), open));
            text(g, label(i).getString(), px + PAD + 8, y + 6, fg, SmokeBarScreen.UI);
            String v = value(i).getString();
            int vx = px + W - PAD - width(v, SmokeBarScreen.UI);
            if (i == 3) {
                // a dot in the liquid's colour
                round(g, vx - 10, y + 7, 6, 6, 3, alpha(0xFF000000 | c.liquid.rgb, open));
            }
            boolean off = (i == 2 && !c.vapeGame) || (i == 4 && !c.wind) || (i == 5 && !c.nicotine);
            text(g, v, vx, y + 6, off ? alpha(mix(0x80FFFFFF, 0x90151515, hv), open) : fg, SmokeBarScreen.UI);
        }

        // Nicotine level, so you see it coming.
        int by = py + HEAD + ROWS * ROW_H + 8;
        String nic = Component.translatable("dampfbar.set.level").getString();
        small(g, nic, px + PAD, by, 0.75f, alpha(0xB0FFFFFF, open));
        int bx = px + PAD + 60, bw = W - 2 * PAD - 60;
        round(g, bx, by, bw, 6, 3, alpha(0x30FFFFFF, open));
        long now = DampfBarClient.now();
        float lv = Nicotine.shocked(now) ? 1f : Nicotine.level;
        int col = Nicotine.shocked(now) ? 0xFF6FCF3F : lv >= Nicotine.FLASH_AT ? 0xFFB5E05A : lv >= Nicotine.BUZZ_AT ? 0xFFE8E070 : 0xFFFFFFFF;
        if (lv > 0.01f) round(g, bx, by, Math.max(6, Math.round(bw * lv)), 6, 3, alpha(col, open));
        String hint = Component.translatable("dampfbar.set.hint").getString();
        float hw = width(hint, SmokeBarScreen.UI) * 0.7f;
        small(g, hint, width / 2f - hw / 2f, py + ph - 12, 0.7f, alpha(0x8CFFFFFF, open));
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (e.button() == Compat.LEFT_BUTTON) {
            int i = rowAt(e.x(), e.y());
            if (i >= 0) {
                change(i);
                return true;
            }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (k >= InputConstants.KEY_1 && k < InputConstants.KEY_1 + ROWS) {
            change(k - InputConstants.KEY_1);
            return true;
        }
        if (DampfBarClient.isMenuKey(e)) {
            onClose();
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public void onClose() {
        Compat.setScreen(minecraft, back);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int width(String s, Style style) {
        return font.width(FormattedCharSequence.forward(s, style));
    }

    private void text(Gfx g, String s, int x, int y, int color, Style style) {
        g.text(font, FormattedCharSequence.forward(s, style), x, y, color, false);
    }

    private void small(Gfx g, String s, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        text(g, s, 0, 0, color, SmokeBarScreen.UI);
        g.pose().popMatrix();
    }
}
