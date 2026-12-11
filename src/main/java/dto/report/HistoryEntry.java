package dto.report;

import domain.FriendRequestStatus;
import domain.User;
import java.time.LocalDateTime;

/**
 * Represents one event in a user's activity history.
 *
 * @param date the event date
 * @param type the event type
 * @param otherUser the other user involved
 * @param status the current request status, or null for friendships
 */
public record HistoryEntry(LocalDateTime date, String type,
                           User otherUser, FriendRequestStatus status) {
}
