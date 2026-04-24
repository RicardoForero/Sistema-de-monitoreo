import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.*;
    import java.util.ArrayList;
    import java.util.Collections;
    import java.util.List;
    import java.util.Map;
    import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * ╔══════════════════════════════════════════════════════╗
 * ║   ESP32 Multi-Client Weather Station                ║
 * ║   Servidor TCP multi-hilo + GUI animada             ║
 * ╠══════════════════════════════════════════════════════╣
 * ║  Compilar : javac WeatherStation.java               ║
 * ║  Ejecutar : java WeatherStation                     ║
 * ║  Puerto   : 5000 (configurable en CONFIG)           ║
 * ╚══════════════════════════════════════════════════════╝
 *
 *  Cada ESP32 conectado genera su propia tarjeta animada.
 *  Las tarjetas se distribuyen en un grid responsivo.
 *  Soporta hasta MAX_CLIENTS clientes simultáneos.
 */
public class WeatherStation extends JFrame {

    /* ── Configuración ──────────────────────────────────── */
    static final int    SERVER_PORT  = 5000;
    static final int    MAX_CLIENTS  = 12;
    static final int    HISTORY_SIZE = 80;
    static final int    ANIM_FPS     = 60;

    /* ── Paleta global ──────────────────────────────────── */
    static final Color C_BG0    = new Color(6,  10,  22);   // fondo más oscuro
    static final Color C_BG1    = new Color(11, 18,  38);   // fondo medio
    static final Color C_BG2    = new Color(16, 26,  52);   // superficie panel
    static final Color C_BG3    = new Color(22, 34,  66);   // superficie card
    static final Color C_COLD   = new Color(56, 182, 255);
    static final Color C_MILD   = new Color(30, 200, 170);
    static final Color C_WARM   = new Color(255, 148, 38);
    static final Color C_HOT    = new Color(255, 72,  48);
    static final Color C_HUMID  = new Color(90, 160, 255);
    static final Color C_TEXT   = new Color(210, 228, 255);
    static final Color C_MUTED  = new Color(90, 118, 175);
    static final Color C_BORDER = new Color(55, 90, 160, 50);
    static final Color C_ACCENT = new Color(30, 200, 170);

    /* ── Estado global ──────────────────────────────────── */
    final ConcurrentHashMap<String, ClientData> clients = new ConcurrentHashMap<>();
    final AtomicInteger totalMessages = new AtomicInteger(0);
    final List<String> eventLog = Collections.synchronizedList(new ArrayList<>());

    /* ── UI principal ───────────────────────────────────── */
    JPanel          gridPanel;
    JScrollPane     scrollPane;
    JLabel          clockLbl, clientCountLbl, msgCountLbl;
    LogPanel        logPanel;
    ServerSocket    serverSocket;
    ExecutorService pool = Executors.newCachedThreadPool();

    /* ═══════════════════════════════════════════════════════
       MODELO DE DATOS POR CLIENTE
       ═══════════════════════════════════════════════════════ */
    static class ClientData {
        final String id;          // IP:puerto
        final String ip;
        volatile float temp      = Float.NaN;
        volatile float hum       = Float.NaN;
        volatile float heatIndex = Float.NaN;
        volatile int   rssi      = 0;
        volatile long  lastSeen  = System.currentTimeMillis();
        volatile int   msgCount  = 0;
        volatile boolean online  = true;
        final List<Float> histTemp = Collections.synchronizedList(new ArrayList<>());
        final List<Float> histHum  = Collections.synchronizedList(new ArrayList<>());
        final long connectedAt = System.currentTimeMillis();
        
        // Nombre editable
        volatile String name;

        ClientData(String id, String ip) {
            this.id = id;
            this.ip = ip;
            this.name = "ESP32-" + ip.replace(".", "").substring(Math.max(0, ip.replace(".", "").length()-4));
        }

        void push(float t, float h) {
            temp = t; hum = h;
            lastSeen = System.currentTimeMillis();
            msgCount++;
            synchronized (histTemp) {
                if (histTemp.size() >= HISTORY_SIZE) histTemp.remove(0);
                histTemp.add(t);
            }
            synchronized (histHum) {
                if (histHum.size() >= HISTORY_SIZE) histHum.remove(0);
                histHum.add(h);
            }
        }

        Color tempColor() {
            if (Float.isNaN(temp)) return new Color(90, 118, 175);
            if (temp < 10)  return C_COLD;
            if (temp < 22)  return new Color(80, 200, 220);
            if (temp < 30)  return C_MILD;
            if (temp < 37)  return C_WARM;
            return C_HOT;
        }

        String condition() {
            if (Float.isNaN(temp) || Float.isNaN(hum)) return "Sin datos";
            if (temp < 5)  return "Helada";
            if (temp < 15) return "Frío";
            if (temp < 22) return "Fresco";
            if (temp < 28 && hum < 60) return "Confort";
            if (hum > 85)  return "Muy húmedo";
            if (hum > 70)  return "Húmedo";
            if (temp < 32) return "Cálido";
            if (temp < 38) return "Caluroso";
            return "Extremo";
        }

        long uptimeSeconds() {
            return (System.currentTimeMillis() - connectedAt) / 1000;
        }
    }

