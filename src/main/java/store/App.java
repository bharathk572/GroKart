package store;

import com.formdev.flatlaf.FlatLightLaf;
import javax.swing.*;
import store.ui.StoreWindow;

public final class App {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            try {
                new StoreWindow(new Database("GROCERY_DB_")).open();
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Database configuration", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
