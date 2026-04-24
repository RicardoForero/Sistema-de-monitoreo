package co.weather.view;

import co.weather.model.ClientData;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static co.weather.model.AppConfig.*;

/**
 * Tarjeta visual que representa a un cliente ESP32 conectado.
 * Capa: Vista
 */
public class ClientCard extends JPanel {

    public final ClientData data;

    private long  animTick = 0;
    private float alpha    = 0f;

    // Sub-vistas
    private WeatherScene scene;
    private MiniGauge    tempGauge, humGauge;
    private MiniGraph    graph;

    // Labels de texto
    private JLabel nameLbl, condLbl, ipLbl, uptimeLbl, rssiLbl, msgCountLbl;
    private JButton deleteBtn;

    /** Callback invocado cuando el usuario pulsa "Eliminar". */
    private Runnable onDelete;

    public ClientCard(ClientData data) {
        this.data = data;
        setPreferredSize(new Dimension(340, 480));
        setBackground(C_BG3);
        setBorder(BorderFactory.createLineBorder(C_BORDER, 1));
        setLayout(new BorderLayout(0, 0));
        buildCard();
    }

    public void setOnDelete(Runnable onDelete) {
        this.onDelete = onDelete;
    }

    /* ── Construcción interna de la tarjeta ─────────────── */
    private void buildCard() {

        // Escena animada
        scene = new WeatherScene(data);
        scene.setPreferredSize(new Dimension(340, 220));

        // Header de info
        JPanel info = new JPanel(new BorderLayout(8, 0));
        info.setBackground(C_BG2);
        info.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, C_BORDER),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));

        nameLbl = new JLabel(data.name);
        nameLbl.setFont(new Font("Monospaced", Font.BOLD, 13));
        nameLbl.setForeground(C_TEXT);

        condLbl = new JLabel("Conectando…");
        condLbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
        condLbl.setForeground(C_MUTED);

        JPanel nameGroup = new JPanel(new BorderLayout(0, 2));
        nameGroup.setBackground(C_BG2);
        nameGroup.add(nameLbl, BorderLayout.NORTH);
        nameGroup.add(condLbl, BorderLayout.SOUTH);

        OnlineDot dot = new OnlineDot();
        dot.setPreferredSize(new Dimension(10, 10));

        ipLbl = new JLabel(data.ip);
        ipLbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
        ipLbl.setForeground(C_MUTED);

        JPanel right = new JPanel(new BorderLayout(0, 2));
        right.setBackground(C_BG2);
        right.add(ipLbl, BorderLayout.NORTH);

        rssiLbl = new JLabel("— dBm");
        rssiLbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
        rssiLbl.setForeground(C_MUTED);
        rssiLbl.setHorizontalAlignment(SwingConstants.RIGHT);
        right.add(rssiLbl, BorderLayout.SOUTH);

        info.add(nameGroup, BorderLayout.WEST);
        info.add(right,     BorderLayout.EAST);

        // Gauges
        JPanel gaugeRow = new JPanel(new GridLayout(1, 2, 8, 0));
        gaugeRow.setBackground(C_BG3);
        gaugeRow.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));
        tempGauge = new MiniGauge("TEMPERATURA", "°C", -10, 50);
        humGauge  = new MiniGauge("HUMEDAD",     "%",   0, 100);
        gaugeRow.add(tempGauge);
        gaugeRow.add(humGauge);

        // Mini gráfica
        graph = new MiniGraph(data);
        graph.setPreferredSize(new Dimension(340, 70));
        graph.setBorder(BorderFactory.createEmptyBorder(0, 10, 6, 10));

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(C_BG2);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, C_BORDER),
                BorderFactory.createEmptyBorder(5, 12, 5, 12)));

        uptimeLbl = new JLabel("Conectado: 0s");
        uptimeLbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
        uptimeLbl.setForeground(new Color(60, 90, 140));

        msgCountLbl = new JLabel("0 msg");
        msgCountLbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
        msgCountLbl.setForeground(new Color(60, 90, 140));
        msgCountLbl.setHorizontalAlignment(SwingConstants.RIGHT);

        deleteBtn = new JButton("✕  ELIMINAR");
        deleteBtn.setFont(new Font("Monospaced", Font.BOLD, 10));
        deleteBtn.setForeground(C_HOT);
        deleteBtn.setBackground(new Color(60, 14, 14));
        deleteBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(150, 40, 40, 120), 1),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)));
        deleteBtn.setFocusPainted(false);
        deleteBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        deleteBtn.setVisible(false);
        deleteBtn.addActionListener(e -> { if (onDelete != null) onDelete.run(); });
        deleteBtn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                deleteBtn.setBackground(new Color(100, 20, 20));
                deleteBtn.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(C_HOT, 1),
                        BorderFactory.createEmptyBorder(3, 10, 3, 10)));
            }
            @Override public void mouseExited(MouseEvent e) {
                deleteBtn.setBackground(new Color(60, 14, 14));
                deleteBtn.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(150, 40, 40, 120), 1),
                        BorderFactory.createEmptyBorder(3, 10, 3, 10)));
            }
        });

        JPanel footerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footerRight.setBackground(C_BG2);
        footerRight.add(msgCountLbl);
        footerRight.add(Box.createHorizontalStrut(8));
        footerRight.add(deleteBtn);

        footer.add(uptimeLbl,   BorderLayout.WEST);
        footer.add(footerRight, BorderLayout.EAST);

        // Ensamblado
        JPanel body = new JPanel(new BorderLayout(0, 0));
        body.setBackground(C_BG3);
        body.add(gaugeRow, BorderLayout.CENTER);
        body.add(graph,    BorderLayout.SOUTH);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(C_BG3);
        wrap.add(body,   BorderLayout.NORTH);
        wrap.add(footer, BorderLayout.SOUTH);

        add(info,  BorderLayout.NORTH);
        add(scene, BorderLayout.CENTER);
        add(wrap,  BorderLayout.SOUTH);
    }

    /** Llamado en cada tick del timer de animación. Actualiza todos los sub-componentes. */
    public void refresh() {
        animTick++;
        alpha = Math.min(1f, alpha + 0.04f);

        scene.setAnimTick(animTick);
        scene.setAlpha(alpha);

        condLbl.setText(data.condition());
        condLbl.setForeground(data.online ? data.tempColor() : C_MUTED);
        nameLbl.setForeground(data.online ? C_TEXT : C_MUTED);
        rssiLbl.setText(data.rssi == 0 ? "— dBm" : data.rssi + " dBm");

        long up = data.uptimeSeconds();
        uptimeLbl.setText(String.format("Uptime: %02d:%02d:%02d",
                up / 3600, (up % 3600) / 60, up % 60));

        msgCountLbl.setText(data.msgCount + " msg");

        scene.spawnAndUpdate();
        scene.repaint();
        tempGauge.setValue(data.temp);
        tempGauge.setColor(data.tempColor());
        tempGauge.repaint();
        humGauge.setValue(data.hum);
        humGauge.setColor(C_HUMID);
        humGauge.repaint();
        graph.repaint();

        if (deleteBtn.isVisible() != !data.online) {
            deleteBtn.setVisible(!data.online);
            revalidate();
        }
    }

    /* ── Indicador de estado online/offline ─────────────── */
    private class OnlineDot extends JPanel {
        OnlineDot() { setOpaque(false); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(data.online ? new Color(40, 220, 120) : new Color(200, 60, 60));
            g2.fillOval(0, 0, getWidth(), getHeight());
            if (data.online) {
                float pulse = (float)(Math.sin(animTick * 0.1) * 0.3 + 0.7);
                g2.setColor(new Color(40, 220, 120, (int)(80 * pulse)));
                g2.fillOval(-3, -3, getWidth() + 6, getHeight() + 6);
            }
        }
    }
}
