import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * Builds src/main/resources/assets/dampfbar/textures/entity/props.png: one 16-texel band per
 * material, drawn at 4x resolution (the models still say 64x512, so every model pixel gets 4x4
 * texels of detail).
 *
 *   java tools/PropsTexture.java src/main/resources/assets/dampfbar/textures/entity/props.png src/main/resources/assets/dampfbar/textures/entity/smoke.png
 */
public class PropsTexture {
    static final int S = 4, W = 64 * S, BAND = 16 * S, BANDS = 32;
    static final BufferedImage IMG = new BufferedImage(W, BAND * BANDS, BufferedImage.TYPE_INT_ARGB);
    static final Random R = new Random(1234);

    interface Px {
        int at(int x, int y);
    }

    public static void main(String[] args) throws Exception {
        band(0, (x, y) -> shade(0xF1EEE6, n(x, y, 0.05) + line(y, 7, 0.03)));               // paper
        band(1, (x, y) -> speck(0xD98A3D, 0x9E5A22, 0.16, x, y, 0.06));                     // filter (cork)
        band(2, (x, y) -> mix(0xFF4A12, 0xFFD25A, Math.max(0, n(x, y, 1))));                 // ember
        band(3, (x, y) -> speck(0x8E8C88, 0xD8D6D0, 0.3, x, y, 0.1));                       // ash
        band(4, (x, y) -> shade(0x7A4A26, n(x, y, 0.1) - vein(x, y) * 0.22));               // cigar leaf
        band(5, (x, y) -> shade(0xA3121C, n(x, y, 0.05) + (((x / 2 + y / 2) % 6 == 0) ? 0.12 : 0)));  // cigar band
        band(6, (x, y) -> shade(0xE2B33C, n(x, y, 0.08) + ((x + y) % 9 == 0 ? 0.18 : 0)));  // gold
        band(7, (x, y) -> shade(0x2E3138, n(x, y, 0.03) + line(y, 3, 0.05)));               // vape body
        band(8, (x, y) -> shade(0x141416, n(x, y, 0.05)));                                   // vape mouthpiece
        band(9, (x, y) -> 0xFFFFFFFF);                                                        // LED
        band(10, (x, y) -> shade(0x8B5A2B, grain(x, y, 0.18)));                              // wood
        band(11, (x, y) -> shade(0x1A1A1C, n(x, y, 0.05)));                                  // black
        band(12, (x, y) -> shade(0xD0312D, n(x, y, 0.04) + (y % BAND < BAND / 3 ? 0.08 : 0)));  // lighter red
        band(13, (x, y) -> shade(0xB9BEC4, n(x, y, 0.04) + line(y, 2, 0.06)));               // silver (brushed)
        band(14, (x, y) -> alpha(mix(0xFF7A1A, 0xFFC94A, Math.max(0, n(x, y, 0.8))), 0xC8));  // flame
        band(15, (x, y) -> speck(0x4A2A14, 0x7A4A22, 0.35, x, y, 0.1));                     // tobacco
        band(16, (x, y) -> speck(0xB5562E, 0x8A3E1F, 0.12, x, y, 0.07));                    // clay bowl
        band(17, (x, y) -> shade(0x1F9E9A, n(x, y, 0.05) + (x % 11 == 0 ? 0.18 : 0)));      // teal glass
        band(18, (x, y) -> shade(0x23304A, ((x + y) % 4 < 2 ? 0.1 : -0.1) + n(x, y, 0.04)));  // braided hose
        band(19, (x, y) -> alpha(0xFFF6C8, 0xE6));                                            // flame core
        band(20, (x, y) -> shade(0x55585E, (y % 3 == 0 ? -0.15 : 0.05) + n(x, y, 0.04)));   // ridged metal
        band(21, (x, y) -> shade(0xF4F4F4, n(x, y, 0.03)));                                  // white
        band(22, (x, y) -> shade(0x4A2C16, grain(x, y, 0.22)));                              // dark wood
        band(23, (x, y) -> alpha(0x4A8CFF, 0xD0));                                            // blue flame base
        band(24, (x, y) -> shade(0xC0368C, n(x, y, 0.06) + (y % BAND < 6 ? 0.2 : 0)));      // vape liquid
        band(25, (x, y) -> shade(0xE6EAEE, n(x, y, 0.03) + (x % 7 == 0 ? 0.08 : 0)));       // chrome
        band(26, (x, y) -> shade(0x2C7DBF, n(x, y, 0.05) + line(y, 2, 0.04)));               // vape accent (anodised)
        band(27, (x, y) -> shade(0x31261C, n(x, y, 0.06) + line(y, 5, 0.05)));               // leather strap
        band(28, (x, y) -> speck(0xE2D2AC, 0xC9B489, 0.18, x, y, 0.04));                    // raw hemp paper
        band(29, (x, y) -> shade(0xEDE3C8, n(x, y, 0.03) + line(x, 4, 0.06)));               // crutch cardboard
        band(30, (x, y) -> shade(0x6B3E1E, n(x, y, 0.08)));                                  // monkey fur
        band(31, (x, y) -> shade(0xF2C9A0, n(x, y, 0.03)));                                  // monkey face
        File out = new File(args.length > 0 ? args[0] : "props.png");
        ImageIO.write(IMG, "png", out);
        System.out.println("wrote " + out.getAbsolutePath());
        if (args.length > 1) smoke(new File(args[1]));
    }