    /* ═══════════════════════════════════════════════════════
       ENTRY POINT
       ═══════════════════════════════════════════════════════ */
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new WeatherStation().setVisible(true));
    }

    /* ═══════════════════════════════════════════════════════
       CONSTRUCTOR
       ═══════════════════════════════════════════════════════ */
    WeatherStation() {
        super("ESP32 Multi-Client Weather Station");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 820);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        getContentPane().setBackground(C_BG0);

        buildLayout();
        startAnimationTimer();
        startClock();
        startServer();
        addShutdownHook();
    }

    /* ═══════════════════════════════════════════════════════
       LAYOUT PRINCIPAL
       ═══════════════════════════════════════════════════════ */
    void buildLayout() {
        setLayout(new BorderLayout(0, 0));

        add(buildHeader(), BorderLayout.NORTH);

        // Panel central: grid de tarjetas + log
        JPanel center = new JPanel(new BorderLayout(0, 0));
        center.setBackground(C_BG0);

        // Grid de tarjetas (scrollable)
        gridPanel = new JPanel(new WrapLayout(FlowLayout.LEFT, 10, 10));
        gridPanel.setBackground(C_BG0);
        gridPanel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        scrollPane = new JScrollPane(gridPanel);
        scrollPane.setBackground(C_BG0);
        scrollPane.getViewport().setBackground(C_BG0);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        styleScrollBar(scrollPane.getVerticalScrollBar());

        // Panel de log (derecha)
        logPanel = new LogPanel();
        logPanel.setPreferredSize(new Dimension(260, 0));

        center.add(scrollPane, BorderLayout.CENTER);
        center.add(logPanel, BorderLayout.EAST);

        add(center, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        // Placeholder cuando no hay clientes
        showPlaceholder();
    }

    /* ── Header ──────────────────────────────────────────── */
    JPanel buildHeader() {
        JPanel h = new JPanel(new BorderLayout(20, 0));
        h.setBackground(C_BG1);
        h.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, C_BORDER),
            BorderFactory.createEmptyBorder(12, 20, 12, 20)));

        // Izquierda: título + subtítulo
        JPanel left = new JPanel(new BorderLayout(0, 3));
        left.setBackground(C_BG1);

        JLabel title = new JLabel("WEATHER STATION");
        title.setFont(new Font("Monospaced", Font.BOLD, 20));
        title.setForeground(C_ACCENT);

        JLabel sub = new JLabel("Multi-Client ESP32 · DHT11 · TCP " + SERVER_PORT);
        sub.setFont(new Font("Monospaced", Font.PLAIN, 11));
        sub.setForeground(C_MUTED);

        left.add(title, BorderLayout.NORTH);
        left.add(sub, BorderLayout.SOUTH);

        // Centro: estadísticas rápidas
        JPanel stats = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 0));
        stats.setBackground(C_BG1);

        clientCountLbl = makeStatLabel("0", "CLIENTES");
        msgCountLbl    = makeStatLabel("0", "MENSAJES");

        stats.add(clientCountLbl.getParent());
        stats.add(msgCountLbl.getParent());

        // Derecha: reloj
        clockLbl = new JLabel("--:--:--");
        clockLbl.setFont(new Font("Monospaced", Font.PLAIN, 30));
        clockLbl.setForeground(C_TEXT);
        clockLbl.setHorizontalAlignment(SwingConstants.RIGHT);

        h.add(left,    BorderLayout.WEST);
        h.add(stats,   BorderLayout.CENTER);
        h.add(clockLbl, BorderLayout.EAST);
        return h;
    }

    JLabel makeStatLabel(String value, String label) {
        JPanel box = new JPanel(new BorderLayout(0, 1));
        box.setBackground(C_BG1);
        JLabel val = new JLabel(value, SwingConstants.CENTER);
        val.setFont(new Font("Monospaced", Font.BOLD, 26));
        val.setForeground(C_TEXT);
        JLabel lbl = new JLabel(label, SwingConstants.CENTER);
        lbl.setFont(new Font("Monospaced", Font.PLAIN, 9));
        lbl.setForeground(C_MUTED);
        box.add(val, BorderLayout.CENTER);
        box.add(lbl, BorderLayout.SOUTH);
        return val;
    }

    /* ── Status bar ─────────────────────────────────────── */
    JLabel statusLbl;
    JPanel buildStatusBar() {
        JPanel sb = new JPanel(new BorderLayout());
        sb.setBackground(new Color(5, 8, 20));
        sb.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, C_BORDER),
            BorderFactory.createEmptyBorder(4, 14, 4, 14)));
        statusLbl = new JLabel("Iniciando servidor en puerto " + SERVER_PORT + "…");
        statusLbl.setFont(new Font("Monospaced", Font.PLAIN, 11));
        statusLbl.setForeground(C_MUTED);
        sb.add(statusLbl, BorderLayout.WEST);

        JLabel version = new JLabel("ESP32 Weather Station v2.0");
        version.setFont(new Font("Monospaced", Font.PLAIN, 10));
        version.setForeground(new Color(50, 70, 110));
        sb.add(version, BorderLayout.EAST);
        return sb;
    }

    void setStatus(String msg, Color c) {
        SwingUtilities.invokeLater(() -> {
            statusLbl.setText(msg);
            statusLbl.setForeground(c);
        });
    }

    /* ═══════════════════════════════════════════════════════
       PLACEHOLDER (sin clientes)
       ═══════════════════════════════════════════════════════ */
    JPanel placeholderPanel;
    void showPlaceholder() {
        placeholderPanel = new JPanel(new GridBagLayout());
        placeholderPanel.setBackground(C_BG0);
        placeholderPanel.setPreferredSize(new Dimension(500, 400));

        JPanel inner = new JPanel(new BorderLayout(0, 12));
        inner.setBackground(C_BG0);

        JLabel icon = new JLabel("◎", SwingConstants.CENTER);
        icon.setFont(new Font("Monospaced", Font.PLAIN, 60));
        icon.setForeground(new Color(40, 65, 110));

        JLabel msg = new JLabel("Esperando dispositivos ESP32...", SwingConstants.CENTER);
        msg.setFont(new Font("Monospaced", Font.BOLD, 14));
        msg.setForeground(C_MUTED);

        JLabel hint = new JLabel("Conecta tu ESP32 al puerto " + SERVER_PORT, SwingConstants.CENTER);
        hint.setFont(new Font("Monospaced", Font.PLAIN, 11));
        hint.setForeground(new Color(55, 80, 130));

        inner.add(icon, BorderLayout.NORTH);
        inner.add(msg, BorderLayout.CENTER);
        inner.add(hint, BorderLayout.SOUTH);

        placeholderPanel.add(inner);
        gridPanel.add(placeholderPanel);
    }

    void removePlaceholder() {
        if (placeholderPanel != null && placeholderPanel.getParent() == gridPanel) {
            gridPanel.remove(placeholderPanel);
        }
    }

    /* ═══════════════════════════════════════════════════════
       AÑADIR / ACTUALIZAR TARJETA
       ═══════════════════════════════════════════════════════ */
    final Map<String, ClientCard> cards = new ConcurrentHashMap<>();

    void addOrUpdateCard(ClientData data) {
        SwingUtilities.invokeLater(() -> {
            if (!cards.containsKey(data.id)) {
                removePlaceholder();
                ClientCard card = new ClientCard(data);
                cards.put(data.id, card);
                gridPanel.add(card);
                gridPanel.revalidate();
                gridPanel.repaint();
            }
            updateHeaderStats();
        });
    }

    void updateHeaderStats() {
        long online = clients.values().stream().filter(c -> c.online).count();
        clientCountLbl.setText(String.valueOf(online));
        msgCountLbl.setText(String.valueOf(totalMessages.get()));
    }

    /* ── Eliminar tarjeta de un cliente offline ──────────── */
    void removeCard(String clientId) {
        SwingUtilities.invokeLater(() -> {
            ClientCard card = cards.remove(clientId);
            if (card != null) {
                gridPanel.remove(card);
                gridPanel.revalidate();
                gridPanel.repaint();
                logPanel.addEntry("— Tarjeta eliminada: " + clientId.split(":")[0], C_MUTED);
            }
            // Si no quedan tarjetas, mostrar placeholder
            if (cards.isEmpty()) {
                showPlaceholder();
                gridPanel.revalidate();
                gridPanel.repaint();
            }
            updateHeaderStats();
        });
    }

    /* ═══════════════════════════════════════════════════════
       TARJETA POR CLIENTE
       ═══════════════════════════════════════════════════════ */
    class ClientCard extends JPanel {
        final ClientData data;
        long animTick = 0;
        final List<Particle> particles = new ArrayList<>();
        final Random rnd = new Random();
        // Fade-in
        float alpha = 0f;

        // Subpaneles
        WeatherScene scene;
        MiniGauge    tempGauge, humGauge;
        MiniGraph    graph;
        JLabel       nameLbl, condLbl, ipLbl, uptimeLbl, rssiLbl;
        JButton      deleteBtn;

        ClientCard(ClientData d) {
            this.data = d;
            setPreferredSize(new Dimension(340, 480));
            setBackground(C_BG3);
            setBorder(BorderFactory.createLineBorder(C_BORDER, 1));
            setLayout(new BorderLayout(0, 0));
            buildCard();
        }

        void buildCard() {
            // ── Escena animada ──
            scene = new WeatherScene();
            scene.setPreferredSize(new Dimension(340, 220));

            // ── Info header ──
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

            // Estado online (punto verde/rojo)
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
            info.add(right, BorderLayout.EAST);

            // ── Gauges ──
            JPanel gaugeRow = new JPanel(new GridLayout(1, 2, 8, 0));
            gaugeRow.setBackground(C_BG3);
            gaugeRow.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));
            tempGauge = new MiniGauge("TEMPERATURA", "°C", -10, 50);
            humGauge  = new MiniGauge("HUMEDAD",     "%",   0, 100);
            gaugeRow.add(tempGauge);
            gaugeRow.add(humGauge);

            // ── Mini gráfica ──
            graph = new MiniGraph();
            graph.setPreferredSize(new Dimension(340, 70));
            graph.setBorder(BorderFactory.createEmptyBorder(0, 10, 6, 10));

            // ── Footer ──
            JPanel footer = new JPanel(new BorderLayout());
            footer.setBackground(C_BG2);
            footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, C_BORDER),
                BorderFactory.createEmptyBorder(5, 12, 5, 12)));

            uptimeLbl = new JLabel("Conectado: 0s");
            uptimeLbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
            uptimeLbl.setForeground(new Color(60, 90, 140));

            JLabel msgLbl2 = new JLabel("0 msg");
            msgLbl2.setFont(new Font("Monospaced", Font.PLAIN, 10));
            msgLbl2.setForeground(new Color(60, 90, 140));
            msgLbl2.setHorizontalAlignment(SwingConstants.RIGHT);
            msgLbl2.setName("msgCount");

            // ── Botón eliminar (solo visible cuando está offline) ──
            deleteBtn = new JButton("✕  ELIMINAR");
            deleteBtn.setFont(new Font("Monospaced", Font.BOLD, 10));
            deleteBtn.setForeground(C_HOT);
            deleteBtn.setBackground(new Color(60, 14, 14));
            deleteBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(150, 40, 40, 120), 1),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)));
            deleteBtn.setFocusPainted(false);
            deleteBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            deleteBtn.setVisible(false);  // oculto mientras esté online
            deleteBtn.addActionListener(e -> removeCard(data.id));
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
            footerRight.add(msgLbl2);
            footerRight.add(Box.createHorizontalStrut(8));
            footerRight.add(deleteBtn);

            footer.add(uptimeLbl,   BorderLayout.WEST);
            footer.add(footerRight, BorderLayout.EAST);

            // ── Ensamblado ──
            JPanel body = new JPanel(new BorderLayout(0, 0));
            body.setBackground(C_BG3);
            body.add(gaugeRow, BorderLayout.CENTER);
            body.add(graph,    BorderLayout.SOUTH);

            add(info,   BorderLayout.NORTH);
            add(scene,  BorderLayout.CENTER);
            add(body,   BorderLayout.SOUTH);

            // Footer en el panel body
            JPanel wrap = new JPanel(new BorderLayout());
            wrap.setBackground(C_BG3);
            wrap.add(body,   BorderLayout.NORTH);
            wrap.add(footer, BorderLayout.SOUTH);
            remove(body);
            add(wrap, BorderLayout.SOUTH);
        }

        /* ── Actualizar visualmente ─────────────────────── */
        void refresh() {
            animTick++;
            alpha = Math.min(1f, alpha + 0.04f);

            // Actualizar labels
            condLbl.setText(data.condition());
            condLbl.setForeground(data.online ? data.tempColor() : C_MUTED);
            nameLbl.setForeground(data.online ? C_TEXT : C_MUTED);
            rssiLbl.setText(data.rssi == 0 ? "— dBm" : data.rssi + " dBm");

            // Uptime
            long up = data.uptimeSeconds();
            uptimeLbl.setText(String.format("Uptime: %02d:%02d:%02d",
                up/3600, (up%3600)/60, up%60));

            // Msg count en footer
            Component[] cs = ((JPanel)((BorderLayout)((JPanel)getComponent(2))
                .getLayout()).getLayoutComponent(BorderLayout.SOUTH)).getComponents();
            for (Component c : cs) {
                if (c instanceof JLabel && "msgCount".equals(c.getName()))
                    ((JLabel)c).setText(data.msgCount + " msg");
            }

            // Subpaneles
            scene.spawnAndUpdate();
            scene.repaint();
            tempGauge.setValue(data.temp);
            tempGauge.setColor(data.tempColor());
            tempGauge.repaint();
            humGauge.setValue(data.hum);
            humGauge.setColor(C_HUMID);
            humGauge.repaint();
            graph.repaint();

            // Mostrar botón eliminar solo cuando está offline
            if (deleteBtn.isVisible() != !data.online) {
                deleteBtn.setVisible(!data.online);
                revalidate();
            }
        }

        /* ── Escena animada ─────────────────────────────── */
        class WeatherScene extends JPanel {
            WeatherScene() { setOpaque(false); }

            void spawnAndUpdate() {
                int W = getWidth(), H = getHeight();
                if (W == 0) return;
                if (Float.isNaN(data.hum)) return;

                if (data.hum > 80 && particles.size() < 80)
                    particles.add(new Particle(rnd.nextInt(W), -8,
                        (rnd.nextFloat()-0.5f)*1.5f, 6+rnd.nextFloat()*3, "rain"));
                else if (data.hum > 55 && particles.size() < 40)
                    particles.add(new Particle(rnd.nextInt(W), -8,
                        (rnd.nextFloat()-0.5f), 3.5f+rnd.nextFloat()*2, "drizzle"));
                if (data.temp < 10 && particles.size() < 50)
                    particles.add(new Particle(rnd.nextInt(W), -8,
                        (rnd.nextFloat()-0.5f)*1f, 1.2f+rnd.nextFloat()*1.2f, "snow"));
                if (data.temp > 32 && particles.size() < 12 && rnd.nextInt(4)==0)
                    particles.add(new Particle(W/2+rnd.nextInt(80)-40,
                        H/2+rnd.nextInt(60)-30, (rnd.nextFloat()-0.5f)*2.5f,
                        (rnd.nextFloat()-0.5f)*2.5f, "spark"));

                particles.removeIf(p -> {
                    p.x += p.vx; p.y += p.vy; p.life--;
                    return p.y > H+10 || p.life <= 0;
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D)g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int W = getWidth(), H = getHeight();

                // Fondo dinámico
                drawSceneBg(g2, W, H);

                // Partículas
                for (Particle p : new ArrayList<>(particles)) {
                    float a = Math.min(1f, p.life/30f);
                    switch (p.type) {
                        case "rain": case "drizzle":
                            g2.setColor(new Color(140, 190, 255, (int)(140*a)));
                            g2.setStroke(new BasicStroke(p.type.equals("rain")?1.2f:0.8f));
                            g2.drawLine((int)p.x,(int)p.y,(int)(p.x+p.vx*4),(int)(p.y+p.vy*4));
                            break;
                        case "snow":
                            g2.setColor(new Color(220, 238, 255, (int)(200*a)));
                            g2.fillOval((int)p.x-2,(int)p.y-2,4,4);
                            break;
                        case "spark":
                            int sl=(int)(10*a);
                            g2.setColor(new Color(255,210,70,(int)(220*a)));
                            g2.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                            int px=(int)p.x, py=(int)p.y;
                            g2.drawLine(px-sl,py,px+sl,py);
                            g2.drawLine(px,py-sl,px,py+sl);
                            g2.drawLine(px-sl/2,py-sl/2,px+sl/2,py+sl/2);
                            g2.drawLine(px+sl/2,py-sl/2,px-sl/2,py+sl/2);
                            break;
                    }
                }

                // Ícono meteorológico
                drawWeatherIcon(g2, W, H);

                // Temperatura central grande
                if (!Float.isNaN(data.temp)) {
                    String ts = String.format("%.1f°", data.temp);
                    g2.setFont(new Font("Monospaced", Font.BOLD, 46));
                    FontMetrics fm = g2.getFontMetrics();
                    int tx = W/2 - fm.stringWidth(ts)/2;
                    int ty = H - 36;
                    g2.setColor(new Color(0,0,0,70));
                    g2.drawString(ts, tx+2, ty+2);
                    g2.setColor(data.tempColor());
                    g2.drawString(ts, tx, ty);

                    if (!Float.isNaN(data.hum)) {
                        String hs = String.format("%.0f%% HR", data.hum);
                        g2.setFont(new Font("Monospaced", Font.PLAIN, 14));
                        fm = g2.getFontMetrics();
                        g2.setColor(new Color(140, 195, 255, 200));
                        g2.drawString(hs, W/2 - fm.stringWidth(hs)/2, H - 14);
                    }
                }

                // Fade-in overlay
                if (alpha < 1f) {
                    g2.setColor(new Color(C_BG3.getRed(), C_BG3.getGreen(), C_BG3.getBlue(),
                        (int)(255*(1-alpha))));
                    g2.fillRect(0,0,W,H);
                }
            }

            void drawSceneBg(Graphics2D g2, int W, int H) {
                Color top, bot;
                if (!data.online) {
                    g2.setColor(new Color(12, 18, 38));
                    g2.fillRect(0,0,W,H);
                    return;
                }
                if (Float.isNaN(data.temp)) { top=new Color(14,22,50); bot=new Color(10,16,38); }
                else if (data.temp < 5)  { top=new Color(8,20,70);   bot=new Color(14,40,100); }
                else if (data.temp < 15) { top=new Color(10,30,80);  bot=new Color(18,55,110); }
                else if (data.temp < 25) { top=new Color(12,40,90);  bot=new Color(22,70,130); }
                else if (data.temp < 32) { top=new Color(50,30,15);  bot=new Color(130,80,20); }
                else                     { top=new Color(100,15,8);  bot=new Color(200,50,15); }

                GradientPaint gp = new GradientPaint(0,0,top,0,H,bot);
                g2.setPaint(gp);
                g2.fillRect(0,0,W,H);
                g2.setPaint(null);
            }

            void drawWeatherIcon(Graphics2D g2, int W, int H) {
                if (!data.online || Float.isNaN(data.temp)) {
                    // Icono offline
                    g2.setColor(new Color(50,70,110,120));
                    g2.setFont(new Font("Monospaced", Font.PLAIN, 32));
                    g2.drawString("✕", W/2-12, H/2+10);
                    return;
                }
                int cx=W/2, cy=H/2-20;
                float pulse=(float)(Math.sin(animTick*0.06)*0.1+1.0);

                if (data.temp >= 32) {
                    drawSun(g2, cx, cy, (int)(38*pulse));
                } else if (data.hum > 70) {
                    drawCloud(g2, cx, cy, 46, data.hum > 85);
                } else if (data.hum > 50) {
                    drawSun(g2, cx-18, cy-6, 24);
                    drawCloud(g2, cx+14, cy+4, 34, false);
                } else {
                    drawSun(g2, cx, cy, (int)(36*pulse));
                }
                if (data.temp < 10) drawSnowflake(g2, cx, cy+60);
            }

            void drawSun(Graphics2D g2, int cx, int cy, int r) {
                // Halo suave
                for (int i=3;i>0;i--) {
                    g2.setColor(new Color(255,180,0,10*i));
                    g2.fillOval(cx-r-i*9,cy-r-i*9,(r+i*9)*2,(r+i*9)*2);
                }
                // Rayos
                g2.setColor(new Color(255,210,60,200));
                g2.setStroke(new BasicStroke(2.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                for (int i=0;i<8;i++) {
                    double a=Math.toRadians(i*45+animTick*0.35);
                    g2.drawLine((int)(cx+Math.cos(a)*(r+3)),(int)(cy+Math.sin(a)*(r+3)),
                                (int)(cx+Math.cos(a)*(r+14)),(int)(cy+Math.sin(a)*(r+14)));
                }
                g2.setColor(new Color(255,210,60,240));
                g2.fillOval(cx-r,cy-r,r*2,r*2);
                g2.setColor(new Color(255,240,120,160));
                g2.fillOval(cx-r+5,cy-r+5,r-8,r-8);
            }

            void drawCloud(Graphics2D g2, int cx, int cy, int s, boolean rain) {
                Color cc = new Color(195,215,238,210);
                g2.setColor(cc);
                g2.fillOval(cx-s,   cy-s/2,    s*2,   s);
                g2.fillOval(cx-s/3, cy-s*3/4,  (int)(s*1.3),(int)(s*.95));
                g2.fillOval(cx+s/4, cy-s/2,    (int)(s*1.3),s);
                if (rain) {
                    g2.setColor(new Color(130,185,255,190));
                    g2.setStroke(new BasicStroke(1.4f));
                    int off=(int)(animTick*3)%18;
                    for (int i=0;i<5;i++) {
                        int dx=cx-s/2+i*(s/3);
                        g2.drawLine(dx,cy+s/3+off,dx-2,cy+s/3+off+10);
                    }
                }
            }

            void drawSnowflake(Graphics2D g2, int cx, int cy) {
                g2.setColor(new Color(200,228,255,190));
                g2.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                int r=16;
                double rot=Math.toRadians(animTick*0.6);
                for (int i=0;i<6;i++) {
                    double a=rot+Math.toRadians(i*60);
                    g2.drawLine(cx,cy,(int)(cx+Math.cos(a)*r),(int)(cy+Math.sin(a)*r));
                    double a2=a+Math.toRadians(30);
                    int mx=(int)(cx+Math.cos(a)*r*0.55), my=(int)(cy+Math.sin(a)*r*0.55);
                    g2.drawLine(mx,my,(int)(mx+Math.cos(a2)*5),(int)(my+Math.sin(a2)*5));
                    g2.drawLine(mx,my,(int)(mx+Math.cos(a2-Math.toRadians(60))*5),
                        (int)(my+Math.sin(a2-Math.toRadians(60))*5));
                }
                g2.fillOval(cx-3,cy-3,6,6);
            }
        }

        /* ── Gauge tipo arco ───────────────────────────────*/
        class MiniGauge extends JPanel {
            final String label, unit;
            final float min, max;
            float value = Float.NaN;
            float animValue = 0f;
            Color color = C_MILD;

            MiniGauge(String label, String unit, float min, float max) {
                this.label=label; this.unit=unit; this.min=min; this.max=max;
                setOpaque(false);
                setPreferredSize(new Dimension(150, 110));
            }
            void setValue(float v) {
                value=v;
                if (!Float.isNaN(v)) animValue += (v - animValue) * 0.15f;
            }
            void setColor(Color c) { color=c; }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2=(Graphics2D)g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                int W=getWidth(), H=getHeight();
                int cx=W/2, cy=H-28, r=Math.min(cx-8, cy-10);

                // Etiqueta
                g2.setFont(new Font("Monospaced",Font.BOLD,9));
                g2.setColor(C_MUTED);
                FontMetrics fm=g2.getFontMetrics();
                g2.drawString(label, cx-fm.stringWidth(label)/2, 14);

                // Arco fondo
                g2.setColor(new Color(25,40,75));
                g2.setStroke(new BasicStroke(7,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g2.drawArc(cx-r,cy-r+15,r*2,r*2,210,-240);

                // Arco valor
                if (!Float.isNaN(value)) {
                    float pct=Math.max(0,Math.min(1,(animValue-min)/(max-min)));
                    g2.setColor(color);
                    g2.drawArc(cx-r,cy-r+15,r*2,r*2,210,-(int)(240*pct));

                    // Valor numérico
                    g2.setFont(new Font("Monospaced",Font.BOLD,24));
                    fm=g2.getFontMetrics();
                    String vs=String.format("%.1f",value);
                    g2.setColor(color);
                    g2.drawString(vs, cx-fm.stringWidth(vs)/2, cy+6);

                    // Unidad
                    g2.setFont(new Font("Monospaced",Font.PLAIN,10));
                    fm=g2.getFontMetrics();
                    g2.setColor(C_MUTED);
                    g2.drawString(unit, cx-fm.stringWidth(unit)/2, cy+20);
                } else {
                    g2.setFont(new Font("Monospaced",Font.BOLD,22));
                    g2.setColor(C_MUTED);
                    fm=g2.getFontMetrics();
                    g2.drawString("—", cx-fm.stringWidth("—")/2, cy+6);
                }

                // Marcas min/max
                g2.setFont(new Font("Monospaced",Font.PLAIN,8));
                g2.setColor(new Color(55,80,130));
                g2.drawString(String.valueOf((int)min), cx-r-2, cy+6);
                g2.drawString(String.valueOf((int)max), cx+r-14, cy+6);
            }
        }

        /* ── Mini gráfica ─────────────────────────────────*/
        class MiniGraph extends JPanel {
            MiniGraph() { setOpaque(false); }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2=(Graphics2D)g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                int W=getWidth(), H=getHeight();

                // Fondo suave
                g2.setColor(new Color(12,20,45,120));
                g2.fillRoundRect(0,0,W,H,6,6);

                drawSeries(g2, data.histTemp, 0, 50,  W, H, C_WARM,  true);
                drawSeries(g2, data.histHum,  0, 100, W, H, C_HUMID, false);
            }

            void drawSeries(Graphics2D g2, List<Float> series, float mn, float mx,
                            int W, int H, Color col, boolean fill) {
                List<Float> snap;
                synchronized (series) { snap = new ArrayList<>(series); }
                if (snap.size() < 2) return;
                int n=snap.size();
                int[] xs=new int[n], ys=new int[n];
                for (int i=0;i<n;i++) {
                    xs[i]=(int)(W*i/(float)(HISTORY_SIZE-1));
                    float v=Math.max(mn,Math.min(mx,snap.get(i)));
                    ys[i]=H-4-(int)((H-8)*(v-mn)/(mx-mn));
                }
                if (fill) {
                    Polygon poly=new Polygon(xs,ys,n);
                    poly.addPoint(xs[n-1],H); poly.addPoint(xs[0],H);
                    g2.setColor(new Color(col.getRed(),col.getGreen(),col.getBlue(),20));
                    g2.fillPolygon(poly);
                }
                g2.setColor(fill?col:new Color(col.getRed(),col.getGreen(),col.getBlue(),160));
                g2.setStroke(new BasicStroke(fill?1.6f:1.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                for (int i=0;i<n-1;i++) g2.drawLine(xs[i],ys[i],xs[i+1],ys[i+1]);
                // Último punto
                g2.fillOval(xs[n-1]-3,ys[n-1]-3,6,6);
            }
        }

        /* ── Indicador online/offline ──────────────────────*/
        class OnlineDot extends JPanel {
            OnlineDot() { setOpaque(false); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2=(Graphics2D)g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(data.online ? new Color(40,220,120) : new Color(200,60,60));
                g2.fillOval(0,0,getWidth(),getHeight());
                if (data.online) {
                    float pulse=(float)(Math.sin(animTick*0.1)*0.3+0.7);
                    g2.setColor(new Color(40,220,120,(int)(80*pulse)));
                    g2.fillOval(-3,-3,getWidth()+6,getHeight()+6);
                }
            }
        }
    }

    /* ═══════════════════════════════════════════════════════
       PANEL DE LOG DE EVENTOS
       ═══════════════════════════════════════════════════════ */
    class LogPanel extends JPanel {
        final DefaultListModel<String> model = new DefaultListModel<>();
        final JList<String> list;

        LogPanel() {
            setLayout(new BorderLayout(0, 0));
            setBackground(C_BG1);
            setBorder(BorderFactory.createMatteBorder(0,1,0,0,C_BORDER));

            JLabel title = new JLabel("  REGISTRO DE EVENTOS");
            title.setFont(new Font("Monospaced",Font.BOLD,10));
            title.setForeground(C_MUTED);
            title.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0,0,1,0,C_BORDER),
                BorderFactory.createEmptyBorder(8,0,8,0)));
            title.setBackground(C_BG1);
            title.setOpaque(true);

            list = new JList<>(model);
            list.setBackground(C_BG1);
            list.setForeground(C_MUTED);
            list.setFont(new Font("Monospaced",Font.PLAIN,10));
            list.setFixedCellHeight(18);
            list.setBorder(BorderFactory.createEmptyBorder(2,8,2,8));
            list.setCellRenderer(new LogCellRenderer());

            JScrollPane lsp = new JScrollPane(list);
            lsp.setBorder(BorderFactory.createEmptyBorder());
            lsp.setBackground(C_BG1);
            lsp.getViewport().setBackground(C_BG1);
            styleScrollBar(lsp.getVerticalScrollBar());

            add(title, BorderLayout.NORTH);
            add(lsp,   BorderLayout.CENTER);
        }

        void addEntry(String msg, Color c) {
            SwingUtilities.invokeLater(() -> {
                String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
                model.add(0, time + "  " + msg);
                if (model.size() > 200) model.remove(model.size()-1);
            });
        }
    }

    class LogCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> l, Object v,
                int i, boolean sel, boolean foc) {
            JLabel lbl = (JLabel)super.getListCellRendererComponent(l,v,i,sel,foc);
            String s = v.toString();
            lbl.setBackground(i%2==0?C_BG1:new Color(14,22,46));
            lbl.setForeground(s.contains("✓")||s.contains("+")?C_ACCENT:
                              s.contains("✗")||s.contains("!")?C_HOT:C_MUTED);
            lbl.setFont(new Font("Monospaced",Font.PLAIN,10));
            lbl.setBorder(BorderFactory.createEmptyBorder(1,6,1,6));
            return lbl;
        }
    }

    /* ═══════════════════════════════════════════════════════
       TIMER DE ANIMACIÓN (30 FPS)
       ═══════════════════════════════════════════════════════ */
    void startAnimationTimer() {
        Timer t = new Timer(1000/ANIM_FPS, e -> {
            for (ClientCard card : cards.values()) {
                card.refresh();
            }
            updateHeaderStats();
            // Marcar offline los que no responden en 10s
            long now = System.currentTimeMillis();
            for (ClientData d : clients.values()) {
                boolean wasOnline = d.online;
                d.online = (now - d.lastSeen) < 10_000;
                if (wasOnline && !d.online) {
                    logPanel.addEntry("✗ " + d.name + " sin respuesta", C_HOT);
                    setStatus("Sin respuesta: " + d.ip, C_WARM);
                }
            }
        });
        t.setCoalesce(true);
        t.start();
    }

    /* ═══════════════════════════════════════════════════════
       SERVIDOR TCP MULTI-HILO
       ═══════════════════════════════════════════════════════ */
    void startServer() {
        pool.submit(() -> {
            try {
                serverSocket = new ServerSocket(SERVER_PORT);
                setStatus("Servidor activo en puerto " + SERVER_PORT, C_ACCENT);
                logPanel.addEntry("+ Servidor iniciado :" + SERVER_PORT, C_ACCENT);

                while (!serverSocket.isClosed()) {
                    try {
                        Socket sock = serverSocket.accept();
                        if (clients.size() >= MAX_CLIENTS) {
                            logPanel.addEntry("! Límite alcanzado (" + MAX_CLIENTS + ")", C_HOT);
                            sock.close();
                            continue;
                        }
                        pool.submit(() -> handleClient(sock));
                    } catch (IOException e) {
                        if (!serverSocket.isClosed())
                            logPanel.addEntry("! Accept error: " + e.getMessage(), C_HOT);
                    }
                }
            } catch (IOException e) {
                setStatus("Error al iniciar servidor: " + e.getMessage(), C_HOT);
                logPanel.addEntry("! " + e.getMessage(), C_HOT);
            }
        });
    }

    void handleClient(Socket sock) {
        String ip   = sock.getInetAddress().getHostAddress();
        int    port = sock.getPort();
        String id   = ip + ":" + port;

        ClientData data = new ClientData(id, ip);
        clients.put(id, data);
        addOrUpdateCard(data);

        logPanel.addEntry("✓ Conectado: " + ip, C_ACCENT);
        setStatus("Nuevo cliente: " + ip + " | Total: " + clients.size(), C_ACCENT);

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(sock.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String finalLine = line.trim();
                if (!finalLine.isEmpty()) parseAndUpdate(data, finalLine);
            }
        } catch (IOException e) {
            logPanel.addEntry("! " + ip + ": " + e.getMessage(), C_HOT);
        } finally {
            data.online = false;
            clients.remove(id);
            logPanel.addEntry("✗ Desconectado: " + ip, C_WARM);
            setStatus("Desconectado: " + ip + " | Activos: " + clients.size(), C_MUTED);
            // Mantener la tarjeta visible pero en modo offline
        }
    }

    void parseAndUpdate(ClientData data, String json) {
        try {
            float t  = parseFloat(json, "temperatura");
            float h  = parseFloat(json, "humedad");
            float hi = parseFloat(json, "indice_calor");
            int   r  = parseInt(json, "rssi");

            SwingUtilities.invokeLater(() -> {
                data.push(t, h);
                data.heatIndex = hi;
                data.rssi = r;
                data.online = true;
                totalMessages.incrementAndGet();

                String msg = String.format("%.1f°C %.0f%% — %s", t, h, data.name);
                setStatus(msg + " | Total msgs: " + totalMessages.get(), C_TEXT);
            });
        } catch (Exception ex) {
            logPanel.addEntry("! JSON inválido: " + json.substring(0, Math.min(30, json.length())), C_HOT);
        }
    }

    /* ── Parsers sin dependencias ───────────────────────── */
    float parseFloat(String j, String k) { String s=parseStr(j,k); return s.equals("N/A")?Float.NaN:Float.parseFloat(s); }
    int parseInt(String j, String k)     { String s=parseStr(j,k); return s.equals("N/A")?0:(int)Float.parseFloat(s); }
    String parseStr(String json, String key) {
        int i=json.indexOf("\""+key+"\""); if(i<0)return"N/A";
        int c=json.indexOf(':',i); if(c<0)return"N/A";
        int s=c+1; while(s<json.length()&&json.charAt(s)==' ')s++;
        if(s>=json.length())return"N/A";
        if(json.charAt(s)=='"'){int e=json.indexOf('"',s+1);return e<0?"N/A":json.substring(s+1,e);}
        int e=s; while(e<json.length()&&(Character.isDigit(json.charAt(e))||json.charAt(e)=='.'||json.charAt(e)=='-'))e++;
        return json.substring(s,e);
    }

    /* ═══════════════════════════════════════════════════════
       PARTÍCULA
       ═══════════════════════════════════════════════════════ */
    static class Particle {
        float x,y,vx,vy; int life; String type;
        Particle(float x,float y,float vx,float vy,String t){
            this.x=x;this.y=y;this.vx=vx;this.vy=vy;this.type=t;
            this.life=t.equals("spark")?35:t.equals("snow")?110:70;
        }
    }

    /* ═══════════════════════════════════════════════════════
       RELOJ
       ═══════════════════════════════════════════════════════ */
    void startClock() {
        Timer t = new Timer(1000, e ->
            clockLbl.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))));
        t.start();
    }

    /* ═══════════════════════════════════════════════════════
       SCROLLBAR OSCURA
       ═══════════════════════════════════════════════════════ */
    void styleScrollBar(JScrollBar sb) {
        sb.setBackground(C_BG0);
        sb.setForeground(new Color(40,65,120));
        sb.setPreferredSize(new Dimension(6,6));
        sb.setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor      = new Color(50,80,140);
                trackColor      = C_BG0;
                thumbHighlightColor  = new Color(70,110,190);
                thumbDarkShadowColor = C_BG0;
                thumbLightShadowColor= C_BG0;
            }
            @Override protected JButton createDecreaseButton(int o){return zeroBtn();}
            @Override protected JButton createIncreaseButton(int o){return zeroBtn();}
            JButton zeroBtn(){JButton b=new JButton();
                b.setPreferredSize(new Dimension(0,0));
                return b;
            }
        });
    }

    /* ═══════════════════════════════════════════════════════
       WRAP LAYOUT (grid responsivo)
       ═══════════════════════════════════════════════════════ */
    static class WrapLayout extends FlowLayout {
        WrapLayout(int align, int hgap, int vgap) { super(align,hgap,vgap); }
        @Override public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }
        @Override public Dimension minimumLayoutSize(Container target) {
            Dimension minimum = layoutSize(target, false);
            minimum.width -= (getHgap() + 1);
            return minimum;
        }
        Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int targetWidth = target.getSize().width;
                if (targetWidth == 0) targetWidth = Integer.MAX_VALUE;
                int hgap = getHgap(), vgap = getVgap();
                Insets insets = target.getInsets();
                int maxWidth = targetWidth - insets.left - insets.right - hgap*2;
                Dimension dim = new Dimension(0,0);
                int rowWidth=0, rowHeight=0;
                for (int i=0;i<target.getComponentCount();i++) {
                    Component m=target.getComponent(i);
                    if (m.isVisible()) {
                        Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                        if (rowWidth+d.width>maxWidth) {
                            dim.width=Math.max(dim.width,rowWidth);
                            dim.height+=rowHeight+vgap;
                            rowWidth=0; rowHeight=0;
                        }
                        if (rowWidth!=0) rowWidth+=hgap;
                        rowWidth+=d.width;
                        rowHeight=Math.max(rowHeight,d.height);
                    }
                }
                dim.width=Math.max(dim.width,rowWidth);
                dim.height+=rowHeight+vgap*2;
                dim.width+=insets.left+insets.right+hgap*2;
                dim.height+=insets.top+insets.bottom;
                return dim;
            }
        }
    }

    /* ═══════════════════════════════════════════════════════
       SHUTDOWN HOOK
       ═══════════════════════════════════════════════════════ */
    void addShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            pool.shutdownNow();
            try { if (serverSocket!=null) serverSocket.close(); } catch(IOException ignored){}
        }));
    }
}
