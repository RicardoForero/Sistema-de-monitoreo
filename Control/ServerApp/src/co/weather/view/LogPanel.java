package co.weather.view;

import javax.swing.*;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import static co.weather.model.AppConfig.*;

/**
 * Panel lateral que muestra el registro de eventos del servidor.
 * Capa: Vista
 */
public class LogPanel extends JPanel {

    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> list;

    public LogPanel() {
        setLayout(new BorderLayout(0, 0));
        setBackground(C_BG1);
        setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, C_BORDER));

        JLabel title = new JLabel("  REGISTRO DE EVENTOS");
        title.setFont(new Font("Monospaced", Font.BOLD, 10));
        title.setForeground(C_MUTED);
        title.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, C_BORDER),
                BorderFactory.createEmptyBorder(8, 0, 8, 0)));
        title.setBackground(C_BG1);
        title.setOpaque(true);

        list = new JList<>(model);
        list.setBackground(C_BG1);
        list.setForeground(C_MUTED);
        list.setFont(new Font("Monospaced", Font.PLAIN, 10));
        list.setFixedCellHeight(18);
        list.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        list.setCellRenderer(new LogCellRenderer());

        JScrollPane lsp = new JScrollPane(list);
        lsp.setBorder(BorderFactory.createEmptyBorder());
        lsp.setBackground(C_BG1);
        lsp.getViewport().setBackground(C_BG1);
        AppTheme.styleScrollBar(lsp.getVerticalScrollBar());

        add(title, BorderLayout.NORTH);
        add(lsp,   BorderLayout.CENTER);
    }

    /** Añade una entrada al log con timestamp. El color es visual pero el modelo
     *  guarda solo el texto; el renderer lo colorea según el contenido. */
    public void addEntry(String msg, Color ignoredColor) {
        SwingUtilities.invokeLater(() -> {
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            model.add(0, time + "  " + msg);
            if (model.size() > 200) model.remove(model.size() - 1);
        });
    }

    /* ── Renderer ─────────────────────────────────────────── */
    private class LogCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> l, Object v,
                int i, boolean sel, boolean foc) {
            JLabel lbl = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foc);
            String s   = v.toString();
            lbl.setBackground(i % 2 == 0 ? C_BG1 : new Color(14, 22, 46));
            lbl.setForeground(s.contains("✓") || s.contains("+") ? C_ACCENT
                    : s.contains("✗") || s.contains("!") ? C_HOT
                    : C_MUTED);
            lbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
            lbl.setBorder(BorderFactory.createEmptyBorder(1, 6, 1, 6));
            return lbl;
        }
    }
}
