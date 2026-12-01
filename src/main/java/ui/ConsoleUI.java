
package ui;

import domain.User;
import exceptions.RepositoryException;
import repository.factory.RepositoryType;
import service.CommunityService;
import service.FriendshipService;
import service.UserService;
import utils.paging.Page;
import utils.paging.PageRequest;
import validation.ValidationException;

import java.util.List;
import java.util.Objects;
import java.util.Scanner;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Console user interface for the social network.
 *
 * <p>Provides user management, friendship management,
 * community analysis and pagination.</p>
 */
public class ConsoleUI {

    private final UserService userService;
    private final FriendshipService friendshipService;
    private final CommunityService communityService;
    private final Scanner scanner;
    private final RepositoryType repositoryType;
    private final int pageSize;

    /**
     * Creates the console user interface.
     *
     * @param userService service for user operations
     * @param friendshipService service for friendship operations
     * @param communityService service for community operations
     * @param repositoryType configured persistence type
     * @param pageSize number of elements displayed per page
     * @throws IllegalArgumentException if pageSize is not positive
     */
    public ConsoleUI(
            UserService userService,
            FriendshipService friendshipService,
            CommunityService communityService,
            RepositoryType repositoryType,
            int pageSize) {

        if (pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page size must be greater than zero."
            );
        }

