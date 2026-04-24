package co.weather.view;

import co.weather.model.ClientData;
import co.weather.model.Particle;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static co.weather.model.AppConfig.*;

/**
 * Panel de escena animada que muestra clima dinámico con partículas.
 * Capa: Vista (componente de animación)
 */
public class WeatherScene extends JPanel {

    private final ClientData      data;
    private final List<Particle>  particles = new ArrayList<>();
    private final Random          rnd       = new Random();

    /** Tick de animación compartido con la tarjeta padre. */
    private long animTick = 0;
    /** Alpha de fade-in compartido con la tarjeta padre. */
    private float alpha   = 0f;

    public WeatherScene(ClientData data) {
        this.data = data;
        setOpaque(false);
    }

    public void setAnimTick(long tick)  { this.animTick = tick; }
    public void setAlpha(float alpha)   { this.alpha = alpha; }

    /** Actualiza y hace crecer las partículas según la climatología actual. */
    public void spawnAndUpdate() {
        int W = getWidth(), H = getHeight();
        if (W == 0 || Float.isNaN(data.hum)) return;

        if (data.hum > 80 && particles.size() < 80)
            particles.add(new Particle(rnd.nextInt(W), -8,
                    (rnd.nextFloat() - 0.5f) * 1.5f, 6 + rnd.nextFloat() * 3, "rain"));
        else if (data.hum > 55 && particles.size() < 40)
            particles.add(new Particle(rnd.nextInt(W), -8,
                    (rnd.nextFloat() - 0.5f), 3.5f + rnd.nextFloat() * 2, "drizzle"));

        if (data.temp < 10 && particles.size() < 50)
            particles.add(new Particle(rnd.nextInt(W), -8,
                    (rnd.nextFloat() - 0.5f), 1.2f + rnd.nextFloat() * 1.2f, "snow"));

        if (data.temp > 32 && particles.size() < 12 && rnd.nextInt(4) == 0)
            particles.add(new Particle(W / 2 + rnd.nextInt(80) - 40,
                    H / 2 + rnd.nextInt(60) - 30,
                    (rnd.nextFloat() - 0.5f) * 2.5f,
                    (rnd.nextFloat() - 0.5f) * 2.5f, "spark"));

        particles.removeIf(p -> {
            p.x += p.vx; p.y += p.vy; p.life--;
            return p.y > H + 10 || p.life <= 0;
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int W = getWidth(), H = getHeight();

        drawSceneBg(g2, W, H);

        // Partículas
        for (Particle p : new ArrayList<>(particles)) {
            float a = Math.min(1f, p.life / 30f);
            switch (p.type) {
                case "rain": case "drizzle":
                    g2.setColor(new Color(140, 190, 255, (int)(140 * a)));
                    g2.setStroke(new BasicStroke(p.type.equals("rain") ? 1.2f : 0.8f));
                    g2.drawLine((int)p.x, (int)p.y, (int)(p.x + p.vx * 4), (int)(p.y + p.vy * 4));
                    break;
                case "snow":
                    g2.setColor(new Color(220, 238, 255, (int)(200 * a)));
                    g2.fillOval((int)p.x - 2, (int)p.y - 2, 4, 4);
                    break;
                case "spark":
                    int sl = (int)(10 * a);
                    g2.setColor(new Color(255, 210, 70, (int)(220 * a)));
                    g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int px = (int)p.x, py = (int)p.y;
                    g2.drawLine(px - sl, py, px + sl, py);
                    g2.drawLine(px, py - sl, px, py + sl);
                    g2.drawLine(px - sl / 2, py - sl / 2, px + sl / 2, py + sl / 2);
                    g2.drawLine(px + sl / 2, py - sl / 2, px - sl / 2, py + sl / 2);
                    break;
            }
        }

        drawWeatherIcon(g2, W, H);

        // Temperatura grande en la escena
        if (!Float.isNaN(data.temp)) {
            String ts = String.format("%.1f°", data.temp);
            g2.setFont(new Font("Monospaced", Font.BOLD, 46));
            FontMetrics fm = g2.getFontMetrics();
            int tx = W / 2 - fm.stringWidth(ts) / 2;
            int ty = H - 36;
            g2.setColor(new Color(0, 0, 0, 70));
            g2.drawString(ts, tx + 2, ty + 2);
            g2.setColor(data.tempColor());
            g2.drawString(ts, tx, ty);

            if (!Float.isNaN(data.hum)) {
                String hs = String.format("%.0f%% HR", data.hum);
                g2.setFont(new Font("Monospaced", Font.PLAIN, 14));
                fm = g2.getFontMetrics();
                g2.setColor(new Color(140, 195, 255, 200));
                g2.drawString(hs, W / 2 - fm.stringWidth(hs) / 2, H - 14);
            }
        }

        // Fade-in overlay
        if (alpha < 1f) {
            g2.setColor(new Color(C_BG3.getRed(), C_BG3.getGreen(), C_BG3.getBlue(),
                    (int)(255 * (1 - alpha))));
            g2.fillRect(0, 0, W, H);
        }
    }

    /* ── Fondo degradado ────────────────────────────────── */
    private void drawSceneBg(Graphics2D g2, int W, int H) {
        if (!data.online) {
            g2.setColor(new Color(12, 18, 38));
            g2.fillRect(0, 0, W, H);
            return;
        }
        Color top, bot;
        if (Float.isNaN(data.temp)) { top = new Color(14,22,50);  bot = new Color(10,16,38); }
        else if (data.temp < 5)     { top = new Color(8,20,70);   bot = new Color(14,40,100); }
        else if (data.temp < 15)    { top = new Color(10,30,80);  bot = new Color(18,55,110); }
        else if (data.temp < 25)    { top = new Color(12,40,90);  bot = new Color(22,70,130); }
        else if (data.temp < 32)    { top = new Color(50,30,15);  bot = new Color(130,80,20); }
        else                        { top = new Color(100,15,8);  bot = new Color(200,50,15); }

        g2.setPaint(new GradientPaint(0, 0, top, 0, H, bot));
        g2.fillRect(0, 0, W, H);
        g2.setPaint(null);
    }

    /* ── Ícono meteorológico ────────────────────────────── */
    private void drawWeatherIcon(Graphics2D g2, int W, int H) {
        if (!data.online || Float.isNaN(data.temp)) {
            g2.setColor(new Color(50, 70, 110, 120));
            g2.setFont(new Font("Monospaced", Font.PLAIN, 32));
            g2.drawString("✕", W / 2 - 12, H / 2 + 10);
            return;
        }
        int   cx    = W / 2, cy = H / 2 - 20;
        float pulse = (float)(Math.sin(animTick * 0.06) * 0.1 + 1.0);

        if (data.temp >= 32) {
            drawSun(g2, cx, cy, (int)(38 * pulse));
        } else if (data.hum > 70) {
            drawCloud(g2, cx, cy, 46, data.hum > 85);
        } else if (data.hum > 50) {
            drawSun(g2, cx - 18, cy - 6, 24);
            drawCloud(g2, cx + 14, cy + 4, 34, false);
        } else {
            drawSun(g2, cx, cy, (int)(36 * pulse));
        }
        if (data.temp < 10) drawSnowflake(g2, cx, cy + 60);
    }

    private void drawSun(Graphics2D g2, int cx, int cy, int r) {
        for (int i = 3; i > 0; i--) {
            g2.setColor(new Color(255, 180, 0, 10 * i));
            g2.fillOval(cx - r - i * 9, cy - r - i * 9, (r + i * 9) * 2, (r + i * 9) * 2);
        }
        g2.setColor(new Color(255, 210, 60, 200));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45 + animTick * 0.35);
            g2.drawLine((int)(cx + Math.cos(a) * (r + 3)),  (int)(cy + Math.sin(a) * (r + 3)),
                        (int)(cx + Math.cos(a) * (r + 14)), (int)(cy + Math.sin(a) * (r + 14)));
        }
        g2.setColor(new Color(255, 210, 60, 240));
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(new Color(255, 240, 120, 160));
        g2.fillOval(cx - r + 5, cy - r + 5, r - 8, r - 8);
    }

