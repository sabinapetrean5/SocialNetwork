package dto.report;

import domain.User;

/**
 * Represents a potential friend and the number of mutual friends.
 *
 * @param user the suggested user
 * @param mutualFriends the number of mutual friends
 */
public record FriendSuggestion(User user, long mutualFriends) {
}
