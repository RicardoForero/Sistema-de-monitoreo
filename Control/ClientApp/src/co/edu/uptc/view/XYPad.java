package co.edu.uptc.view;

import co.edu.uptc.model.util.SensorUtils;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Panel XY interactivo: el eje X controla temperatura, el eje Y controla humedad.
 * Capa: Vista (componente de entrada)
 */
public class XYPad extends JPanel {

    public interface Callback { void call(float temp, float hum); }

    private float cursorX = 0.5f; // normalizado 0..1
    private float cursorY = 0.5f;
    private float animX   = 0.5f;
    private float animY   = 0.5f;
    private boolean dragging = false;
    private long tick = 0;

    /** Se invoca cuando el usuario mueve el cursor en el pad. */
    public Callback onMove;

    public XYPad(float initialTemp, float initialHum) {
        cursorX = (initialTemp - (-10)) / 60f;
        cursorY = 1f - initialHum / 100f;

        setBackground(BG2);
        setBorder(BorderFactory.createLineBorder(BORDER, 1));
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { dragging = true;  update(e); }
            @Override public void mouseReleased(MouseEvent e) { dragging = false; }
            @Override public void mouseDragged(MouseEvent e)  { update(e); }

            void update(MouseEvent e) {
                int pad = 20;
                int W   = getWidth()  - pad * 2;
                int H   = getHeight() - pad * 2;
                cursorX = SensorUtils.clamp01((e.getX() - pad) / (float) W);
                cursorY = SensorUtils.clamp01((e.getY() - pad) / (float) H);
                float t = SensorUtils.clamp(-10 + cursorX * 60f, -10, 50);
                float h = SensorUtils.clamp(100 - cursorY * 100f, 0, 100);
                if (onMove != null) onMove.call(t, h);
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    /** Actualiza la posición del cursor sin disparar el callback. */
    public void setValues(float t, float h) {
        cursorX = (t - (-10)) / 60f;
        cursorY = 1f - h / 100f;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        tick++;
        animX += (cursorX - animX) * 0.15f;
        animY += (cursorY - animY) * 0.15f;

        int W = getWidth(), H = getHeight();
        int pad = 20;
        int iW  = W - pad * 2, iH = H - pad * 2;

        // Fondo: gradiente de temperatura (horizontal)
        for (int x = 0; x < iW; x++) {
            float px  = x / (float) iW;
            Color col = SensorUtils.interpolateColor(COLD, HOT, px);
            g2.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 40));
            g2.fillRect(pad + x, pad, 1, iH);
        }
        // Gradiente de humedad (vertical)
        for (int y = 0; y < iH; y++) {
            float py = y / (float) iH;
            g2.setColor(new Color(HUMID.getRed(), HUMID.getGreen(), HUMID.getBlue(),
                    (int)(40 * (1 - py))));
            g2.fillRect(pad, pad + y, iW, 1);
        }

        // Grid suave
        g2.setColor(new Color(40, 60, 110, 40));
        g2.setStroke(new BasicStroke(0.5f, BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 1f, new float[]{4, 6}, 0));
        for (int i = 1; i < 4; i++) {
            int gx = pad + iW * i / 4;
            int gy = pad + iH * i / 4;
            g2.drawLine(gx, pad, gx, pad + iH);
            g2.drawLine(pad, gy, pad + iW, gy);
        }

        // Crosshair animado
        int px = pad + (int)(animX * iW);
        int py = pad + (int)(animY * iH);
        Color crossCol = SensorUtils.interpolateColor(COLD, HOT, animX);

        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 1f, new float[]{3, 4}, 0));
        g2.setColor(new Color(crossCol.getRed(), crossCol.getGreen(), crossCol.getBlue(), 140));
        g2.drawLine(pad, py, pad + iW, py);
        g2.drawLine(px, pad, px, pad + iH);

        // Halo del cursor
        int haloR = dragging ? 22 : 16;
        g2.setColor(new Color(crossCol.getRed(), crossCol.getGreen(), crossCol.getBlue(), 25));
        g2.setStroke(new BasicStroke(1));
        g2.fillOval(px - haloR, py - haloR, haloR * 2, haloR * 2);

        // Cursor principal
        int cr = 7;
        g2.setColor(BG0);
        g2.fillOval(px - cr, py - cr, cr * 2, cr * 2);
        g2.setColor(crossCol);
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawOval(px - cr, py - cr, cr * 2, cr * 2);
        g2.fillOval(px - 3, py - 3, 6, 6);

        // Etiquetas de ejes
        g2.setFont(new Font("Monospaced", Font.PLAIN, 9));
        g2.setColor(MUTED);
        g2.drawString("← FRÍO     TEMPERATURA     CALIENTE →", pad, H - 5);
        g2.drawString("↑ HÚMEDO", 1, pad + 10);
        g2.drawString("↓ SECO",   1, pad + iH - 2);

        // Etiquetas de esquinas
        g2.setFont(new Font("Monospaced", Font.PLAIN, 8));
        g2.setColor(new Color(40, 65, 100));
        g2.drawString("-10°", pad + 2,      pad + 12);
        g2.drawString("50°",  pad + iW - 18, pad + 12);
        g2.drawString("100%", pad + 2,      pad + 20);
        g2.drawString("0%",   pad + 2,      pad + iH - 2);

        // Tooltip de valores actuales
        float t = -10 + animX * 60f;
        float h = 100 - animY * 100f;
        String info = String.format("T=%.1f°  H=%.0f%%", t, h);
        g2.setFont(new Font("Monospaced", Font.BOLD, 11));
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(new Color(0, 0, 0, 120));
        g2.fillRoundRect(px + 10, py - 20, fm.stringWidth(info) + 10, 18, 4, 4);
        g2.setColor(crossCol);
        g2.drawString(info, px + 15, py - 6);
    }
}
