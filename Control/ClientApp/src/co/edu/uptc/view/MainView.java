package co.edu.uptc.view;

import co.edu.uptc.model.AppConfig;
import co.edu.uptc.model.SimulatorState;
import co.edu.uptc.model.util.SensorUtils;

import javax.swing.*;
import java.awt.*;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Ventana principal del simulador ESP32.
 * Construye y expone todos los sub-componentes de la interfaz.
 * Capa: Vista
 */
public class MainView extends JFrame {

    /* ── Controles de entrada ────────────────────────────── */
    public DragKnob    tempKnob, humKnob;
    public XYPad       xyPad;
    public VSlider     tempSlider, humSlider;
    public WeatherPreview preview;

    /* ── Campos de configuración de red ─────────────────── */
    public JTextField  hostField, portField, nameField;
    public JButton     connectBtn;

    /* ── Labels de estado y lectura ─────────────────────── */
    public JLabel      tempValLbl, humValLbl, heatIdxLbl, msgCountLbl;
    public JLabel      statusLbl, connLbl;

    /* ── Log ─────────────────────────────────────────────── */
    public LogArea     logArea;

    private final SimulatorState state;

    /* ── Constructor ─────────────────────────────────────── */
    public MainView(SimulatorState state) {
        super("ESP32 DHT11 Simulator");
        this.state = state;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(980, 720);
        setMinimumSize(new Dimension(860, 640));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG0);
        setLayout(new BorderLayout(0, 0));