    private void drawCloud(Graphics2D g2, int cx, int cy, int s, boolean rain) {
        Color cc = new Color(195, 215, 238, 210);
        g2.setColor(cc);
        g2.fillOval(cx - s,       cy - s / 2,    s * 2,          s);
        g2.fillOval(cx - s / 3,   cy - s * 3 / 4,(int)(s * 1.3), (int)(s * .95));
        g2.fillOval(cx + s / 4,   cy - s / 2,    (int)(s * 1.3), s);
        if (rain) {
            g2.setColor(new Color(130, 185, 255, 190));
            g2.setStroke(new BasicStroke(1.4f));
            int off = (int)(animTick * 3) % 18;
            for (int i = 0; i < 5; i++) {
                int dx = cx - s / 2 + i * (s / 3);
                g2.drawLine(dx, cy + s / 3 + off, dx - 2, cy + s / 3 + off + 10);
            }
        }
    }

    private void drawSnowflake(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(200, 228, 255, 190));
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int    r   = 16;
        double rot = Math.toRadians(animTick * 0.6);
        for (int i = 0; i < 6; i++) {
            double a = rot + Math.toRadians(i * 60);
            g2.drawLine(cx, cy, (int)(cx + Math.cos(a) * r), (int)(cy + Math.sin(a) * r));
            double a2 = a + Math.toRadians(30);
            int mx = (int)(cx + Math.cos(a) * r * 0.55);
            int my = (int)(cy + Math.sin(a) * r * 0.55);
            g2.drawLine(mx, my, (int)(mx + Math.cos(a2) * 5), (int)(my + Math.sin(a2) * 5));
            g2.drawLine(mx, my,
                    (int)(mx + Math.cos(a2 - Math.toRadians(60)) * 5),
                    (int)(my + Math.sin(a2 - Math.toRadians(60)) * 5));
        }
        g2.fillOval(cx - 3, cy - 3, 6, 6);
    }
}
