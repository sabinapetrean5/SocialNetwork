
package ui;

import domain.User;
import exceptions.RepositoryException;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import service.FriendshipService;
import utils.MessageAlert;
import utils.observer.Observer;
import utils.paging.Page;
import utils.paging.PageRequest;
import validation.ValidationException;

import java.util.ArrayList;
import java.util.List;

/**
 * Controls the paginated friendship view for the selected user.
 *
 * <p>Observes FriendshipService and refreshes the table
 * whenever friendship data changes.</p>
 */
public class FriendshipController implements Observer {

    @FXML
    private TableView<User> friendshipsTable;

    @FXML
    private TableColumn<User, Long> firstUserColumn;

    @FXML
    private TableColumn<User, String> secondUserColumn;

    @FXML
    private TableColumn<User, String> dateColumn;

    @FXML
    private Label currentUserLabel;

    @FXML
    private Label pageLabel;

    @FXML
    private Button previousButton;

    @FXML
    private Button nextButton;

    private FriendshipService friendshipService;

    private User currentUser;

    private final ObservableList<User> friends =
            FXCollections.observableArrayList();

    private int pageNumber = 0;

    private static final int PAGE_SIZE = 5;

    private int totalPages = 1;

    /**
     * Initializes the friend table and pagination controls.
     */
    @FXML
    private void initialize() {

        firstUserColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getId()
                )
        );

        secondUserColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getFirstName()
                                + " "
                                + data.getValue().getLastName()
                )
        );

        dateColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper("Friend")
        );

        friendshipsTable.setItems(friends);

        clearView();
    }

    /**
     * Sets the friendship service and registers this controller
     * as an observer.
     *
     * @param friendshipService service managing friendships
     */
    public void setFriendshipService(
            FriendshipService friendshipService) {

        if (friendshipService == null) {
            throw new IllegalArgumentException(
                    "Friendship service cannot be null."
            );
        }

        if (this.friendshipService != null) {
            this.friendshipService.removeObserver(this);
        }

        this.friendshipService = friendshipService;
        this.friendshipService.addObserver(this);

        loadPage();
    }

    /**
     * Sets the user whose friends should be displayed.
     *
     * @param user selected user or null
     */
    public void setCurrentUser(User user) {

        boolean changed =
                currentUser == null
                        ? user != null
                        : user == null
                        || !currentUser.getId().equals(user.getId());

        currentUser = user;

        if (changed) {
            pageNumber = 0;
        }

        loadPage();
    }

    /**
     * Refreshes the table after friendship data changes.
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
     * Loads the current page of friends.
     */
    private void loadPage() {

        if (currentUser == null || friendshipService == null) {
            clearView();
            return;
        }

        try {
            currentUserLabel.setText(
                    "Friends of "
                            + currentUser.getFirstName()
                            + " "
                            + currentUser.getLastName()
            );

            Page<User> page =
                    friendshipService.getFriendsOnPage(
                            currentUser.getId(),
                            new PageRequest(
                                    pageNumber,
                                    PAGE_SIZE
                            )
                    );

            int totalFriends =
                    page.getTotalNumberOfElements();

            totalPages = Math.max(
                    1,
                    (totalFriends + PAGE_SIZE - 1) / PAGE_SIZE
            );

            if (pageNumber >= totalPages) {

                pageNumber = totalPages - 1;

                page = friendshipService.getFriendsOnPage(
                        currentUser.getId(),
                        new PageRequest(
                                pageNumber,
                                PAGE_SIZE
                        )
                );
            }

            List<User> loadedFriends = new ArrayList<>();

            page.getElements().forEach(loadedFriends::add);

            friends.setAll(loadedFriends);

            pageLabel.setText(
                    "Pagina " + (pageNumber + 1)
                            + " din " + totalPages
            );

            previousButton.setDisable(pageNumber == 0);

            nextButton.setDisable(
                    pageNumber >= totalPages - 1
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
     * Clears the view when no user is selected.
     */
    private void clearView() {

        friends.clear();

        pageNumber = 0;
        totalPages = 1;

        if (currentUserLabel != null) {
            currentUserLabel.setText(
                    "Select a user in the Users tab."
            );
        }

        if (pageLabel != null) {
            pageLabel.setText("Pagina 1 din 1");
        }

        if (previousButton != null) {
            previousButton.setDisable(true);
        }

        if (nextButton != null) {
            nextButton.setDisable(true);
        }
    }

    /**
     * Navigates to the previous page.
     */
    @FXML
    private void handlePrevious() {

        if (currentUser != null && pageNumber > 0) {
            pageNumber--;
            loadPage();
        }
    }

    /**
     * Navigates to the next page.
     */
    @FXML
    private void handleNext() {

        if (currentUser != null
                && pageNumber < totalPages - 1) {

            pageNumber++;
            loadPage();
        }
    }
}
