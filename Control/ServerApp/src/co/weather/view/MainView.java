package co.weather.view;

import co.weather.model.AppConfig;
import co.weather.model.ClientData;

import javax.swing.*;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static co.weather.model.AppConfig.*;

/**
 * Ventana principal de la aplicación. Gestiona el layout,
 * el header, la barra de estado y el grid de tarjetas.
 * Capa: Vista
 */
public class MainView extends JFrame {

    /* ── Sub-componentes de la UI ───────────────────────── */
    public  JPanel      gridPanel;
    public  JScrollPane scrollPane;
    public  LogPanel    logPanel;

    private JLabel statusLbl;
    private JLabel clockLbl;
    private JLabel clientCountLbl;
    private JLabel msgCountLbl;

    private JPanel placeholderPanel;

    /** Mapa de tarjetas activas, accesible por el controlador. */
    public final Map<String, ClientCard> cards = new ConcurrentHashMap<>();

    /* ── Constructor ─────────────────────────────────────── */
    public MainView() {
        super("ESP32 Multi-Client Weather Station");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 820);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        getContentPane().setBackground(C_BG0);
        buildLayout();
    }

    /* ── Layout principal ───────────────────────────────── */
    private void buildLayout() {
        setLayout(new BorderLayout(0, 0));
        add(buildHeader(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 0));
        center.setBackground(C_BG0);

        gridPanel = new JPanel(new WrapLayout(FlowLayout.LEFT, 10, 10));
        gridPanel.setBackground(C_BG0);
        gridPanel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        scrollPane = new JScrollPane(gridPanel);
        scrollPane.setBackground(C_BG0);
        scrollPane.getViewport().setBackground(C_BG0);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        AppTheme.styleScrollBar(scrollPane.getVerticalScrollBar());

        logPanel = new LogPanel();
        logPanel.setPreferredSize(new Dimension(260, 0));

        center.add(scrollPane, BorderLayout.CENTER);
        center.add(logPanel,   BorderLayout.EAST);

        add(center,          BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        showPlaceholder();
    }

    /* ── Header ──────────────────────────────────────────── */
    private JPanel buildHeader() {
        JPanel h = new JPanel(new BorderLayout(20, 0));
        h.setBackground(C_BG1);
        h.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, C_BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));

        // Izquierda: título
        JPanel left = new JPanel(new BorderLayout(0, 3));
        left.setBackground(C_BG1);
        JLabel title = new JLabel("WEATHER STATION");
        title.setFont(new Font("Monospaced", Font.BOLD, 20));
        title.setForeground(C_ACCENT);
        JLabel sub = new JLabel("Multi-Client ESP32 · DHT11 · TCP " + AppConfig.SERVER_PORT);
        sub.setFont(new Font("Monospaced", Font.PLAIN, 11));
        sub.setForeground(C_MUTED);
        left.add(title, BorderLayout.NORTH);
        left.add(sub,   BorderLayout.SOUTH);

        // Centro: estadísticas
        JPanel stats = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 0));
        stats.setBackground(C_BG1);
        clientCountLbl = AppTheme.makeStatLabel("0", "CLIENTES");
        msgCountLbl    = AppTheme.makeStatLabel("0", "MENSAJES");
        stats.add(clientCountLbl.getParent());
        stats.add(msgCountLbl.getParent());

        // Derecha: reloj
        clockLbl = new JLabel("--:--:--");
        clockLbl.setFont(new Font("Monospaced", Font.PLAIN, 30));
        clockLbl.setForeground(C_TEXT);
        clockLbl.setHorizontalAlignment(SwingConstants.RIGHT);

        h.add(left,     BorderLayout.WEST);
        h.add(stats,    BorderLayout.CENTER);
        h.add(clockLbl, BorderLayout.EAST);
        return h;
    }

    /* ── Barra de estado ─────────────────────────────────── */
    private JPanel buildStatusBar() {
        JPanel sb = new JPanel(new BorderLayout());
        sb.setBackground(new Color(5, 8, 20));
        sb.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, C_BORDER),
                BorderFactory.createEmptyBorder(4, 14, 4, 14)));

        statusLbl = new JLabel("Iniciando servidor en puerto " + AppConfig.SERVER_PORT + "…");
        statusLbl.setFont(new Font("Monospaced", Font.PLAIN, 11));
        statusLbl.setForeground(C_MUTED);
        sb.add(statusLbl, BorderLayout.WEST);

        JLabel version = new JLabel("ESP32 Weather Station v2.0");
        version.setFont(new Font("Monospaced", Font.PLAIN, 10));
        version.setForeground(new Color(50, 70, 110));
        sb.add(version, BorderLayout.EAST);
        return sb;
    }

    /* ── API pública para el controlador ─────────────────── */

    /** Actualiza el mensaje y el color de la barra de estado (thread-safe). */
    public void setStatus(String msg, Color c) {
        SwingUtilities.invokeLater(() -> {
            statusLbl.setText(msg);
            statusLbl.setForeground(c);
        });
    }

    /** Inicia el reloj interno del header. */
    public void startClock() {
        Timer t = new Timer(1000, e ->
                clockLbl.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))));
        t.start();
    }

    /** Actualiza los contadores de clientes y mensajes en el header. */
    public void updateHeaderStats(long onlineCount, int totalMessages) {
        clientCountLbl.setText(String.valueOf(onlineCount));
        msgCountLbl.setText(String.valueOf(totalMessages));
    }

    /** Añade o actualiza la tarjeta de un cliente (thread-safe). */
    public void addOrUpdateCard(ClientData data, Runnable onDelete) {
        SwingUtilities.invokeLater(() -> {
            if (!cards.containsKey(data.id)) {
                removePlaceholder();
                ClientCard card = new ClientCard(data);
                card.setOnDelete(onDelete);
                cards.put(data.id, card);
                gridPanel.add(card);
                gridPanel.revalidate();
                gridPanel.repaint();
            }
        });
    }

    /** Elimina la tarjeta de un cliente del grid. */
    public void removeCard(String clientId) {
        SwingUtilities.invokeLater(() -> {
            ClientCard card = cards.remove(clientId);
            if (card != null) {
                gridPanel.remove(card);
                gridPanel.revalidate();
                gridPanel.repaint();
            }
            if (cards.isEmpty()) {
                showPlaceholder();
                gridPanel.revalidate();
                gridPanel.repaint();
            }
        });
    }

    /* ── Placeholder ─────────────────────────────────────── */
    private void showPlaceholder() {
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

        JLabel hint = new JLabel("Conecta tu ESP32 al puerto " + AppConfig.SERVER_PORT,
                SwingConstants.CENTER);
        hint.setFont(new Font("Monospaced", Font.PLAIN, 11));
        hint.setForeground(new Color(55, 80, 130));

        inner.add(icon, BorderLayout.NORTH);
        inner.add(msg,  BorderLayout.CENTER);
        inner.add(hint, BorderLayout.SOUTH);

        placeholderPanel.add(inner);
        gridPanel.add(placeholderPanel);
    }

    private void removePlaceholder() {
        if (placeholderPanel != null && placeholderPanel.getParent() == gridPanel) {
            gridPanel.remove(placeholderPanel);
        }
    }
}
