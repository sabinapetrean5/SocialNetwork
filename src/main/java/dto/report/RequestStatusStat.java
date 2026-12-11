package dto.report;

import domain.FriendRequestStatus;

/**
 * Represents the number of friend requests with a given status.
 *
 * @param status the request status
 * @param count the number of requests
 */
public record RequestStatusStat(FriendRequestStatus status, long count) {
}
