package com.sajipandalam.worldtimeboard;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/** Draws the board on a computer with the app's own layout code. Also checks that no word is cut or runs into another. */
public class Preview {
    static Font regular, bold;
    static final int PX = 3;
    static boolean twelve;
    static float wider = 1; // a phone's own font can be wider than Roboto

    static class Awt implements Board.Pen {
        final Graphics2D g; Shape old;
        Awt(Graphics2D g) { this.g = g; }
        void fill(int c, Shape s) { g.setColor(new Color(c, true)); g.fill(s); }
        public void rect(int c, float l, float t, float r, float b) { fill(c, new Rectangle2D.Float(l, t, r - l, b - t)); }
        public void circle(int c, float x, float y, float r) { fill(c, new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
        public void oval(int c, float l, float t, float r, float b) { fill(c, new Ellipse2D.Float(l, t, r - l, b - t)); }
        public void roundRect(int c, float l, float t, float r, float b, float q) { fill(c, new RoundRectangle2D.Float(l, t, r - l, b - t, 2 * q, 2 * q)); }
        public void line(int c, float a, float b, float x, float y, float w) { g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setColor(new Color(c, true)); g.draw(new Line2D.Float(a, b, x, y)); }
        public void polygon(int c, float[] p) { Path2D q = new Path2D.Float(); q.moveTo(p[0], p[1]); for (int i = 2; i < p.length; i += 2) q.lineTo(p[i], p[i + 1]); q.closePath(); fill(c, q); }
        public void clip(float l, float t, float r, float b) { old = g.getClip(); g.clip(new Rectangle2D.Float(l, t, r - l, b - t)); }
        public void unclip() { g.setClip(old); }
        static final java.util.Map<String, BufferedImage> PICS = new java.util.HashMap<>();
        public void picture(String name, float alpha, float l, float t, float r, float b, float left, float top, float size, float fade) {
            if (fade > 0) {
                // Into a layer of its own, faded in from the left, then onto the board.
                int pw = Math.max(1, Math.round((r - l) * PX)), ph = Math.max(1, Math.round((b - t) * PX));
                BufferedImage layer = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
                Graphics2D lg = layer.createGraphics(); lg.scale(PX, PX); lg.translate(-l, -t);
                new Awt(lg).picture(name, 1, l, t, r, b, left, top, size, 0);
                lg.setTransform(new AffineTransform());
                lg.setComposite(AlphaComposite.DstIn);
                lg.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 0), fade * PX, 0, Color.BLACK)); lg.fillRect(0, 0, pw, ph); lg.dispose();
                Composite c = g.getComposite(); g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                AffineTransform at = g.getTransform(); g.translate(l, t); g.scale(1.0 / PX, 1.0 / PX); g.drawImage(layer, 0, 0, null); g.setTransform(at); g.setComposite(c);
                return;
            }
            BufferedImage im = PICS.computeIfAbsent(name, k -> { try { return javax.imageio.ImageIO.read(new File("res/drawable-nodpi/scene_" + k + ".jpg")); } catch (Exception e) { throw new RuntimeException(e); } });
            int sh = im.getHeight(), sw = im.getWidth();
            float dpp = (b - t) / (size * sh);
            int sl = Math.round(left * sw), sr = Math.min(sw, sl + Math.round((r - l) / dpp)), st = Math.round(top * sh), sb = Math.min(sh, Math.round((top + size) * sh));
            Composite c = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            AffineTransform at = g.getTransform();
            if (st < 0) {
                float under = t + -st * dpp;
                g.translate(l, t); g.scale(dpp, (under - t)); g.drawImage(im, 0, 0, sr - sl, 1, sl, 0, sr, 1, null); g.setTransform(at);
                st = 0; t = under;
            }
            g.translate(l, t); g.scale(dpp, dpp); g.drawImage(im, 0, 0, sr - sl, sb - st, sl, st, sr, sb, null);
            g.setTransform(at); g.setComposite(c);
        }
        public void shade(int c, float l, float t, float r, float b, boolean down) {
            g.setPaint(new GradientPaint(l, t, new Color(c, true), down ? l : r, down ? b : t, new Color(c & 0xFFFFFF, true)));
            g.fill(new Rectangle2D.Float(l, t, r - l, b - t));
        }
        public void glow(float w, float h) {
            g.setColor(new Color(0x6096DCFF, true)); g.setStroke(new BasicStroke(4));
            g.draw(new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 44, 44));
            g.setColor(new Color(0xE6E6F8FF, true)); g.setStroke(new BasicStroke(1.2f));
            g.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3, h - 3, 45, 45));
        }
    }
    static final Board.Ruler RULER = new Board.Ruler() {
        final java.awt.font.FontRenderContext f = new java.awt.font.FontRenderContext(null, true, true);
        public float width(String s, float z, boolean b) { s = plain(s); return (float) (b ? bold : regular).deriveFont(z).getStringBounds(s, f).getWidth() * wider; }
        public float ascent(float z, boolean b) { return z * 0.9277f; }
        public float lineHeight(float z, boolean b) { return z * 1.1719f; }
    };

    static String plain(String s) { return s.replaceAll("[\\x{1F1E6}-\\x{1F1FF}]{2}", "MM").replace("\uD83C\uDF21", "M"); }
    static int bad = 0;
    static BufferedImage draw(float w, float h, float fs, long now, City[] cs, boolean dark, float radius) {
        Board b = new Board(w, h, fs, now, cs, dark, false, twelve, RULER);
        BufferedImage im = new BufferedImage(Math.round(w * PX), Math.round(h * PX), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(PX, PX);
        if (radius > 0) g.clip(new RoundRectangle2D.Float(0, 0, w, h, radius * 2, radius * 2));
        b.draw(new Awt(g));
        java.util.List<Rectangle2D.Float> boxes = new ArrayList<>();
        for (Board.Label l : b.labels) {
            Rectangle2D.Float r = new Rectangle2D.Float(l.x, l.top + l.size * 0.2f, RULER.width(l.text, l.size, l.bold) + (l.half == null ? 0 : RULER.width(" " + l.half, l.halfSize, l.bold)), l.size * 0.75f);
            String at = w + "x" + h + " fs" + fs + " '" + l.text + "'";
            if (r.x < 8 || r.x + r.width > w - 4 || r.y < 3 || r.y + r.height > h - 3) { bad++; System.out.println("OUT " + at); }
            for (Rectangle2D.Float o : boxes) if (o.intersects(r)) { bad++; System.out.println("HIT " + at); }
            boxes.add(r);
            g.setFont((l.bold ? bold : regular).deriveFont(l.size)); g.setColor(new Color(l.color, true));
            g.drawString(plain(l.text).replace("MM", "\u25AE\u25AE").replace("M ", "| "), l.x, l.top + RULER.ascent(l.size, l.bold));
            if (l.half != null) { g.setFont(bold.deriveFont(l.halfSize)); g.setColor(new Color(l.halfColor, true)); g.drawString(" " + l.half, l.x + RULER.width(l.text, l.size, l.bold), l.top + RULER.ascent(l.size, l.bold)); }
        }
        g.dispose();
        return im;
    }
    static City city(String n, String z, double la, double lo, long now, double t, int code) {
        City c = new City(n, "", z, la, lo); c.from = now / Sky.HOUR * Sky.HOUR - Sky.HOUR; c.temps = new double[38]; c.codes = new int[38];
        Arrays.fill(c.temps, t); Arrays.fill(c.codes, code); return c;
    }

    public static void main(String[] a) throws Exception {
        regular = Font.createFont(Font.TRUETYPE_FONT, new File(a[0])); bold = Font.createFont(Font.TRUETYPE_FONT, new File(a[1]));
        Locale.setDefault(Locale.ENGLISH);
        File out = new File(a[2]);
        long now = 1797521100000L; // Thu 17 Dec 2026, 19:25 in Dubai
        City[] mine = {city("Dubai", "Asia/Dubai", 25.2, 55.27, now, 23, 0).in("AE"), city("Kochi", "Asia/Kolkata", 9.93, 76.27, now, 27, 2).in("IN"), city("New York", "America/New_York", 40.71, -74.01, now, 4, 61).in("US")};
        for (City c : mine) System.out.println(c.name + " " + Board.format("yyyy-MM-dd HH:mm", now, c.zone) + " next flip " + Board.format("HH:mm", Sky.nextFlip(now, c), c.zone) + " then " + Board.format("HH:mm", Sky.nextFlip(Sky.nextFlip(now, c) + 1000, c), c.zone));
        float[][] sizes = {{374, 204}, {374, 419}, {179, 204}, {179, 419}, {374, 110}, {130, 170}, {250, 160}, {700, 420}};
        BufferedImage sheet = new BufferedImage(3000, 3500, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics(); g.setColor(new Color(0xE4E7EC)); g.fillRect(0, 0, 3000, 3500);
        int x = 40, y = 40, row = 0;
        for (int k = 0; k < 7; k++) {
            BufferedImage im = draw(sizes[k][0], sizes[k][1], 1, now + (k % 2) * 4 * Sky.HOUR, mine, k == 3, 24);
            if (x + im.getWidth() > 2960) { x = 40; y += row + 40; row = 0; }
            g.drawImage(im, x, y, null); x += im.getWidth() + 40; row = Math.max(row, im.getHeight());
        }
        javax.imageio.ImageIO.write(sheet, "png", new File(out, "sheet.png"));
        twelve = true;
        javax.imageio.ImageIO.write(draw(170, 180, 1, now, mine, false, 24), "png", new File(out, "preview_small.png"));
        javax.imageio.ImageIO.write(draw(350, 130, 1, now, mine, false, 24), "png", new File(out, "preview_medium.png"));
        javax.imageio.ImageIO.write(draw(350, 300, 1, now, mine, false, 24), "png", new File(out, "preview_large.png"));
        twelve = false;
        // Every size, hour, weather and long name: nothing may be cut.
        City[] hard = {city("San Francisco", "America/Los_Angeles", 37.77, -122.42, now, -12, 95), city("Thiruvananthapuram", "Asia/Kolkata", 8.5, 76.9, now, 33, 51), city("Troms\u00f8", "Europe/Oslo", 69.65, 18.96, now, -21, 75)};
        City[] none = {new City("Dubai", "", "Asia/Dubai", 25.2, 55.27), new City("Kochi", "", "Asia/Kolkata", 9.93, 76.27), new City("New York", "", "America/New_York", 40.71, -74.01)};
        int count = 0;
        City[] four = {mine[0], hard[1], mine[1], mine[2]}, two = {mine[0], hard[0]}, one = {mine[2]};
        for (int m = 0; m < 2; m++) for (float k : new float[] {1, 1.12f}) for (City[] cs : new City[][] {mine, hard, none, four, two, one}) for (float fs : new float[] {1, 1.3f}) for (float w = 130; w <= 720; w += 45) for (float h = 100; h <= 720; h += 44) {
            if (w < 200 && h < 160 && cs.length < 4 && cs.length > 1) continue;
            wider = k; twelve = m == 1;
            draw(w, h, fs, now + (count++ % 24) * Sky.HOUR, cs, count % 2 == 0, 0);
        }
        System.out.println(count + " pictures checked, " + bad + " faults");
        wider = 1; twelve = false;
        City[] new4 = {mine[0], city("Pandalam", "Asia/Kolkata", 9.24, 76.67, now, 27, 3), mine[1], mine[2]};
        sheet = new BufferedImage(1170, 3092, BufferedImage.TYPE_INT_RGB); g = sheet.createGraphics(); g.setColor(new Color(0xE4E7EC)); g.fillRect(0, 0, 1170, 3092);
        City[] new3 = mine; twelve = true;
        g.drawImage(draw(364, 284, 1, now, new3, false, 24), 39, 40, null);
        g.drawImage(draw(328, 400, 1, now + 125 * Sky.MINUTE, new3, false, 24), 93, 932, null);
        g.drawImage(draw(364, 110, 1, now, new3, false, 24), 39, 2172, null);
        g.drawImage(draw(170, 170, 1, now, new3, false, 24), 39, 2542, null);
        g.drawImage(draw(170, 170, 1, now + 12 * Sky.HOUR, new3, true, 24), 621, 2542, null);
        twelve = false;
        javax.imageio.ImageIO.write(sheet, "png", new File(out, "four.png"));
        BufferedImage s2 = new BufferedImage(2400, 1400, BufferedImage.TYPE_INT_RGB); g = s2.createGraphics();
        x = 20; for (float[] s : new float[][] {{374, 419}, {179, 419}, {179, 204}}) { BufferedImage im = draw(s[0], s[1], 1, now + 8 * Sky.HOUR, hard, true, 24); g.drawImage(im, x, 20, null); x += im.getWidth() + 30; }
        javax.imageio.ImageIO.write(s2, "png", new File(out, "hard.png"));
    }
}
