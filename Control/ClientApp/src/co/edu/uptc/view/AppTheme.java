package co.edu.uptc.view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Fábrica de componentes Swing con el estilo visual oscuro de la aplicación.
 * Capa: Vista
 */
public class AppTheme {

    private AppTheme() {}

    /** Crea un JLabel con fuente monoespaciada y color dado. */
    public static JLabel makeLabel(String text, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Monospaced", Font.PLAIN, size));
        l.setForeground(color);
        return l;
    }

    /** Crea un JTextField con el estilo oscuro de la aplicación. */
    public static JTextField makeTextField(String text, int cols) {
        JTextField tf = new JTextField(text, cols);
        tf.setFont(new Font("Monospaced", Font.PLAIN, 11));
        tf.setBackground(BG2);
        tf.setForeground(TEXT);
        tf.setCaretColor(ACCENT);
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(4, 6, 4, 6)));
        return tf;
    }

    /** Aplica el estilo de botón oscuro con efecto hover. */
    public static void styleButton(JButton btn, Color fg, Color bg) {
        btn.setFont(new Font("Monospaced", Font.BOLD, 11));
        btn.setForeground(fg);
        btn.setBackground(bg);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(fg.darker(), 1),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                btn.setBackground(fg.darker());
                btn.setForeground(TEXT);
            }
            @Override public void mouseExited(MouseEvent e) {
                btn.setBackground(bg);
                btn.setForeground(fg);
            }
        });
    }

    /**
     * Crea una fila de estadística (etiqueta + valor) y la agrega al panel padre.
     * @return el JLabel del valor para actualizarlo posteriormente.
     */
    public static JLabel makeStatRow(JPanel parent, String label, String initial) {
        JPanel row = new JPanel(new BorderLayout(0, 0));
        row.setBackground(BG2);
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Monospaced", Font.PLAIN, 9));
        lbl.setForeground(MUTED);
        JLabel val = new JLabel(initial);
        val.setFont(new Font("Monospaced", Font.BOLD, 14));
        val.setForeground(TEXT);
        val.setHorizontalAlignment(SwingConstants.RIGHT);
        row.add(lbl, BorderLayout.WEST);
        row.add(val, BorderLayout.EAST);
        parent.add(row);
        return val;
    }
}
