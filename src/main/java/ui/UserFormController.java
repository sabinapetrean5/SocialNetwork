
package ui;

import domain.User;
import exceptions.RepositoryException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import service.UserService;
import utils.MessageAlert;
import validation.ValidationException;

/**
 * Controls the form used to add or edit a user.
 *
 * <p>Validates user input and delegates persistence
 * operations to UserService.</p>
 */
public class UserFormController {

    @FXML
    private Label formTitle;

    @FXML
    private TextField firstNameField;

    @FXML
    private TextField lastNameField;

    private UserService userService;

    private User selectedUser;

    private boolean saved = false;

    /**
     * Initializes the form for adding or editing a user.
     *
     * @param userService service managing users
     * @param user user to edit, or null when adding
     */
    public void setData(UserService userService, User user) {

        if (userService == null) {
            throw new IllegalArgumentException(
                    "User service cannot be null."
            );
        }

        this.userService = userService;
        this.selectedUser = user;
        this.saved = false;

        if (user == null) {
            formTitle.setText("Add User");
            firstNameField.clear();
            lastNameField.clear();
        } else {
            formTitle.setText("Edit User");
            firstNameField.setText(user.getFirstName());
            lastNameField.setText(user.getLastName());
        }
    }

    /**
     * Saves the new or modified user.
     *
     * <p>The form closes only when the operation succeeds.</p>
     */
    @FXML
    private void handleSave() {

        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();

        if (firstName.isEmpty() || lastName.isEmpty()) {
            MessageAlert.showError(
                    "First name and last name are required."
            );
            return;
        }

        try {
            if (selectedUser == null) {

                userService.addUser(firstName, lastName);

            } else {

                boolean updated = userService.updateUser(
                        firstName,
                        lastName,
                        selectedUser.getId()
                );

                if (!updated) {
                    MessageAlert.showError(
                            "The selected user no longer exists."
                    );
                    return;
                }
            }

            saved = true;
            closeWindow();

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Closes the form without saving changes.
     */
    @FXML
    private void handleCancel() {
        closeWindow();
    }

    /**
     * Indicates whether the save operation succeeded.
     *
     * @return true if the user was saved
     */
    public boolean isSaved() {
        return saved;
    }

    /**
     * Closes the current form window.
     */
    private void closeWindow() {

        Stage stage = (Stage)
                firstNameField.getScene().getWindow();

        stage.close();
    }
}
