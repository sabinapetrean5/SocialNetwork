
package service;

import domain.User;
import repository.PagingRepository;
import repository.Repository;
import utils.observer.Observable;
import utils.observer.Observer;
import utils.paging.Page;
import utils.paging.Pageable;
import validation.ValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Provides operations for managing users in the social network.
 *
 * <p>Implements the Observable interface to notify registered
 * observers whenever user data changes.</p>
 */
public class UserService implements Observable {

    private final Repository<Long, User> userRepository;

    private final List<Observer> observers = new ArrayList<>();

    /**
     * Creates a user service using the specified repository.
     *
     * @param userRepository the repository used to manage users
     */
    public UserService(Repository<Long, User> userRepository) {
        this.userRepository = userRepository;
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
     * Notifies all registered observers about data changes.
     */
    @Override
    public void notifyObservers() {
        for (Observer observer : List.copyOf(observers)) {
            observer.update();
        }
    }

    /**
     * Retrieves all users.
     *
     * @return an iterable containing all users
     */
    public Iterable<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * Retrieves a page of users.
     *
     * @param pageable the requested page number and page size
     * @return a page containing the requested users
     * @throws IllegalArgumentException if pageable is null
     * @throws UnsupportedOperationException if pagination is unsupported
     */
    public Page<User> getUsersOnPage(Pageable pageable) {
        if (pageable == null) {
            throw new IllegalArgumentException(
                    "Pageable cannot be null."
            );
        }

        if (userRepository instanceof PagingRepository<?, ?>) {
            @SuppressWarnings("unchecked")
            PagingRepository<Long, User> pagingRepository =
                    (PagingRepository<Long, User>) userRepository;

            return pagingRepository.findAllOnPage(pageable);
        }

        throw new UnsupportedOperationException(
                "The current user repository does not support pagination."
        );
    }

    /**
     * Finds a user by identifier.
     *
     * @param id the identifier of the user
     * @return an Optional containing the matching user
     */
    public Optional<User> findUserById(Long id) {
        return Optional.ofNullable(userRepository.findOne(id));
    }

    /**
     * Returns a user by identifier.
     *
     * @param id the identifier of the user
     * @return the matching user or null
     */
    public User getUserById(Long id) {
        return findUserById(id).orElse(null);
    }

    /**
     * Adds a user with the specified identifier.
     *
     * @param firstName the user's first name
     * @param lastName the user's last name
     * @param id the user's identifier
     * @return true if the user was added successfully
     */
    public boolean addUser(
            String firstName,
            String lastName,
            Long id
    ) {
        User user = new User(firstName, lastName, id);

        User existingUser = userRepository.save(user);

        boolean added = existingUser == null;

        if (added) {
            notifyObservers();
        }

        return added;
    }

    /**
     * Adds a user with a database-generated identifier.
     *
     * @param firstName the user's first name
     * @param lastName the user's last name
     * @return the newly created user
     */
    public User addUser(String firstName, String lastName) {
        User user = new User(firstName, lastName, null);

        userRepository.save(user);

        notifyObservers();

        return user;
    }

    /**
     * Updates an existing user.
     *
     * @param firstName the new first name
     * @param lastName the new last name
     * @param id the user's identifier
     * @return true if the update was successful
     */
    public boolean updateUser(
            String firstName,
            String lastName,
            Long id
    ) {
        User user = new User(firstName, lastName, id);

        User existingUser = userRepository.update(user);

        boolean updated = existingUser == null;

        if (updated) {
            notifyObservers();
        }

        return updated;
    }

    /**
     * Deletes an existing user.
     *
     * @param id the identifier of the user to delete
     * @throws ValidationException if the user does not exist
     */
    public void deleteUser(Long id) {
        if (id == null) {
            throw new ValidationException(
                    "User ID cannot be null."
            );
        }

        findUserById(id).orElseThrow(() ->
                new ValidationException(
                        "User with ID " + id + " does not exist."
                )
        );

        userRepository.delete(id);

        notifyObservers();
    }
}
