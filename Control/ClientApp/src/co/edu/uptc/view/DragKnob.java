package co.edu.uptc.view;

import co.edu.uptc.model.util.SensorUtils;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Control circular (knob) que se manipula arrastrando verticalmente o con scroll.
 * Capa: Vista (componente de entrada)
 */
public class DragKnob extends JPanel {

    public interface Callback { void call(float v); }

    private final String label, unit;
    private final float  min, max;
    private final Color  colorLow, colorHigh;

    private float value;
    private float animValue;
    private long  tick = 0;

    private int   dragStartX;
    private float dragStartVal;
    private boolean dragging = false;

    /** Se invoca cuando el valor cambia por interacción del usuario. */
    public Callback onValueChange;

    public DragKnob(String label, String unit, float min, float max, float init,
                    Color colorLow, Color colorHigh) {
        this.label     = label;
        this.unit      = unit;
        this.min       = min;
        this.max       = max;
        this.value     = init;
        this.animValue = init;
        this.colorLow  = colorLow;
        this.colorHigh = colorHigh;

        setBackground(BG2);
        setBorder(BorderFactory.createLineBorder(BORDER, 1));
        setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragging     = true;
                dragStartX   = e.getX();
                dragStartVal = value;
                setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            }
            @Override public void mouseReleased(MouseEvent e) {
                dragging = false;
                setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseDragged(MouseEvent e) {
                int dx = dragStartX - e.getX();
                float sensitivity = (max - min) / 200f;
                float newVal = SensorUtils.clamp(dragStartVal - dx * sensitivity, min, max);
                setValue(newVal);
                if (onValueChange != null) onValueChange.call(value);
            }
        });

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
        tick++;
        animValue += (value - animValue) * 0.12f;

        int W = getWidth(), H = getHeight();
        int cx = W / 2, cy = H / 2 + 10;
        int R  = Math.min(W, H) / 2 - 22;

        // Etiqueta superior
        g2.setFont(new Font("Monospaced", Font.BOLD, 10));
        g2.setColor(MUTED);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(label, cx - fm.stringWidth(label) / 2, 18);

        // Color interpolado
        float pct = (animValue - min) / (max - min);
        Color col  = SensorUtils.interpolateColor(colorLow, colorHigh, pct);

        final int START_ANGLE = 220;
        final int TOTAL_SWEEP = 260;

        // Arco de fondo
        g2.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(25, 38, 70));
        g2.drawArc(cx - R, cy - R, R * 2, R * 2, START_ANGLE, -TOTAL_SWEEP);

        // Arco de valor
        int sweep = (int)(TOTAL_SWEEP * pct);
        g2.setColor(col);
        g2.drawArc(cx - R, cy - R, R * 2, R * 2, START_ANGLE, -sweep);

        // Halo al arrastrar
        if (dragging) {
            g2.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 30));
            g2.setStroke(new BasicStroke(16, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawArc(cx - R, cy - R, R * 2, R * 2, START_ANGLE, -sweep);
        }

        // Marcador del ángulo actual
        double angle = Math.toRadians(START_ANGLE - sweep);
        int mx1 = (int)(cx + Math.cos(angle) * (R - 10));
        int my1 = (int)(cy - Math.sin(angle) * (R - 10));
        int mx2 = (int)(cx + Math.cos(angle) * (R + 2));
        int my2 = (int)(cy - Math.sin(angle) * (R + 2));
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(mx1, my1, mx2, my2);

        // Círculo interior
        int innerR = R - 18;
        g2.setColor(BG3);
        g2.fillOval(cx - innerR, cy - innerR, innerR * 2, innerR * 2);
        g2.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 40));
        g2.fillOval(cx - innerR, cy - innerR, innerR * 2, innerR * 2);
        g2.setColor(BORDER);
        g2.setStroke(new BasicStroke(1));
        g2.drawOval(cx - innerR, cy - innerR, innerR * 2, innerR * 2);

        // Valor numérico
        String valStr = String.format("%.1f", animValue);
        g2.setFont(new Font("Monospaced", Font.BOLD, 20));
        fm = g2.getFontMetrics();
        g2.setColor(col);
        g2.drawString(valStr, cx - fm.stringWidth(valStr) / 2, cy + 7);

        // Unidad
        g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
        fm = g2.getFontMetrics();
        g2.setColor(MUTED);
        g2.drawString(unit, cx - fm.stringWidth(unit) / 2, cy + 22);

        // Etiquetas min/max
        g2.setFont(new Font("Monospaced", Font.PLAIN, 9));
        g2.setColor(new Color(50, 70, 120));
        double startRad = Math.toRadians(START_ANGLE);
        double endRad   = Math.toRadians(START_ANGLE - TOTAL_SWEEP);
        int minX = (int)(cx + Math.cos(startRad) * (R + 12));
        int minY = (int)(cy - Math.sin(startRad) * (R + 12));
        int maxX = (int)(cx + Math.cos(endRad)   * (R + 12));
        int maxY = (int)(cy - Math.sin(endRad)   * (R + 12));
        g2.drawString(String.valueOf((int) min), minX - 8, minY + 4);
        g2.drawString(String.valueOf((int) max), maxX - 4, maxY + 4);

        // Ícono de arrastre
        g2.setColor(new Color(50, 75, 130));
        g2.setFont(new Font("Monospaced", Font.PLAIN, 10));
        g2.drawString("↕", cx - 4, H - 6);
    }
}
