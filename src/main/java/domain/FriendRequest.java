
package domain;

import java.time.LocalDateTime;

/**
 * Represents a friend request sent from one user to another.
 * Stores the sender, receiver, status and creation date.
 */
public class FriendRequest extends Entity<Long> {

    private User sender;
    private User receiver;
    private FriendRequestStatus status;
    private LocalDateTime requestDate;

    /**
     * Creates a new pending friend request.
     *
     * @param id the unique request identifier
     * @param sender the user sending the request
     * @param receiver the user receiving the request
     */
    public FriendRequest(Long id, User sender, User receiver) {
        this(id, sender, receiver,
                FriendRequestStatus.PENDING, LocalDateTime.now());
    }

    /**
     * Creates a friend request with an explicit status and date.
     * Used when loading requests from the database.
     *
     * @param id the unique request identifier
     * @param sender the user sending the request
     * @param receiver the user receiving the request
     * @param status the current request status
     * @param requestDate the creation date
     */
    public FriendRequest(Long id, User sender, User receiver,
                         FriendRequestStatus status,
                         LocalDateTime requestDate) {
        super(id);
        this.sender = sender;
        this.receiver = receiver;
        this.status = status;
        this.requestDate = requestDate;
    }

    /** @return the sender */
    public User getSender() {
        return sender;
    }

    /** @return the receiver */
    public User getReceiver() {
        return receiver;
    }

    /** @return the request status */
    public FriendRequestStatus getStatus() {
        return status;
    }

    /** @return the request creation date */
    public LocalDateTime getRequestDate() {
        return requestDate;
    }

    /** @param status the new request status */
    public void setStatus(FriendRequestStatus status) {
        this.status = status;
    }

    /** @param sender the new sender */
    public void setSender(User sender) {
        this.sender = sender;
    }

    /** @param receiver the new receiver */
    public void setReceiver(User receiver) {
        this.receiver = receiver;
    }

    /** @param requestDate the new creation date */
    public void setRequestDate(LocalDateTime requestDate) {
        this.requestDate = requestDate;
    }

    @Override
    public String toString() {
        return sender + " -> " + receiver
                + " (" + status + ", " + requestDate + ")";
    }
}
