package service;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.Friendship;
import domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.Repository;
import repository.database.FriendRequestDbRepository;
import utils.Tuple;
import validation.ValidationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests friend request business rules with mocked repositories and no database.
 */
@ExtendWith(MockitoExtension.class)
class FriendRequestServiceTest {
    @Mock private Repository<Long, FriendRequest> requestRepository;
    @Mock private Repository<Tuple<Long, Long>, Friendship> friendshipRepository;
    @Mock private UserService userService;
    @Mock private FriendshipService friendshipService;
    @Mock private FriendRequestDbRepository databaseRequestRepository;

    private FriendRequestService service;
    private User sender;
    private User receiver;
    private FriendRequest request;

    /** Creates independent fixtures for each test. */
    @BeforeEach
    void setUp() {
        sender = new User("Ana", "Pop", 1L);
        receiver = new User("Maria", "Ionescu", 2L);
        request = new FriendRequest(10L, sender, receiver);

        service = new FriendRequestService(
                requestRepository, friendshipRepository, userService, friendshipService);
    }

    /** A user cannot send a friend request to themselves. */
    @Test
    void selfRequestThrows() {
        assertThrows(ValidationException.class, () -> service.sendRequest(1L, 1L));

        verify(requestRepository, never()).save(any(FriendRequest.class));
    }

    /** A second pending request between the same two users is invalid. */
    @Test
    void duplicatePendingRequestThrows() {
        when(userService.getUserById(1L)).thenReturn(sender);
        when(userService.getUserById(2L)).thenReturn(receiver);
        when(requestRepository.findAll()).thenReturn(List.of(request));

        assertThrows(ValidationException.class, () -> service.sendRequest(1L, 2L));

        verify(requestRepository, never()).save(any(FriendRequest.class));
    }

    /** A pending request in the reverse direction is also a duplicate. */
    @Test
    void reverseDuplicatePendingRequestThrows() {
        when(userService.getUserById(1L)).thenReturn(sender);
        when(userService.getUserById(2L)).thenReturn(receiver);
        when(requestRepository.findAll()).thenReturn(List.of(request));

        assertThrows(ValidationException.class, () -> service.sendRequest(2L, 1L));

        verify(requestRepository, never()).save(any(FriendRequest.class));
    }

    /** Approval must save the friendship and persist the approved status. */
    @Test
    void approvalSavesFriendshipAndUpdatesStatus() {
        when(requestRepository.findOne(10L)).thenReturn(request);
        when(friendshipRepository.save(any(Friendship.class))).thenReturn(null);
        when(requestRepository.update(any(FriendRequest.class))).thenReturn(null);

        assertTrue(service.approveRequest(10L, 2L));
        assertEquals(FriendRequestStatus.APPROVED, request.getStatus());

        ArgumentCaptor<Friendship> friendshipCaptor =
                ArgumentCaptor.forClass(Friendship.class);
        verify(friendshipRepository).save(friendshipCaptor.capture());
        assertEquals(new Tuple<>(1L, 2L), friendshipCaptor.getValue().getId());

        ArgumentCaptor<FriendRequest> requestCaptor =
                ArgumentCaptor.forClass(FriendRequest.class);
        verify(requestRepository).update(requestCaptor.capture());
        assertEquals(FriendRequestStatus.APPROVED, requestCaptor.getValue().getStatus());
        verify(friendshipService).notifyObservers();
    }

    /** Rejection must persist the rejected status without saving a friendship. */
    @Test
    void rejectionDoesNotSaveFriendship() {
        when(requestRepository.findOne(10L)).thenReturn(request);
        when(requestRepository.update(any(FriendRequest.class))).thenReturn(null);

        assertTrue(service.rejectRequest(10L, 2L));
        assertEquals(FriendRequestStatus.REJECTED, request.getStatus());

        ArgumentCaptor<FriendRequest> requestCaptor =
                ArgumentCaptor.forClass(FriendRequest.class);
        verify(requestRepository).update(requestCaptor.capture());
        assertEquals(FriendRequestStatus.REJECTED, requestCaptor.getValue().getStatus());
        verify(friendshipRepository, never()).save(any(Friendship.class));
        verify(friendshipService, never()).notifyObservers();
    }

    /** A failed generic update must remove the newly saved friendship. */
    @Test
    void failedApprovalCompensatesWithoutChangingStatus() {
        when(requestRepository.findOne(10L)).thenReturn(request);
        when(requestRepository.update(any(FriendRequest.class))).thenReturn(request);

        assertFalse(service.approveRequest(10L, 2L));

        assertEquals(FriendRequestStatus.PENDING, request.getStatus());
        verify(friendshipRepository).save(any(Friendship.class));
        verify(friendshipRepository).delete(new Tuple<>(1L, 2L));
        verify(friendshipService, never()).notifyObservers();
    }

    /** Production JDBC approval keeps the original atomic repository operation. */
    @Test
    void jdbcApprovalDelegatesToTransaction() {
        FriendRequestService jdbcService = new FriendRequestService(
                databaseRequestRepository, friendshipRepository, userService, friendshipService);
        when(databaseRequestRepository.findOne(10L)).thenReturn(request);
        when(databaseRequestRepository.approveRequest(10L, 2L)).thenReturn(true);

        assertTrue(jdbcService.approveRequest(10L, 2L));
        assertEquals(FriendRequestStatus.APPROVED, request.getStatus());
        verify(databaseRequestRepository).approveRequest(10L, 2L);
        verify(friendshipRepository, never()).save(any(Friendship.class));
        verify(friendshipService).notifyObservers();
    }

    /** Production JDBC rejection keeps the original conditional update. */
    @Test
    void jdbcRejectionDelegatesToAtomicUpdate() {
        FriendRequestService jdbcService = new FriendRequestService(
                databaseRequestRepository, friendshipRepository, userService, friendshipService);
        when(databaseRequestRepository.findOne(10L)).thenReturn(request);
        when(databaseRequestRepository.rejectRequest(10L, 2L)).thenReturn(true);

        assertTrue(jdbcService.rejectRequest(10L, 2L));
        assertEquals(FriendRequestStatus.REJECTED, request.getStatus());
        verify(databaseRequestRepository).rejectRequest(10L, 2L);
        verify(friendshipRepository, never()).save(any(Friendship.class));
    }
}
