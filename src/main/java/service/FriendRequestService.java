
package service;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.Friendship;
import domain.User;
import repository.Repository;
import utils.Tuple;
import utils.observer.Observable;
import utils.observer.Observer;
import validation.ValidationException;

import java.util.ArrayList;
import java.util.List;
import repository.database.FriendRequestDbRepository;
/**
 * Manages friend requests and enforces business rules.
 *
 * <p>Notifies observers whenever friend request data changes.</p>
 */
public class FriendRequestService implements Observable {

    private final Repository<Long, FriendRequest> requestRepository;

    private final Repository<Tuple<Long, Long>, Friendship>
            friendshipRepository;

    private final UserService userService;

    private final FriendshipService friendshipService;

    private final List<Observer> observers = new ArrayList<>();

    /**
     * Constructs the friend request service.
     *
     * @param requestRepository friend request repository
     * @param friendshipRepository friendship repository
     * @param userService user service
     * @param friendshipService friendship service
     */
    public FriendRequestService(
            Repository<Long, FriendRequest> requestRepository,
            Repository<Tuple<Long, Long>, Friendship> friendshipRepository,
            UserService userService,
            FriendshipService friendshipService) {

        if (requestRepository == null
                || friendshipRepository == null
                || userService == null
                || friendshipService == null) {

            throw new IllegalArgumentException(
                    "Service dependencies cannot be null."
            );
        }

        this.requestRepository = requestRepository;
        this.friendshipRepository = friendshipRepository;
        this.userService = userService;
        this.friendshipService = friendshipService;
    }

    /**
     * Registers an observer.
     *
     * @param observer observer to register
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
     * @param observer observer to remove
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
     * Returns all stored friend requests.
     *
     * @return all friend requests
     */
    public Iterable<FriendRequest> getAllRequests() {
        return requestRepository.findAll();
    }

    /**
     * Returns friend requests received by a specific user.
     *
     * @param receiverId receiver identifier
     * @return list of received requests
     */
    public List<FriendRequest> getReceivedRequests(
            Long receiverId) {

        validateExistingUser(receiverId);

        List<FriendRequest> receivedRequests =
                new ArrayList<>();

        for (FriendRequest request :
                requestRepository.findAll()) {

            if (receiverId.equals(
                    request.getReceiver().getId())) {

                receivedRequests.add(request);
            }
        }

        return receivedRequests;
    }

    /**
     * Sends a friend request.
     *
     * <p>Rejects self-requests, existing friendships,
     * and duplicate pending requests in either direction.</p>
     *
     * @param senderId sender identifier
     * @param receiverId receiver identifier
     * @return the saved friend request
     */
    public FriendRequest sendRequest(
            Long senderId,
            Long receiverId) {

        validateUserIds(senderId, receiverId);

        User sender = userService.getUserById(senderId);
        User receiver = userService.getUserById(receiverId);

        if (sender == null || receiver == null) {
            throw new ValidationException(
                    "Both users must exist."
            );
        }

        Tuple<Long, Long> friendshipId =
                createFriendshipId(senderId, receiverId);

        if (friendshipRepository.findOne(friendshipId) != null) {
            throw new ValidationException(
                    "These users are already friends."
            );
        }

        for (FriendRequest existing :
                requestRepository.findAll()) {

            if (existing.getStatus()
                    != FriendRequestStatus.PENDING) {
                continue;
            }

            Long existingSenderId =
                    existing.getSender().getId();

            Long existingReceiverId =
                    existing.getReceiver().getId();

            boolean sameDirection =
                    existingSenderId.equals(senderId)
                            && existingReceiverId.equals(receiverId);

            boolean reverseDirection =
                    existingSenderId.equals(receiverId)
                            && existingReceiverId.equals(senderId);

            if (sameDirection || reverseDirection) {
                throw new ValidationException(
                        "A pending friend request already exists "
                                + "between these users."
                );
            }
        }

        FriendRequest request =
                new FriendRequest(null, sender, receiver);

        FriendRequest result =
                requestRepository.save(request);

        if (result != null) {
            throw new ValidationException(
                    "Could not save friend request."
            );
        }

        notifyObservers();

        return request;
    }

    /**
     * Approves a pending request and creates its friendship.
     * JDBC repositories retain their existing atomic transaction; other
     * repositories use the standard save/update contract.
     *
     * @param requestId request identifier
     * @param receiverId acting receiver identifier
     * @return true if approval succeeded
     */
    public boolean approveRequest(Long requestId, Long receiverId) {
        FriendRequest request = validatePendingRequest(requestId, receiverId);

        boolean approved = requestRepository instanceof FriendRequestDbRepository dbRepository
                ? dbRepository.approveRequest(requestId, receiverId)
                : approveWithRepositories(request);

        if (approved) {
            request.setStatus(FriendRequestStatus.APPROVED);
            notifyObservers();
            friendshipService.notifyObservers();
        }
        return approved;
    }

