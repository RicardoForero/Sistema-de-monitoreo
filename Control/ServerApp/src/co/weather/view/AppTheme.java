package co.weather.view;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

import static co.weather.model.AppConfig.*;

/**
 * Métodos de estilo reutilizables para la interfaz gráfica.
 * Capa: Vista
 */
public class AppTheme {

    private AppTheme() {}

    /** Aplica el estilo oscuro personalizado a una barra de desplazamiento. */
    public static void styleScrollBar(JScrollBar sb) {
        sb.setBackground(C_BG0);
        sb.setForeground(new Color(40, 65, 120));
        sb.setPreferredSize(new Dimension(6, 6));
        sb.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                thumbColor           = new Color(50, 80, 140);
                trackColor           = C_BG0;
                thumbHighlightColor  = new Color(70, 110, 190);
                thumbDarkShadowColor = C_BG0;
                thumbLightShadowColor= C_BG0;
            }
            @Override protected JButton createDecreaseButton(int o) { return zeroBtn(); }
            @Override protected JButton createIncreaseButton(int o) { return zeroBtn(); }
            private JButton zeroBtn() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
    }

    /**
     * Crea un grupo "valor + etiqueta" para el header de estadísticas.
     * @return el JLabel del valor (para actualizarlo después)
     */
    public static JLabel makeStatLabel(String value, String label) {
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
}
