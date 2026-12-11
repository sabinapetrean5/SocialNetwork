package service;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.Friendship;
import domain.User;
import dto.report.FriendSuggestion;
import dto.report.HistoryEntry;
import dto.report.MonthStat;
import dto.report.RequestStatusStat;
import dto.report.UserStat;
import repository.Repository;
import utils.Tuple;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Calculates social network reports on demand from the existing repositories.
 * All report results are lists of records and all aggregations use streams.
 */
public class ReportService {
    private final Repository<Long, User> userRepository;
    private final Repository<Tuple<Long, Long>, Friendship> friendshipRepository;
    private final Repository<Long, FriendRequest> friendRequestRepository;

    private static final Comparator<User> BY_NAME =
            Comparator.comparing(User::getLastName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(User::getFirstName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(User::getId);

    /**
     * Creates the service with the existing repositories.
     *
     * @param userRepository the user repository
     * @param friendshipRepository the friendship repository
     * @param friendRequestRepository the friend request repository
     */
    public ReportService(
            Repository<Long, User> userRepository,
            Repository<Tuple<Long, Long>, Friendship> friendshipRepository,
            Repository<Long, FriendRequest> friendRequestRepository) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.friendshipRepository = Objects.requireNonNull(friendshipRepository);
        this.friendRequestRepository = Objects.requireNonNull(friendRequestRepository);
    }

    /**
     * R1: Returns friendships and sent or received requests in an inclusive period.
     *
     * @param userId the current user's identifier
     * @param from the first date, inclusive
     * @param to the last date, inclusive
     * @return activity events in chronological order
     * @throws IllegalArgumentException if the user ID or period is invalid
     */
    public List<HistoryEntry> history(Long userId, LocalDate from, LocalDate to) {
        validateUserId(userId);
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid period.");
        }

        Stream<HistoryEntry> friendships = stream(friendshipRepository.findAll())
                .filter(f -> involvesUser(f, userId))
                .map(f -> new HistoryEntry(
                        f.getFriendshipDate(),
                        "Friendship created",
                        f.getFirstUser().getId().equals(userId)
                                ? f.getSecondUser() : f.getFirstUser(),
                        null));

        Stream<HistoryEntry> requests = stream(friendRequestRepository.findAll())
                .filter(r -> involvesUser(r, userId))
                .map(r -> new HistoryEntry(
                        r.getRequestDate(),
                        r.getSender().getId().equals(userId)
                                ? "Request sent" : "Request received",
                        r.getSender().getId().equals(userId)
                                ? r.getReceiver() : r.getSender(),
                        r.getStatus()));

        return Stream.concat(friendships, requests)
                .filter(e -> !e.date().toLocalDate().isBefore(from)
                        && !e.date().toLocalDate().isAfter(to))
                .sorted(Comparator.comparing(HistoryEntry::date))
                .collect(Collectors.toList());
    }

    /**
     * R2: Ranks all users by the number of friends, including users with none.
     * Ties are ordered by last name, first name, then ID.
     *
     * @param n the maximum number of users to return
     * @return the top users in descending order of friend count
     * @throws IllegalArgumentException if n is not positive
     */
    public List<UserStat> topUsers(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("N must be positive.");
        }

        Map<Long, Set<Long>> friends = friendshipMap();

