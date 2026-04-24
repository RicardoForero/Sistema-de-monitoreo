package co.edu.uptc.presenter;

import co.edu.uptc.presenter.SimulatorController;
import co.edu.uptc.model.SimulatorState;
import co.edu.uptc.view.MainView;

import javax.swing.*;

/**
 * ╔══════════════════════════════════════════════════════════╗
 * ║   ESP32 DHT11 Client Simulator  (MVC)                  ║
 * ║   Simulador interactivo con controles de mouse          ║
 * ╠══════════════════════════════════════════════════════════╣
 * ║  Compilar : javac -d out -sourcepath . Main.java        ║
 * ║  Ejecutar : java -cp out Main                           ║
 * ╚══════════════════════════════════════════════════════════╝
 *
 *  Arquitectura MVC:
 *  ┌──────────────────┐    ┌────────────────────┐    ┌──────────────────────┐
 *  │     Modelo       │◄───│    Controlador     │───►│       Vista          │
 *  │ SimulatorState   │    │SimulatorController │    │ MainView             │
 *  │ AppConfig        │    │                    │    │ DragKnob             │
 *  └──────────────────┘    └────────────────────┘    │ VSlider              │
 *                                                    │ XYPad                │
 *  Utilidades:                                       │ WeatherPreview       │
 *  └── util/SensorUtils  — cálculos y colores       │ LogArea              │
 *                                                    │ AppTheme             │
 *                                                    └──────────────────────┘
 *
 *  Controles:
 *   · Knob de temperatura : arrastrar arriba/abajo o scroll
 *   · Knob de humedad     : arrastrar arriba/abajo o scroll
 *   · Panel XY            : mover cursor = temp(X) + hum(Y)
 *   · Sliders laterales   : clic + arrastre
 *   · Botón conectar      : envía JSON al servidor TCP
 */
public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            // 1. Modelo
            SimulatorState state = new SimulatorState();

            // 2. Vista
            MainView view = new MainView(state);

            // 3. Controlador
            SimulatorController controller = new SimulatorController(state, view);
            controller.init();

            // 4. Mostrar ventana
            view.setVisible(true);
        });
    }
}
