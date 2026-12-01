
import demo.UserSearchDemo;
import domain.Friendship;
import domain.User;
import repository.Repository;
import repository.factory.RepositoryFactory;
import service.CommunityService;
import service.FriendshipService;
import service.UserService;
import ui.ConsoleUI;
import utils.Tuple;
import validation.FriendshipValidator;
import validation.UserValidator;
import validation.ValidationException;
import validation.Validator;
import exceptions.RepositoryException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.stream.IntStream;

/**
 * Application entry point.
 *
 * <p>Initializes validators, repositories, services,
 * and the console user interface.</p>
 *
 * <p>Demonstrates lambda-based validation and method references.</p>
 */
public class Main {

    /**
     * Loads the page size from the application configuration.
     *
     * @return the configured number of elements per page
     * @throws IllegalArgumentException if the property is missing
     *         or does not contain a positive integer
     * @throws IllegalStateException if the configuration cannot be loaded
     */
    private static int loadPageSize() {
        Properties properties = new Properties();

        try (InputStream input = Main.class.getClassLoader()
                .getResourceAsStream("config.properties")) {

            if (input == null) {
                throw new IllegalStateException(
                        "Configuration file config.properties was not found."
                );
            }

            properties.load(input);

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Could not load configuration: " + e.getMessage(), e
            );
        }

        String value = properties.getProperty("page.size");

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Missing configuration property: page.size"
            );
        }

        try {
            int pageSize = Integer.parseInt(value.trim());

            if (pageSize <= 0) {
                throw new IllegalArgumentException(
                        "page.size must be greater than zero."
                );
            }

            return pageSize;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "page.size must be a valid integer.", e
            );
        }
    }

    /**
     * Creates repositories through the factory
     * and starts the console user interface.
     *
     * @param args command-line arguments; not used
     */
    public static void main(String[] args) {

        try {
            UserValidator userValidator = new UserValidator();

            Validator<User> nameNoDigitsValidator = entity -> {
                String firstName = entity.getFirstName();
                String lastName = entity.getLastName();

                IntStream firstNameDigits = firstName.chars();
                IntStream lastNameDigits = lastName.chars();

                if (firstNameDigits.anyMatch(Character::isDigit)
                        || lastNameDigits.anyMatch(Character::isDigit)) {
                    throw new ValidationException(
                            "The name cannot contain digits\n"
                    );
                }
            };

            Validator<User> combinedValidator =
                    userValidator.andThen(nameNoDigitsValidator);

            FriendshipValidator friendshipValidator =
                    new FriendshipValidator();

            RepositoryFactory factory = new RepositoryFactory();

            Repository<Long, User> userRepository =
                    factory.createUserRepository(combinedValidator);

            UserSearchDemo.demonstrateSearchCriteria(userRepository);

            Repository<Tuple<Long, Long>, Friendship> friendshipRepository =
                    factory.createFriendshipRepository(friendshipValidator);

            UserService userService =
                    new UserService(userRepository);

            FriendshipService friendshipService =
                    new FriendshipService(
                            friendshipRepository,
                            userService,
                            friendshipValidator
                    );

            CommunityService communityService =
                    new CommunityService(
                            userService,
                            friendshipService
                    );

            int pageSize = loadPageSize();

            ConsoleUI ui = new ConsoleUI(
                    userService,
                    friendshipService,
                    communityService,
                    factory.getRepositoryType(),
                    pageSize
            );

            ui.run();

        } catch (RepositoryException e) {
            System.out.println(
                    "Persistence error: " + e.getMessage()
            );
        }
    }
}
