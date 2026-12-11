
package ui;

import domain.User;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;
import service.ReportService;
import utils.MessageAlert;

import java.io.IOException;
import service.FriendRequestService;
import service.FriendshipService;
import service.UserService;

/**
 * Coordinates the controllers included in the main window.
 *
 * <p>Maintains the currently selected user and coordinates
 * user, friendship and friend request operations.</p>
 */
public class MainController {

    @FXML
    private UserController usersViewController;

    @FXML
    private FriendshipController friendshipsViewController;

    @FXML
    private FriendRequestController friendRequestsViewController;

    private User currentUser;
    private ReportService reportService;

    /**
     * Injects the service used by the reports window.
     *
     * @param reportService the report service
     */
    public void setReportService(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * Opens the reports window for the currently selected user.
     * The global ranking remains available even without a selection.
     */
    @FXML
    private void onReports() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/views/reports-view.fxml"));
            Parent root = loader.load();
            ReportController controller = loader.getController();
            controller.setContext(reportService, currentUser);
            Stage stage = new Stage();
            stage.setTitle("Social Network - Reports");
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(root));
            stage.showAndWait();
        } catch (IOException | RuntimeException e) {
            MessageAlert.showError("Could not open reports: " + e.getMessage());
        }
    }

    /**
     * Initializes the application controllers and their services.
     *
     * @param userService service for managing users
     * @param friendshipService service for managing friendships
     * @param friendRequestService service for managing friend requests
     */
    public void setServices(
            UserService userService,
            FriendshipService friendshipService,
            FriendRequestService friendRequestService) {

        if (userService == null
                || friendshipService == null
                || friendRequestService == null) {

            throw new IllegalArgumentException(
                    "Application services cannot be null."
            );
        }

        // Initialize the friendship controller.
        friendshipsViewController.setFriendshipService(
                friendshipService
        );

        // Initialize the friend request controller.
        friendRequestsViewController.setFriendRequestService(
                friendRequestService
        );

        // Register the current user selection listener.
        usersViewController.setSelectionListener(
                this::setCurrentUser
        );

        // Initialize the user controller.
        usersViewController.setUserService(userService);
    }

    /**
     * Changes the current user and informs dependent controllers.
     *
     * @param user the selected user, or null if no user is selected
     */
    private void setCurrentUser(User user) {

        currentUser = user;

        friendshipsViewController.setCurrentUser(currentUser);

        friendRequestsViewController.setCurrentUser(currentUser);
    }

    /**
     * Returns the currently selected user.
     *
     * @return the current user, or null if none is selected
     */
    public User getCurrentUser() {
        return currentUser;
    }
}