    /**
     * Rejects a pending request without creating any friendship.
     * JDBC repositories retain the existing atomic conditional update.
     *
     * @param requestId request identifier
     * @param receiverId acting receiver identifier
     * @return true if rejection succeeded
     */
    public boolean rejectRequest(Long requestId, Long receiverId) {
        FriendRequest request = validatePendingRequest(requestId, receiverId);

        boolean rejected = requestRepository instanceof FriendRequestDbRepository dbRepository
                ? dbRepository.rejectRequest(requestId, receiverId)
                : updateStatus(request, FriendRequestStatus.REJECTED);

        if (rejected) {
            request.setStatus(FriendRequestStatus.REJECTED);
            notifyObservers();
        }
        return rejected;
    }

    /**
     * Approves a request through the generic repository contract.
     * If updating the request fails, the newly created friendship is removed.
     * JDBC repositories use their own transaction instead of this compensation.
     *
     * @param request the validated pending request
     * @return true if both repository operations succeeded
     */
    private boolean approveWithRepositories(FriendRequest request) {
        User sender = request.getSender();
        User receiver = request.getReceiver();
        Tuple<Long, Long> friendshipId =
                createFriendshipId(sender.getId(), receiver.getId());

        User first = sender.getId().equals(friendshipId.getT1()) ? sender : receiver;
        User second = sender.getId().equals(friendshipId.getT2()) ? sender : receiver;
        Friendship friendship = new Friendship(friendshipId, first, second);

        if (friendshipRepository.save(friendship) != null) {
            return false;
        }

        boolean updated;
        try {
            updated = updateStatus(request, FriendRequestStatus.APPROVED);
        } catch (RuntimeException e) {
            try {
                friendshipRepository.delete(friendshipId);
            } catch (RuntimeException compensationError) {
                e.addSuppressed(compensationError);
            }
            throw e;
        }

        if (!updated) {
            friendshipRepository.delete(friendshipId);
        }
        return updated;
    }

    /**
     * Persists a status change through a generic repository without mutating
     * the original request before the update succeeds.
     *
     * @param request the validated pending request
     * @param status the new status
     * @return true if the request was updated
     */
    private boolean updateStatus(FriendRequest request, FriendRequestStatus status) {
        FriendRequest updated = new FriendRequest(
                request.getId(), request.getSender(), request.getReceiver(),
                status, request.getRequestDate());
        return requestRepository.update(updated) == null;
    }

    /**
     * Validates that a request exists, is pending,
     * and belongs to the acting receiver.
     *
     * @param requestId request identifier
     * @param receiverId receiver identifier
     * @return validated request
     */
    private FriendRequest validatePendingRequest(
            Long requestId,
            Long receiverId) {

        validatePositiveId(requestId, "Request ID");
        validatePositiveId(receiverId, "Receiver ID");

        FriendRequest request =
                requestRepository.findOne(requestId);

        if (request == null) {
            throw new ValidationException(
                    "Friend request does not exist."
            );
        }

        if (!receiverId.equals(
                request.getReceiver().getId())) {

            throw new ValidationException(
                    "Only the receiver can respond "
                            + "to this friend request."
            );
        }

        if (request.getStatus()
                != FriendRequestStatus.PENDING) {

            throw new ValidationException(
                    "Only pending friend requests "
                            + "can be processed."
            );
        }

        return request;
    }

    /**
     * Validates two distinct user identifiers.
     *
     * @param firstId first user identifier
     * @param secondId second user identifier
     */
    private void validateUserIds(
            Long firstId,
            Long secondId) {

        validatePositiveId(firstId, "Sender ID");
        validatePositiveId(secondId, "Receiver ID");

        if (firstId.equals(secondId)) {
            throw new ValidationException(
                    "A user cannot send a friend request "
                            + "to themselves."
            );
        }
    }

    /**
     * Validates that a user exists.
     *
     * @param userId user identifier
     */
    private void validateExistingUser(Long userId) {

        validatePositiveId(userId, "User ID");

        if (userService.getUserById(userId) == null) {
            throw new ValidationException(
                    "User does not exist."
            );
        }
    }

    /**
     * Validates a positive identifier.
     *
     * @param id identifier to validate
     * @param fieldName name used in the error message
     */
    private void validatePositiveId(
            Long id,
            String fieldName) {

        if (id == null || id <= 0) {
            throw new ValidationException(
                    fieldName + " must be a positive number."
            );
        }
    }

    /**
     * Creates a normalized friendship identifier.
     *
     * @param firstId first user identifier
     * @param secondId second user identifier
     * @return normalized friendship identifier
     */
    private Tuple<Long, Long> createFriendshipId(
            Long firstId,
            Long secondId) {

        return new Tuple<>(
                Math.min(firstId, secondId),
                Math.max(firstId, secondId)
        );
    }
}
