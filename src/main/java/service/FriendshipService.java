
package service;

import domain.Friendship;
import domain.User;
import repository.Repository;
import repository.database.FriendshipDbRepository;
import utils.Tuple;
import utils.observer.Observable;
import utils.observer.Observer;
import utils.paging.Page;
import utils.paging.Pageable;
import validation.FriendshipValidator;
import validation.ValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Provides operations for managing friendships between users.
 *
 * <p>Implements Observable to notify registered observers
 * whenever friendship data changes.</p>
 */
public class FriendshipService implements Observable {

    private final Repository<Tuple<Long, Long>, Friendship> friendshipRepository;
    private final UserService userService;
    private final FriendshipValidator friendshipValidator;

    private final List<Observer> observers = new ArrayList<>();

    /**
     * Creates a friendship service with the required dependencies.
     *
     * @param friendshipRepository the repository used to manage friendships
     * @param userService the service used to access users
     * @param friendshipValidator the validator used to validate friendships
     */
    public FriendshipService(
            Repository<Tuple<Long, Long>, Friendship> friendshipRepository,
            UserService userService,
            FriendshipValidator friendshipValidator) {

        this.friendshipRepository = friendshipRepository;
        this.userService = userService;
        this.friendshipValidator = friendshipValidator;
    }

    /**
     * Registers an observer.
     *
     * @param observer the observer to register
     */
    @Override
    public void addObserver(Observer observer) {
        if (observer == null) {
            throw new IllegalArgumentException(
                    "Observer cannot be null."
            );
        }

        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    /**
     * Removes a registered observer.
     *
     * @param observer the observer to remove
     */
    @Override
    public void removeObserver(Observer observer) {
        observers.remove(observer);
    }

    /**
     * Notifies all registered observers.
     */
    @Override
    public void notifyObservers() {
        for (Observer observer : List.copyOf(observers)) {
            observer.update();
        }
    }

    /**
     * Retrieves all friendships.
     *
     * @return an iterable containing all friendships
     */
    public Iterable<Friendship> getAllFriendships() {
        return friendshipRepository.findAll();
    }

    /**
     * Retrieves a page of friends for a specified user.
     *
     * @param userId the identifier of the user
     * @param pageable the requested page number and page size
     * @return a page containing the user's friends
     */
    public Page<User> getFriendsOnPage(
            Long userId,
            Pageable pageable) {

        if (userId == null || pageable == null) {
            throw new IllegalArgumentException(
                    "User ID and pageable cannot be null."
            );
        }

        if (userService.findUserById(userId).isEmpty()) {
            throw new ValidationException(
                    "User with ID " + userId + " does not exist."
            );
        }

        if (friendshipRepository instanceof FriendshipDbRepository) {
            FriendshipDbRepository databaseRepository =
                    (FriendshipDbRepository) friendshipRepository;

            return databaseRepository.findFriendsOnPage(
                    userId,
                    pageable
            );
        }

        throw new UnsupportedOperationException(
                "Friend pagination is supported only by the database repository."
        );
    }

    /**
     * Creates a friendship between two existing users.
     *
     * @param firstUserId the identifier of the first user
     * @param secondUserId the identifier of the second user
     * @return true if the friendship was added successfully
     */
    public boolean addFriend(Long firstUserId, Long secondUserId) {
        if (firstUserId == null || secondUserId == null) {
            throw new ValidationException("User IDs cannot be null.");
        }

        if (firstUserId.equals(secondUserId)) {
            throw new ValidationException(
                    "A user cannot be friends with themselves."
            );
        }

        User firstUser = userService.getUserById(firstUserId);
        User secondUser = userService.getUserById(secondUserId);

        if (firstUser == null || secondUser == null) {
            throw new ValidationException("Both users must exist.");
        }

        Long smallerId = Math.min(firstUserId, secondUserId);
        Long largerId = Math.max(firstUserId, secondUserId);

        Tuple<Long, Long> friendshipId =
                new Tuple<>(smallerId, largerId);

        Friendship friendship = new Friendship(
                friendshipId,
                userService.getUserById(smallerId),
                userService.getUserById(largerId)
        );

        friendshipValidator.validate(friendship);

        boolean added = friendshipRepository.save(friendship) == null;

        if (added) {
            notifyObservers();
        }

        return added;
    }

    /**
     * Removes the friendship between two users.
     *
     * @param firstUserId the identifier of the first user
     * @param secondUserId the identifier of the second user
     * @return true if the friendship was removed
     */
    public boolean removeFriend(Long firstUserId, Long secondUserId) {
        if (firstUserId == null || secondUserId == null) {
            throw new ValidationException("User IDs cannot be null.");
        }

        if (firstUserId.equals(secondUserId)) {
            throw new ValidationException(
                    "A user cannot be friends with themselves."
            );
        }

        Tuple<Long, Long> friendshipId = new Tuple<>(
                Math.min(firstUserId, secondUserId),
                Math.max(firstUserId, secondUserId)
        );

        if (friendshipRepository.findOne(friendshipId) == null) {
            return false;
        }

        friendshipRepository.delete(friendshipId);

        notifyObservers();

        return true;
    }

    /**
     * Removes all friendships involving a specified user.
     *
     * @param userId the identifier of the user
     */
    public void removeFriendshipsOfUser(Long userId) {

        List<Tuple<Long, Long>> friendshipsToDelete =
                StreamSupport.stream(
                                friendshipRepository.findAll().spliterator(),
                                false
                        )
                        .filter(friendship ->
                                friendship.getFirstUser().getId().equals(userId)
                                        || friendship.getSecondUser().getId().equals(userId)
                        )
                        .map(Friendship::getId)
                        .collect(Collectors.toList());

        friendshipsToDelete.forEach(friendshipRepository::delete);

        if (!friendshipsToDelete.isEmpty()) {
            notifyObservers();
        }
    }
}
