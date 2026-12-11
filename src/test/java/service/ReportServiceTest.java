package service;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.Friendship;
import domain.User;
import dto.report.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.Repository;
import utils.Tuple;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests the four stream-based reports using deterministic in-memory fixtures.
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    @Mock private Repository<Long, User> userRepository;
    @Mock private Repository<Tuple<Long, Long>, Friendship> friendshipRepository;
    @Mock private Repository<Long, FriendRequest> friendRequestRepository;

    private ReportService service;

    private final User ana = new User("Ana", "Pop", 1L);
    private final User bob = new User("Bob", "Ionescu", 2L);
    private final User clara = new User("Clara", "Aman", 3L);
    private final User dan = new User("Dan", "Vasile", 4L);
    private final User eva = new User("Eva", "Muresan", 5L);
    private final User florin = new User("Florin", "Zamfir", 6L);

    /** Constructs the report service before each test. */
    @BeforeEach
    void setUp() {
        service = new ReportService(userRepository, friendshipRepository, friendRequestRepository);
    }

    /**
     * Creates a normalized friendship for the test fixtures.
     *
     * @param a the first user
     * @param b the second user
     * @param date the creation time
     * @return the friendship
     */
    private Friendship friendship(User a, User b, LocalDateTime date) {
        User first = a.getId() < b.getId() ? a : b;
        User second = a.getId() < b.getId() ? b : a;
        return new Friendship(new Tuple<>(first.getId(), second.getId()), first, second, date);
    }

    /** R1 includes both period boundaries, request directions and their statuses. */
    @Test
    void historyIncludesBothBoundariesAndSortsEvents() {
        LocalDate day = LocalDate.of(2026, 12, 8);
        Friendship f = friendship(ana, bob, day.atTime(23, 59));
        FriendRequest sent = new FriendRequest(10L, ana, clara,
                FriendRequestStatus.PENDING, day.atTime(12, 0));
        FriendRequest received = new FriendRequest(11L, dan, ana,
                FriendRequestStatus.REJECTED, day.atStartOfDay());
        FriendRequest unrelated = new FriendRequest(12L, bob, clara,
                FriendRequestStatus.PENDING, day.atStartOfDay());
        FriendRequest older = new FriendRequest(13L, ana, eva,
                FriendRequestStatus.PENDING, day.minusDays(1).atStartOfDay());

        when(friendshipRepository.findAll()).thenReturn(List.of(f));
        when(friendRequestRepository.findAll()).thenReturn(List.of(sent, unrelated, received, older));

        List<HistoryEntry> history = service.history(1L, day, day);
        assertEquals(List.of("Request received", "Request sent", "Friendship created"),
                history.stream().map(HistoryEntry::type).toList());
        assertEquals(FriendRequestStatus.REJECTED, history.get(0).status());
        assertEquals(FriendRequestStatus.PENDING, history.get(1).status());
        assertNull(history.get(2).status());
        assertEquals(bob, history.get(2).otherUser());
    }

    /** Invalid periods are rejected; valid periods without activity are empty. */
    @Test
    void invalidAndEmptyHistory() {
        LocalDate day = LocalDate.of(2026, 12, 8);
        assertThrows(IllegalArgumentException.class, () -> service.history(1L, null, day));
        assertThrows(IllegalArgumentException.class, () -> service.history(1L, day, day.minusDays(1)));
        when(friendshipRepository.findAll()).thenReturn(List.of());
        when(friendRequestRepository.findAll()).thenReturn(List.of());
        assertTrue(service.history(1L, day, day).isEmpty());
    }

    /** R2 counts both friendship endpoints, orders ties and includes isolated users. */
    @Test
    void topUsersIncludesIsolatedUsersAndLimitsResults() {
        LocalDateTime date = LocalDateTime.of(2026, 12, 8, 12, 0);
        when(userRepository.findAll()).thenReturn(List.of(ana, bob, clara, florin));
        when(friendshipRepository.findAll()).thenReturn(List.of(
                friendship(ana, bob, date), friendship(ana, clara, date)));

        List<UserStat> ranking = service.topUsers(10);
        assertEquals(List.of(ana, clara, bob, florin),
                ranking.stream().map(UserStat::user).toList());
        assertEquals(List.of(2L, 1L, 1L, 0L),
                ranking.stream().map(UserStat::friendCount).toList());
        verify(friendshipRepository, times(1)).findAll();

        assertEquals(2, service.topUsers(2).size());
        assertThrows(IllegalArgumentException.class, () -> service.topUsers(0));
    }

    /** R3 orders candidates by distinct mutual friends and excludes existing friends. */
    @Test
    void suggestsFriendsOfFriends() {
        LocalDateTime date = LocalDateTime.of(2026, 12, 8, 12, 0);
        when(userRepository.findAll()).thenReturn(List.of(ana, bob, clara, dan, eva, florin));
        when(friendshipRepository.findAll()).thenReturn(List.of(
                friendship(ana, bob, date), friendship(ana, clara, date),
                friendship(bob, clara, date), friendship(bob, dan, date),
                friendship(clara, dan, date), friendship(clara, eva, date)));

        List<FriendSuggestion> result = service.suggestions(1L);
        assertEquals(List.of(new FriendSuggestion(dan, 2), new FriendSuggestion(eva, 1)), result);
        verify(friendshipRepository, times(1)).findAll();
        assertTrue(service.suggestions(6L).isEmpty());
    }

    /** R4 filters by user, returns zero statuses and orders months chronologically. */
    @Test
    void statisticsAreUserSpecificAndMonthsAreSorted() {
        when(friendRequestRepository.findAll()).thenReturn(List.of(
                new FriendRequest(1L, ana, bob, FriendRequestStatus.APPROVED,
                        LocalDateTime.of(2026, 12, 8, 12, 0)),
                new FriendRequest(2L, clara, ana, FriendRequestStatus.PENDING,
                        LocalDateTime.of(2026, 12, 8, 12, 0)),
                new FriendRequest(3L, clara, bob, FriendRequestStatus.REJECTED,
                        LocalDateTime.of(2026, 12, 8, 12, 0))));
        when(friendshipRepository.findAll()).thenReturn(List.of(
                friendship(ana, bob, LocalDateTime.of(2027, 1, 1, 12, 0)),
                friendship(ana, clara, LocalDateTime.of(2026, 12, 8, 12, 0)),
                friendship(ana, eva, LocalDateTime.of(2026, 12, 9, 12, 0)),
                friendship(bob, dan, LocalDateTime.of(2026, 11, 8, 12, 0))));

        assertEquals(List.of(
                        new RequestStatusStat(FriendRequestStatus.PENDING, 1),
                        new RequestStatusStat(FriendRequestStatus.APPROVED, 1),
                        new RequestStatusStat(FriendRequestStatus.REJECTED, 0)),
                service.requestsByStatus(1L));
        assertEquals(List.of(
                        new MonthStat(YearMonth.of(2026, 12), 2),
                        new MonthStat(YearMonth.of(2027, 1), 1)),
                service.friendshipsPerMonth(1L));
    }
}
