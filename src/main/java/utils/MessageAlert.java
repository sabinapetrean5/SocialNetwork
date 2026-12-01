
package utils;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

import java.util.Optional;

/**
 * Utility class for displaying JavaFX alert dialogs.
 *
 * <p>Provides reusable methods for error, information,
 * warning and confirmation messages.</p>
 */
public final class MessageAlert {

    /**
     * Prevents instantiation of this utility class.
     */
    private MessageAlert() {
    }

    /**
     * Displays an error message.
     *
     * @param message the error description
     */
    public static void showError(String message) {
        showAlert(
                Alert.AlertType.ERROR,
                "Error",
                message
        );
    }

    /**
     * Displays an informational message.
     *
     * @param message the information to display
     */
    public static void showInformation(String message) {
        showAlert(
                Alert.AlertType.INFORMATION,
                "Information",
                message
        );
    }

    /**
     * Displays a warning message.
     *
     * @param message the warning description
     */
    public static void showWarning(String message) {
        showAlert(
                Alert.AlertType.WARNING,
                "Warning",
                message
        );
    }

    /**
     * Displays a confirmation dialog.
     *
     * @param message the confirmation question
     * @return true if the user confirms, false otherwise
     */
    public static boolean showConfirmation(String message) {

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);

        alert.setTitle("Confirmation");
        alert.setHeaderText(null);
        alert.setContentText(message);

        Optional<ButtonType> result = alert.showAndWait();

        return result.isPresent()
                && result.get() == ButtonType.OK;
    }

    /**
     * Displays an alert of the specified type.
     *
     * @param type the alert type
     * @param title the dialog title
     * @param message the message to display
     */
    private static void showAlert(
            Alert.AlertType type,
            String title,
            String message) {

        Alert alert = new Alert(type);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(
                message == null || message.isBlank()
                        ? "An unexpected error occurred."
                        : message
        );

        alert.showAndWait();
    }
}
