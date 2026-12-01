
package ui;

import domain.User;
import exceptions.RepositoryException;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Modality;
import javafx.stage.Stage;
import service.UserService;
import utils.MessageAlert;
import utils.observer.Observer;
import utils.paging.Page;
import utils.paging.PageRequest;
import validation.ValidationException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Controls the user table, pagination and CRUD operations.
 *
 * <p>Observes UserService and informs the main controller
 * when the current user selection changes.</p>
 */
public class UserController implements Observer {

    @FXML
    private TableView<User> usersTable;

    @FXML
    private TableColumn<User, Long> idColumn;

    @FXML
    private TableColumn<User, String> firstNameColumn;

    @FXML
    private TableColumn<User, String> lastNameColumn;

    @FXML
    private Label pageLabel;

    @FXML
    private Button previousButton;

    @FXML
    private Button nextButton;

    private UserService userService;

    private Consumer<User> selectionListener;

    private final ObservableList<User> users =
            FXCollections.observableArrayList();

    private int pageNumber = 0;

    private static final int PAGE_SIZE = 5;

    private int totalPages = 1;

    private boolean loadingPage = false;

    /**
     * Initializes the table columns and selection listener.
     */
    @FXML
    private void initialize() {

        idColumn.setCellValueFactory(
                new PropertyValueFactory<>("id")
        );

        firstNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("firstName")
        );

        lastNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("lastName")
        );

        usersTable.setItems(users);

        usersTable.getSelectionModel()
                .selectedItemProperty()
                .addListener((observable, oldUser, newUser) -> {

                    if (!loadingPage) {
                        notifySelectionChanged(newUser);
                    }
                });
    }

    /**
     * Sets the user service and registers this controller
     * as an observer.
     *
     * @param userService service managing users
     */
    public void setUserService(UserService userService) {

        if (userService == null) {
            throw new IllegalArgumentException(
                    "User service cannot be null."
            );
        }

        if (this.userService != null) {
            this.userService.removeObserver(this);
        }

        this.userService = userService;
        this.userService.addObserver(this);

        loadPage();
    }

    /**
     * Registers a callback for user selection changes.
     *
     * @param listener callback receiving the selected user
     */
    public void setSelectionListener(
            Consumer<User> listener) {

        this.selectionListener = listener;

        notifySelectionChanged(getSelectedUser());
    }

    /**
     * Returns the currently selected user.
     *
     * @return selected user or null
     */
    public User getSelectedUser() {

        return usersTable.getSelectionModel()
                .getSelectedItem();
    }

    /**
     * Notifies the main controller about the selected user.
     *
     * @param user selected user or null
     */
    private void notifySelectionChanged(User user) {

        if (selectionListener != null) {
            selectionListener.accept(user);
        }
    }

    /**
     * Refreshes the table after user data changes.
     */
    @Override
    public void update() {

        if (Platform.isFxApplicationThread()) {
            loadPage();
        } else {
            Platform.runLater(this::loadPage);
        }
    }

    /**
     * Loads the current page and preserves the selected
     * user when possible.
     */
    private void loadPage() {

        if (userService == null) {
            return;
        }

        try {
            User selectedUser = getSelectedUser();

            Long selectedId = selectedUser == null
                    ? null
                    : selectedUser.getId();

            Page<User> page =
                    userService.getUsersOnPage(
                            new PageRequest(
                                    pageNumber,
                                    PAGE_SIZE
                            )
                    );

            int totalUsers =
                    page.getTotalNumberOfElements();

            totalPages = Math.max(
                    1,
                    (totalUsers + PAGE_SIZE - 1) / PAGE_SIZE
            );

            if (pageNumber >= totalPages) {

                pageNumber = totalPages - 1;

                page = userService.getUsersOnPage(
                        new PageRequest(
                                pageNumber,
                                PAGE_SIZE
                        )
                );
            }

            List<User> loadedUsers = new ArrayList<>();

            page.getElements().forEach(loadedUsers::add);

            User userToSelect = null;

            if (selectedId != null) {

                for (User user : loadedUsers) {

                    if (selectedId.equals(user.getId())) {
                        userToSelect = user;
                        break;
                    }
                }
            }

            loadingPage = true;

            try {
                users.setAll(loadedUsers);

                if (userToSelect != null) {
                    usersTable.getSelectionModel()
                            .select(userToSelect);
                } else {
                    usersTable.getSelectionModel()
                            .clearSelection();
                }

            } finally {
                loadingPage = false;
            }

            pageLabel.setText(
                    "Pagina " + (pageNumber + 1)
                            + " din " + totalPages
            );

            previousButton.setDisable(
                    pageNumber == 0
            );

            nextButton.setDisable(
                    pageNumber >= totalPages - 1
            );

            notifySelectionChanged(getSelectedUser());

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());

        } catch (UnsupportedOperationException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Opens the form for adding a user.
     */
    @FXML
    private void handleAdd() {
        openUserForm(null);
    }

    /**
     * Opens the form for editing the selected user.
     */
    @FXML
    private void handleEdit() {

        User selectedUser = getSelectedUser();

        if (selectedUser == null) {

            MessageAlert.showError(
                    "Please select a user to edit."
            );

            return;
        }

        openUserForm(selectedUser);
    }

    /**
     * Deletes the selected user after confirmation.
     */
    @FXML
    private void handleDelete() {

        User selectedUser = getSelectedUser();

        if (selectedUser == null) {

            MessageAlert.showError(
                    "Please select a user to delete."
            );

            return;
        }

        boolean confirmed =
                MessageAlert.showConfirmation(
                        "Are you sure you want to delete "
                                + selectedUser.getFirstName()
                                + " "
                                + selectedUser.getLastName()
                                + "?"
                );

        if (!confirmed) {
            return;
        }

        try {
            userService.deleteUser(
                    selectedUser.getId()
            );

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Opens a modal window for adding or editing a user.
     *
     * @param user user to edit, or null when adding
     */
    private void openUserForm(User user) {

        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/views/user-form.fxml"
                    )
            );

            Parent root = loader.load();

            UserFormController controller =
                    loader.getController();

            controller.setData(
                    userService,
                    user
            );

            Stage stage = new Stage();

            stage.setTitle(
                    user == null
                            ? "Add User"
                            : "Edit User"
            );

            stage.initModality(
                    Modality.APPLICATION_MODAL
            );

            stage.initOwner(
                    usersTable.getScene().getWindow()
            );

            stage.setScene(new Scene(root));
            stage.setResizable(false);
            stage.showAndWait();

        } catch (IOException e) {

            MessageAlert.showError(
                    "Could not open user form: "
                            + e.getMessage()
            );

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Navigates to the previous page.
     */
    @FXML
    private void handlePrevious() {

        if (pageNumber > 0) {
            pageNumber--;
            loadPage();
        }
    }

    /**
     * Navigates to the next page.
     */
    @FXML
    private void handleNext() {

        if (pageNumber < totalPages - 1) {
            pageNumber++;
            loadPage();
        }
    }
}
