package co.edu.uptc.view;

import co.edu.uptc.model.util.SensorUtils;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Slider vertical arrastrable con estilo oscuro.
 * Capa: Vista (componente de entrada)
 */
public class VSlider extends JPanel {

    public interface Callback { void call(float v); }

    private final String label;
    private final float  min, max;
    private final Color  color;

    private float   value;
    private float   animValue;
    private boolean dragging = false;

    /** Se invoca cuando el usuario arrastra el slider. */
    public Callback onValueChange;

    public VSlider(String label, float min, float max, float init, Color color) {
        this.label     = label;
        this.min       = min;
        this.max       = max;
        this.value     = init;
        this.animValue = init;
        this.color     = color;

        setBackground(BG2);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(2, 0, 2, 0)));
        setCursor(Cursor.getPredefinedCursor(Cursor.S_RESIZE_CURSOR));

        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { dragging = true;  update(e); }
            @Override public void mouseReleased(MouseEvent e) { dragging = false; }
            @Override public void mouseDragged(MouseEvent e)  { update(e); }

            void update(MouseEvent e) {
                int trackH = getHeight() - 40;
                int y      = Math.max(0, Math.min(trackH, e.getY() - 20));
                float pct  = 1f - y / (float) trackH;
                float newVal = SensorUtils.clamp(min + pct * (max - min), min, max);
                setValue(newVal);
                if (onValueChange != null) onValueChange.call(value);
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);

        addMouseWheelListener(e -> {
            float delta = (max - min) * 0.01f * (float)(-e.getPreciseWheelRotation());
            setValue(SensorUtils.clamp(value + delta, min, max));
            if (onValueChange != null) onValueChange.call(value);
        });
    }

    public void setValue(float v) {
        value = SensorUtils.clamp(v, min, max);
    }

    public float getValue() { return value; }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        animValue += (value - animValue) * 0.15f;

        int W = getWidth(), H = getHeight();
        int cx       = W / 2;
        int trackTop = 24, trackBot = H - 16;
        int trackH   = trackBot - trackTop;
        int trackW   = 10;
        float pct  = (animValue - min) / (max - min);
        int fillY  = (int)(trackBot - trackH * pct);

        // Etiqueta
        g2.setFont(new Font("Monospaced", Font.BOLD, 9));
        g2.setColor(MUTED);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(label, cx - fm.stringWidth(label) / 2, 14);

        // Track fondo
        g2.setColor(new Color(20, 32, 62));
        g2.fillRoundRect(cx - trackW / 2, trackTop, trackW, trackH, 5, 5);

        // Track relleno
        g2.setColor(color);
        g2.fillRoundRect(cx - trackW / 2, fillY, trackW, trackBot - fillY, 5, 5);

        // Thumb
        int thumbR = 9;
        if (dragging) {
            g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 40));
            g2.fillOval(cx - thumbR - 4, fillY - thumbR - 4,
                    (thumbR + 4) * 2, (thumbR + 4) * 2);
        }
        g2.setColor(BG3);
        g2.fillOval(cx - thumbR, fillY - thumbR, thumbR * 2, thumbR * 2);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(2));
        g2.drawOval(cx - thumbR, fillY - thumbR, thumbR * 2, thumbR * 2);

        // Valor debajo
        g2.setFont(new Font("Monospaced", Font.BOLD, 9));
        g2.setColor(color);
        String vs = String.format("%.0f", animValue);
        g2.drawString(vs, cx - fm.stringWidth(vs) / 2, trackBot + 12);
    }
}
