
package ui;

import domain.FriendRequest;
import domain.Friendship;
import domain.User;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.Repository;
import repository.factory.RepositoryFactory;
import service.FriendRequestService;
import service.ReportService;
import service.FriendshipService;
import service.UserService;
import utils.Tuple;
import validation.FriendshipValidator;
import validation.UserValidator;
import validation.ValidationException;
import validation.Validator;

import java.io.IOException;
import java.util.stream.IntStream;

/**
 * Entry point for the JavaFX graphical application.
 *
 * <p>Creates repositories and services, connects observers,
 * and initializes the main application window.</p>
 */
public class StartApplication extends Application {

    /**
     * Initializes the application and displays its main window.
     *
     * @param primaryStage the primary JavaFX stage
     * @throws IOException if the FXML interface cannot be loaded
     */
    @Override
    public void start(Stage primaryStage) throws IOException {

        UserValidator userValidator = new UserValidator();

        Validator<User> nameNoDigitsValidator = entity -> {

            String firstName = entity.getFirstName();
            String lastName = entity.getLastName();

            IntStream firstNameDigits = firstName.chars();
            IntStream lastNameDigits = lastName.chars();

            if (firstNameDigits.anyMatch(Character::isDigit)
                    || lastNameDigits.anyMatch(Character::isDigit)) {

                throw new ValidationException(
                        "The name cannot contain digits."
                );
            }
        };

        Validator<User> combinedValidator =
                userValidator.andThen(nameNoDigitsValidator);

        FriendshipValidator friendshipValidator =
                new FriendshipValidator();

        RepositoryFactory factory = new RepositoryFactory();

        // Create repositories.
        Repository<Long, User> userRepository =
                factory.createUserRepository(combinedValidator);

        Repository<Tuple<Long, Long>, Friendship> friendshipRepository =
                factory.createFriendshipRepository(friendshipValidator);

        Repository<Long, FriendRequest> friendRequestRepository =
                factory.createFriendRequestRepository();

        // Create services.
        UserService userService =
                new UserService(userRepository);

        FriendshipService friendshipService =
                new FriendshipService(
                        friendshipRepository,
                        userService,
                        friendshipValidator
                );

        FriendRequestService friendRequestService =
                new FriendRequestService(
                        friendRequestRepository,
                        friendshipRepository,
                        userService,
                        friendshipService
                );

        ReportService reportService = new ReportService(
                userRepository, friendshipRepository, friendRequestRepository);

        /*
         * Refresh friendship and friend request views when
         * user data changes, including cascading deletions.
         */
        userService.addObserver(
                friendshipService::notifyObservers
        );

        userService.addObserver(
                friendRequestService::notifyObservers
        );

        // Load the main JavaFX interface.
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/views/main-view.fxml")
        );

        Parent root = loader.load();

        // Initialize controllers through MainController.
        MainController controller = loader.getController();

        controller.setServices(
                userService,
                friendshipService,
                friendRequestService
        );
        controller.setReportService(reportService);

        Scene scene = new Scene(root);

        primaryStage.setTitle("Social Network");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    /**
     * Launches the JavaFX application.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
