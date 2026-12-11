package dto.report;

import domain.User;

/**
 * Represents a user and the number of their friends.
 *
 * @param user the user
 * @param friendCount the number of friends
 */
public record UserStat(User user, long friendCount) {
}