        return stream(userRepository.findAll())
                .map(user -> new UserStat(user,
                        friends.getOrDefault(user.getId(), Set.of()).size()))
                .sorted(Comparator.comparingLong(UserStat::friendCount)
                        .reversed()
                        .thenComparing(UserStat::user, BY_NAME))
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * R3: Suggests friends of friends, excluding the current user and existing
     * friends. Each candidate is counted once for each distinct mutual friend.
     *
     * @param userId the current user's identifier
     * @return suggestions ordered by decreasing mutual friend count, then name
     * @throws IllegalArgumentException if the user ID is invalid
     */
    public List<FriendSuggestion> suggestions(Long userId) {
        validateUserId(userId);

        Map<Long, Set<Long>> friends = friendshipMap();
        Set<Long> directFriends = friends.getOrDefault(userId, Set.of());

        Map<Long, Long> mutualCounts = directFriends.stream()
                .flatMap(id -> friends.getOrDefault(id, Set.of()).stream())
                .filter(id -> !id.equals(userId) && !directFriends.contains(id))
                .collect(Collectors.groupingBy(Function.identity(),
                        Collectors.counting()));

        return stream(userRepository.findAll())
                .filter(user -> mutualCounts.containsKey(user.getId()))
                .map(user -> new FriendSuggestion(user, mutualCounts.get(user.getId())))
                .sorted(Comparator.comparingLong(FriendSuggestion::mutualFriends)
                        .reversed()
                        .thenComparing(FriendSuggestion::user, BY_NAME))
                .collect(Collectors.toList());
    }

    /**
     * R4a: Counts sent and received requests for the current user by status.
     * All statuses are included, even when their count is zero.
     *
     * @param userId the current user's identifier
     * @return request counts in enum declaration order
     * @throws IllegalArgumentException if the user ID is invalid
     */
    public List<RequestStatusStat> requestsByStatus(Long userId) {
        validateUserId(userId);

        Map<FriendRequestStatus, Long> counts =
                stream(friendRequestRepository.findAll())
                        .filter(r -> involvesUser(r, userId))
                        .collect(Collectors.groupingBy(FriendRequest::getStatus,
                                Collectors.counting()));

        return Arrays.stream(FriendRequestStatus.values())
                .map(status -> new RequestStatusStat(status,
                        counts.getOrDefault(status, 0L)))
                .collect(Collectors.toList());
    }

    /**
     * R4b: Counts friendships created per month for the current user.
     *
     * @param userId the current user's identifier
     * @return counts in chronological month order
     * @throws IllegalArgumentException if the user ID is invalid
     */
    public List<MonthStat> friendshipsPerMonth(Long userId) {
        validateUserId(userId);

        return stream(friendshipRepository.findAll())
                .filter(f -> involvesUser(f, userId))
                .collect(Collectors.groupingBy(
                        f -> YearMonth.from(f.getFriendshipDate()),
                        TreeMap::new,
                        Collectors.counting()))
                .entrySet().stream()
                .map(e -> new MonthStat(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    /**
     * Builds an undirected adjacency map with one repository read.
     *
     * @return each user ID mapped to the set of their friends' IDs
     */
    private Map<Long, Set<Long>> friendshipMap() {
        return stream(friendshipRepository.findAll())
                .flatMap(f -> Stream.of(
                        Map.entry(f.getFirstUser().getId(), f.getSecondUser().getId()),
                        Map.entry(f.getSecondUser().getId(), f.getFirstUser().getId())))
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toSet())));
    }

    /**
     * Converts the supplied iterable into a sequential stream.
     *
     * @param values the repository result
     * @param <T> the entity type
     * @return a sequential stream
     */
    private static <T> Stream<T> stream(Iterable<T> values) {
        return StreamSupport.stream(values.spliterator(), false);
    }

    /**
     * Checks whether a friendship contains the specified user.
     *
     * @param friendship the friendship
     * @param userId the user ID
     * @return true if the user is one of the friends
     */
    private static boolean involvesUser(Friendship friendship, Long userId) {
        return userId.equals(friendship.getFirstUser().getId())
                || userId.equals(friendship.getSecondUser().getId());
    }

    /**
     * Checks whether a request was sent or received by the specified user.
     *
     * @param request the friend request
     * @param userId the user ID
     * @return true if the user is the sender or receiver
     */
    private static boolean involvesUser(FriendRequest request, Long userId) {
        return userId.equals(request.getSender().getId())
                || userId.equals(request.getReceiver().getId());
    }

    /**
     * Validates the selected user's identifier.
     *
     * @param userId the user ID
     * @throws IllegalArgumentException if the identifier is missing or invalid
     */
    private static void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Select a user first.");
        }
    }
}