        buildUI();
    }

    /* ── Construcción de la UI ───────────────────────────── */
    private void buildUI() {
        add(buildHeader(),  BorderLayout.NORTH);
        add(buildCenter(),  BorderLayout.CENTER);
        add(buildFooter(),  BorderLayout.SOUTH);
    }

    /* ── Header ──────────────────────────────────────────── */
    private JPanel buildHeader() {
        JPanel h = new JPanel(new BorderLayout(16, 0));
        h.setBackground(BG1);
        h.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));

        // Izquierda: título
        JPanel left = new JPanel(new BorderLayout(0, 3));
        left.setBackground(BG1);
        JLabel title = new JLabel("ESP32 DHT11 SIMULATOR");
        title.setFont(new Font("Monospaced", Font.BOLD, 18));
        title.setForeground(ACCENT);
        JLabel sub = new JLabel("Cliente TCP interactivo · Manipulación por mouse");
        sub.setFont(new Font("Monospaced", Font.PLAIN, 10));
        sub.setForeground(MUTED);
        left.add(title, BorderLayout.NORTH);
        left.add(sub,   BorderLayout.SOUTH);

        // Derecha: controles de conexión
        JPanel conn = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        conn.setBackground(BG1);

        hostField = AppTheme.makeTextField(AppConfig.DEFAULT_HOST, 10);
        portField = AppTheme.makeTextField(String.valueOf(AppConfig.DEFAULT_PORT), 5);
        nameField = AppTheme.makeTextField("ESP32-SIM-01", 10);

        connectBtn = new JButton("CONECTAR");
        AppTheme.styleButton(connectBtn, ACCENT, BG2);

        conn.add(AppTheme.makeLabel("HOST:",    10, MUTED)); conn.add(hostField);
        conn.add(AppTheme.makeLabel("PORT:",    10, MUTED)); conn.add(portField);
        conn.add(AppTheme.makeLabel("NOMBRE:",  10, MUTED)); conn.add(nameField);
        conn.add(Box.createHorizontalStrut(4));
        conn.add(connectBtn);

        h.add(left, BorderLayout.WEST);
        h.add(conn, BorderLayout.EAST);
        return h;
    }

    /* ── Panel central ───────────────────────────────────── */
    private JPanel buildCenter() {
        JPanel center = new JPanel(new BorderLayout(10, 0));
        center.setBackground(BG0);
        center.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel sliderPanel = buildSliderPanel();
        sliderPanel.setPreferredSize(new Dimension(60, 0));

        JPanel rightPanel = buildRightPanel();
        rightPanel.setPreferredSize(new Dimension(220, 0));

        center.add(sliderPanel,       BorderLayout.WEST);
        center.add(buildMainControls(), BorderLayout.CENTER);
        center.add(rightPanel,         BorderLayout.EAST);
        return center;
    }

    /* ── Sliders verticales ──────────────────────────────── */
    private JPanel buildSliderPanel() {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 10));
        p.setBackground(BG0);
        p.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        tempSlider = new VSlider("TEMP", -10, 50, state.temperature, WARM);
        humSlider  = new VSlider("HUM",    0, 100, state.humidity,   HUMID);

        p.add(tempSlider);
        p.add(humSlider);
        return p;
    }

    /* ── Controles principales: knobs + XY pad + preview ─── */
    private JPanel buildMainControls() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBackground(BG0);

        // Fila de knobs
        JPanel knobRow = new JPanel(new GridLayout(1, 2, 16, 0));
        knobRow.setBackground(BG0);
        knobRow.setPreferredSize(new Dimension(0, 220));

        tempKnob = new DragKnob("TEMPERATURA", "°C", -10, 50,
                state.temperature, WARM, HOT);
        humKnob  = new DragKnob("HUMEDAD",     "%",   0, 100,
                state.humidity, new Color(60, 140, 255), HUMID);

        knobRow.add(tempKnob);
        knobRow.add(humKnob);

        // XY Pad
        xyPad = new XYPad(state.temperature, state.humidity);

        // Preview
        preview = new WeatherPreview(state);
        preview.setPreferredSize(new Dimension(0, 130));

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setBackground(BG0);
        bottom.add(xyPad,    BorderLayout.CENTER);
        bottom.add(preview,  BorderLayout.SOUTH);

        p.add(knobRow, BorderLayout.NORTH);
        p.add(bottom,  BorderLayout.CENTER);
        return p;
    }

    /* ── Panel derecho: stats + estado + log ─────────────── */
    private JPanel buildRightPanel() {
        // Stats card
        JPanel stats = new JPanel(new GridLayout(4, 1, 0, 4));
        stats.setBackground(BG2);
        stats.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));

        tempValLbl  = AppTheme.makeStatRow(stats, "TEMPERATURA",   "—°C");
        humValLbl   = AppTheme.makeStatRow(stats, "HUMEDAD",       "—%");
        heatIdxLbl  = AppTheme.makeStatRow(stats, "ÍND. CALOR",   "—°C");
        msgCountLbl = AppTheme.makeStatRow(stats, "MENSAJES ENV.", "0");

        // Indicador de conexión
        connLbl = new JLabel("● DESCONECTADO");
        connLbl.setFont(new Font("Monospaced", Font.BOLD, 11));
        connLbl.setForeground(HOT);
        connLbl.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        connLbl.setHorizontalAlignment(SwingConstants.CENTER);
        connLbl.setOpaque(true);
        connLbl.setBackground(new Color(60, 12, 12));

        // Log
        logArea = new LogArea();

        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setBackground(BG0);
        wrap.add(stats, BorderLayout.NORTH);

        JPanel mid = new JPanel(new BorderLayout(0, 6));
        mid.setBackground(BG0);
        mid.add(connLbl, BorderLayout.NORTH);
        mid.add(logArea, BorderLayout.CENTER);
        wrap.add(mid, BorderLayout.CENTER);
        return wrap;
    }

    /* ── Footer ──────────────────────────────────────────── */
    private JPanel buildFooter() {
        JPanel f = new JPanel(new BorderLayout());
        f.setBackground(new Color(5, 8, 18));
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));

        statusLbl = new JLabel("Listo. Configura host/port y presiona CONECTAR.");
        statusLbl.setFont(new Font("Monospaced", Font.PLAIN, 11));
        statusLbl.setForeground(MUTED);

        JLabel hint = new JLabel(
                "Knob: arrastrar↕  |  XY-Pad: mover cursor  |  Scroll: ajuste fino");
        hint.setFont(new Font("Monospaced", Font.PLAIN, 10));
        hint.setForeground(new Color(45, 65, 110));
        hint.setHorizontalAlignment(SwingConstants.RIGHT);

        f.add(statusLbl, BorderLayout.WEST);
        f.add(hint,      BorderLayout.EAST);
        return f;
    }

    /* ── API pública para el controlador ─────────────────── */

    /**
     * Actualiza todos los labels de lectura y la barra de estado.
     * Debe llamarse desde el EDT.
     */
    public void updateLabels(float temperature, float humidity, float heatIndex,
                              int messagesSent, boolean connected, String host, int port) {
        Color tc = SensorUtils.tempColor(temperature);
        tempValLbl.setText(String.format("%.1f°C", temperature));
        tempValLbl.setForeground(tc);
        humValLbl.setText(String.format("%.1f%%", humidity));
        humValLbl.setForeground(HUMID);
        heatIdxLbl.setText(String.format("%.1f°C", heatIndex));
        heatIdxLbl.setForeground(SensorUtils.tempColor(heatIndex));
        msgCountLbl.setText(String.valueOf(messagesSent));
        statusLbl.setText(String.format(
                "T=%.1f°C  H=%.1f%%  HI=%.1f°C  |  %s",
                temperature, humidity, heatIndex,
                connected ? "Enviando a " + host + ":" + port : "Desconectado"));
    }

    /** Actualiza la vista al estado "conectado". */
    public void showConnected(String host, int port, int intervalSec) {
        connectBtn.setText("DESCONECTAR");
        connectBtn.setForeground(HOT);
        connectBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(HOT.darker(), 1),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        connLbl.setText("● CONECTADO — " + host + ":" + port);
        connLbl.setForeground(ACCENT);
        connLbl.setBackground(new Color(8, 50, 35));
        statusLbl.setText("Conectado · Enviando cada " + intervalSec + "s");
    }

    /** Actualiza la vista al estado "desconectado". */
    public void showDisconnected() {
        connectBtn.setText("CONECTAR");
        connectBtn.setForeground(ACCENT);
        connectBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ACCENT.darker(), 1),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        connLbl.setText("● DESCONECTADO");
        connLbl.setForeground(HOT);
        connLbl.setBackground(new Color(60, 12, 12));
        statusLbl.setText("Desconectado. Presiona CONECTAR para enviar datos.");
    }
}