        this.userService = Objects.requireNonNull(userService);
        this.friendshipService = Objects.requireNonNull(friendshipService);
        this.communityService = Objects.requireNonNull(communityService);
        this.repositoryType = Objects.requireNonNull(repositoryType);
        this.pageSize = pageSize;
        this.scanner = new Scanner(System.in);
    }

    /**
     * Runs the console menu and handles application errors.
     */
    public void run() {
        boolean running = true;

        while (running) {
            printMenu();

            System.out.print("Choose an option: ");
            String option = scanner.nextLine().trim();

            try {
                switch (option) {
                    case "1":
                        displayUsers();
                        break;
                    case "2":
                        addUser();
                        break;
                    case "3":
                        removeUser();
                        break;
                    case "4":
                        displayFriendships();
                        break;
                    case "5":
                        addFriend();
                        break;
                    case "6":
                        removeFriend();
                        break;
                    case "7":
                        displayNumberOfCommunities();
                        break;
                    case "8":
                        displayMostSociableCommunity();
                        break;
                    case "9":
                        displayUsersOnPage();
                        break;
                    case "10":
                        displayFriendsOnPage();
                        break;
                    case "0":
                        running = false;
                        System.out.println("Goodbye!");
                        break;
                    default:
                        System.out.println("Invalid option.");
                }

            } catch (NumberFormatException e) {
                System.out.println(
                        "Invalid number. Please enter a numeric ID."
                );

            } catch (ValidationException e) {
                System.out.println(
                        "Validation error: " + e.getMessage()
                );

            } catch (RepositoryException e) {
                System.out.println(
                        "Persistence error: " + e.getMessage()
                );

            } catch (IllegalArgumentException e) {
                System.out.println(
                        "Invalid argument: " + e.getMessage()
                );

            } catch (UnsupportedOperationException e) {
                System.out.println(
                        "Operation unavailable: " + e.getMessage()
                );
            }

            System.out.println();
        }
    }

    /**
     * Displays the available menu options.
     */
    private void printMenu() {
        System.out.println("Social Network Menu");
        System.out.println("1. Display all users");
        System.out.println("2. Add user");
        System.out.println("3. Remove user");
        System.out.println("4. Display all friendships");
        System.out.println("5. Add friendship");
        System.out.println("6. Remove friendship");
        System.out.println("7. Display number of communities");
        System.out.println("8. Display most sociable community");
        System.out.println("9. Display users with pagination");
        System.out.println("10. Display user's friends with pagination");
        System.out.println("0. Exit");
    }

    /**
     * Displays all users in the social network.
     */
    private void displayUsers() {
        System.out.println("Users:");

        List<String> users = StreamSupport.stream(
                        userService.getAllUsers().spliterator(),
                        false
                )
                .map(user -> user.getId() + " - " + user)
                .collect(Collectors.toList());

        if (users.isEmpty()) {
            System.out.println("No users found.");
        } else {
            users.forEach(System.out::println);
        }
    }

    /**
     * Displays users with pagination.
     *
     * <p>Uses the page size configured in config.properties.</p>
     */
    private void displayUsersOnPage() {
        int pageNumber = 0;

        while (true) {
            Page<User> page = userService.getUsersOnPage(
                    new PageRequest(pageNumber, pageSize)
            );

            int totalElements = page.getTotalNumberOfElements();
            int totalPages = (int) (
                    ((long) totalElements + pageSize - 1) / pageSize
            );

            if (totalPages == 0) {
                System.out.println("No users found.");
                return;
            }

            if (pageNumber >= totalPages) {
                pageNumber = totalPages - 1;
                continue;
            }

            System.out.println(
                    "\nUsers - Page " + (pageNumber + 1)
                            + " of " + totalPages + ":"
            );

            for (User user : page.getElements()) {
                System.out.println(
                        user.getId() + " - " + user
                );
            }

            System.out.print(
                    "\n[N] Next | [P] Previous | [Q] Quit: "
            );

            String command = scanner.nextLine()
                    .trim()
                    .toUpperCase();

            switch (command) {
                case "N":
                    if (pageNumber + 1 < totalPages) {
                        pageNumber++;
                    } else {
                        System.out.println(
                                "You are on the last page."
                        );
                    }
                    break;

                case "P":
                    if (pageNumber > 0) {
                        pageNumber--;
                    } else {
                        System.out.println(
                                "You are on the first page."
                        );
                    }
                    break;

                case "Q":
                    return;

                default:
                    System.out.println("Invalid command.");
            }
        }
    }

    /**
     * Displays the friends of a specified user with pagination.
     *
     * <p>Uses the page size configured in config.properties.</p>
     */
    private void displayFriendsOnPage() {
        System.out.print("Enter user ID: ");

        Long userId = Long.parseLong(
                scanner.nextLine().trim()
        );

        int pageNumber = 0;

        while (true) {
            Page<User> page = friendshipService.getFriendsOnPage(
                    userId,
                    new PageRequest(pageNumber, pageSize)
            );

            int totalElements = page.getTotalNumberOfElements();
            int totalPages = (int) (
                    ((long) totalElements + pageSize - 1) / pageSize
            );

            if (totalPages == 0) {
                System.out.println("This user has no friends.");
                return;
            }

            if (pageNumber >= totalPages) {
                pageNumber = totalPages - 1;
                continue;
            }

            System.out.println(
                    "\nFriends of user " + userId
                            + " - Page " + (pageNumber + 1)
                            + " of " + totalPages + ":"
            );

            for (User friend : page.getElements()) {
                System.out.println(
                        friend.getId() + " - " + friend
                );
            }

            System.out.print(
                    "\n[N] Next | [P] Previous | [Q] Quit: "
            );

            String command = scanner.nextLine()
                    .trim()
                    .toUpperCase();

            switch (command) {
                case "N":
                    if (pageNumber + 1 < totalPages) {
                        pageNumber++;
                    } else {
                        System.out.println(
                                "You are on the last page."
                        );
                    }
                    break;

                case "P":
                    if (pageNumber > 0) {
                        pageNumber--;
                    } else {
                        System.out.println(
                                "You are on the first page."
                        );
                    }
                    break;

                case "Q":
                    return;

                default:
                    System.out.println("Invalid command.");
            }
        }
    }

    /**
     * Reads user information and adds a new user.
     */
    private void addUser() {
        Long id = null;

        if (repositoryType != RepositoryType.DATABASE) {
            System.out.print("User ID: ");
            id = Long.parseLong(scanner.nextLine().trim());
        }

        System.out.print("First name: ");
        String firstName = scanner.nextLine().trim();

        System.out.print("Last name: ");
        String lastName = scanner.nextLine().trim();

        if (repositoryType == RepositoryType.DATABASE) {
            User createdUser = userService.addUser(
                    firstName,
                    lastName
            );

            System.out.println(
                    "User added successfully. Generated ID: "
                            + createdUser.getId()
            );

        } else if (userService.addUser(firstName, lastName, id)) {
            System.out.println("User added successfully.");

        } else {
            System.out.println(
                    "A user with this ID already exists."
            );
        }
    }

    /**
     * Removes a user and all associated friendships.
     */
    private void removeUser() {
        System.out.print("User ID to remove: ");

        Long id = Long.parseLong(
                scanner.nextLine().trim()
        );

        userService.findUserById(id).orElseThrow(() ->
                new ValidationException(
                        "User with ID " + id + " does not exist."
                )
        );

        friendshipService.removeFriendshipsOfUser(id);
        userService.deleteUser(id);

        System.out.println("User removed successfully.");
    }

    /**
     * Displays all friendships in the social network.
     */
    private void displayFriendships() {
        System.out.println("Friendships:");

        List<String> friendships = StreamSupport.stream(
                        friendshipService.getAllFriendships().spliterator(),
                        false
                )
                .map(friendship ->
                        friendship.getId().getT1()
                                + " - "
                                + friendship.getId().getT2()
                                + ": "
                                + friendship
                )
                .collect(Collectors.toList());

        if (friendships.isEmpty()) {
            System.out.println("No friendships found.");
        } else {
            friendships.forEach(System.out::println);
        }
    }

    /**
     * Reads two user identifiers and creates a friendship.
     */
    private void addFriend() {
        System.out.print("First user ID: ");

        Long firstUserId = Long.parseLong(
                scanner.nextLine().trim()
        );

        System.out.print("Second user ID: ");

        Long secondUserId = Long.parseLong(
                scanner.nextLine().trim()
        );

        if (friendshipService.addFriend(
                firstUserId,
                secondUserId)) {

            System.out.println("Friendship added successfully.");

        } else {
            System.out.println(
                    "These users are already friends."
            );
        }
    }

    /**
     * Reads two user identifiers and removes their friendship.
     */
    private void removeFriend() {
        System.out.print("First user ID: ");

        Long firstUserId = Long.parseLong(
                scanner.nextLine().trim()
        );

        System.out.print("Second user ID: ");

        Long secondUserId = Long.parseLong(
                scanner.nextLine().trim()
        );

        if (friendshipService.removeFriend(
                firstUserId,
                secondUserId)) {

            System.out.println("Friendship removed successfully.");

        } else {
            System.out.println(
                    "This friendship does not exist."
            );
        }
    }

    /**
     * Displays the number of connected communities.
     */
    private void displayNumberOfCommunities() {
        System.out.println(
                "Number of communities: "
                        + communityService.getNumberOfCommunities()
        );
    }

    /**
     * Displays the most sociable community.
     */
    private void displayMostSociableCommunity() {
        List<User> community =
                communityService.getMostSociableCommunity();

        if (community.isEmpty()) {
            System.out.println(
                    "There are no users in the network."
            );
            return;
        }

        System.out.println("Most sociable community:");

        community.stream()
                .map(user -> user.getId() + " - " + user)
                .forEach(System.out::println);
    }
}