    /**
     * Smoke puff, 8 frames of 32x32 side by side: a soft cloud that thins out and falls apart
     * from frame to frame. White; the game tints it.
     */
    static void smoke(File out) throws Exception {
        int F = 32;
        BufferedImage img = new BufferedImage(F * 8, F, BufferedImage.TYPE_INT_ARGB);
        Random r = new Random(77);
        // Smooth cloud noise: a few octaves of interpolated lattice noise.
        double[][] lat = new double[17][17];
        for (double[] row : lat) for (int i = 0; i < row.length; i++) row[i] = r.nextDouble();
        double[][] lump = {{0.5, 0.5, 0.34}, {0.36, 0.42, 0.22}, {0.64, 0.4, 0.24}, {0.48, 0.64, 0.22}, {0.6, 0.62, 0.18}};
        for (int f = 0; f < 8; f++) {
            double t = f / 7.0;
            for (int y = 0; y < F; y++)
                for (int x = 0; x < F; x++) {
                    double u = (x + 0.5) / F, v = (y + 0.5) / F;
                    double body = 0;
                    for (double[] l : lump) {
                        double dx = (u - l[0]) / (l[2] * (1 + 0.35 * t)), dy = (v - l[1]) / (l[2] * (1 + 0.35 * t));
                        body = Math.max(body, 1 - (dx * dx + dy * dy));
                    }
                    body = Math.max(0, body);
                    double nz = fbm(lat, u * 3 + f * 0.37, v * 3 + f * 0.21);
                    // Later frames: the cloud breaks up where the noise is low.
                    double a = body * Math.max(0, Math.min(1, (nz - 0.18 - 0.42 * t) * 3.2));
                    a = Math.pow(a, 0.8) * (1 - 0.25 * t);
                    int al = (int) Math.round(Math.max(0, Math.min(1, a)) * 255);
                    int shade = 235 + (int) (nz * 20);
                    img.setRGB(f * F + x, y, al << 24 | clamp(shade) << 16 | clamp(shade) << 8 | clamp(shade + 4));
                }
        }
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out.getAbsolutePath());
    }

    static double fbm(double[][] lat, double x, double y) {
        double s = 0, amp = 0.55, k = 1;
        for (int o = 0; o < 3; o++) {
            s += amp * lattice(lat, x * k, y * k);
            amp *= 0.5;
            k *= 2;
        }
        return s / 0.9625;
    }

    static double lattice(double[][] lat, double x, double y) {
        int n = lat.length - 1;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = lat[Math.floorMod(y0, n)][Math.floorMod(x0, n)], b = lat[Math.floorMod(y0, n)][Math.floorMod(x0 + 1, n)];
        double c = lat[Math.floorMod(y0 + 1, n)][Math.floorMod(x0, n)], d = lat[Math.floorMod(y0 + 1, n)][Math.floorMod(x0 + 1, n)];
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
    }

    static void band(int i, Px p) {
        for (int y = 0; y < BAND; y++)
            for (int x = 0; x < W; x++) IMG.setRGB(x, i * BAND + y, p.at(x, y));
    }

    // ---- little pattern helpers -----------------------------------------------------------------

    static final double[] NOISE = new double[W * BAND];

    static {
        for (int i = 0; i < NOISE.length; i++) NOISE[i] = R.nextDouble() * 2 - 1;
    }

    /** Value noise, a little smoothed so it reads as texture, not static. */
    static double n(int x, int y, double amount) {
        double a = NOISE[(y % BAND) * W + x % W], b = NOISE[(y % BAND) * W + (x + 1) % W],
                c = NOISE[((y + 1) % BAND) * W + x % W];
        return (a * 0.6 + b * 0.2 + c * 0.2) * amount;
    }

    static double line(int y, int every, double amount) {
        return (y % every == 0) ? -amount : 0;
    }

    /** Wood: wavy stripes running along u. */
    static double grain(int x, int y, double amount) {
        double v = Math.sin((y + Math.sin(x * 0.11) * 3.0) * 0.9) * 0.5 + 0.5;
        return (v - 0.5) * amount + n(x, y, 0.05);
    }

    /** Tobacco leaf veins: thin diagonal lines. */
    static double vein(int x, int y) {
        int d = (x * 2 + y * 3) % 23;
        return d == 0 ? 1 : (d == 1 ? 0.5 : 0);
    }

    static int speck(int base, int dot, double chance, int x, int y, double noise) {
        return NOISE[(y * 7 + x * 13) % NOISE.length] > 1 - chance * 2 ? opaque(dot) : shade(base, n(x, y, noise));
    }

    static int shade(int rgb, double d) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        double k = 1 + d;
        return opaque(clamp(r * k) << 16 | clamp(g * k) << 8 | clamp(b * k));
    }

    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return opaque(r << 16 | g << 8 | bl);
    }

    static int alpha(int rgb, int a) {
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    static int opaque(int rgb) {
        return 0xFF000000 | rgb;
    }

    static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }
}
