
package repository.database;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.User;
import exceptions.RepositoryException;
import repository.Repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository for friend requests stored in PostgreSQL.
 *
 * <p>Provides CRUD operations and transactional processing
 * of friend request approvals and rejections.</p>
 */
public class FriendRequestDbRepository
        implements Repository<Long, FriendRequest> {

    private final String url;
    private final String user;
    private final String password;
    private final Repository<Long, User> userRepository;

    /**
     * Creates a repository for friend requests.
     *
     * @param url database connection URL
     * @param user database username
     * @param password database password
     * @param userRepository repository used to retrieve users
     */
    public FriendRequestDbRepository(
            String url,
            String user,
            String password,
            Repository<Long, User> userRepository) {

        if (url == null || url.isBlank()
                || user == null
                || password == null
                || userRepository == null) {
            throw new IllegalArgumentException(
                    "Repository configuration cannot be null or invalid."
            );
        }

        this.url = url;
        this.user = user;
        this.password = password;
        this.userRepository = userRepository;
    }

    /**
     * Converts a database row into a friend request entity.
     *
     * @param rs result set positioned on a request row
     * @return the corresponding friend request
     * @throws SQLException if reading the row fails
     */
    private FriendRequest extractFriendRequest(ResultSet rs)
            throws SQLException {

        Long senderId = rs.getLong("from_id");
        Long receiverId = rs.getLong("to_id");

        User sender = userRepository.findOne(senderId);
        User receiver = userRepository.findOne(receiverId);

        if (sender == null || receiver == null) {
            throw new RepositoryException(
                    "Friend request references a missing user."
            );
        }

        return new FriendRequest(
                rs.getLong("id"),
                sender,
                receiver,
                FriendRequestStatus.valueOf(
                        rs.getString("status")
                ),
                rs.getTimestamp("date").toLocalDateTime()
        );
    }

    /**
     * Finds a friend request by its identifier.
     *
     * @param id request identifier
     * @return matching request or null if not found
     */
    @Override
    public FriendRequest findOne(Long id) {

        validateId(id);

        String sql = """
                SELECT id, from_id, to_id,
                       status, date
                FROM friend_requests
                WHERE id = ?
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password);
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return extractFriendRequest(rs);
                }
            }

            return null;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not find friend request: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Retrieves all friend requests ordered by identifier.
     *
     * @return all stored friend requests
     */
    @Override
    public Iterable<FriendRequest> findAll() {

        List<FriendRequest> requests = new ArrayList<>();

        String sql = """
                SELECT id, from_id, to_id,
                       status, date
                FROM friend_requests
                ORDER BY id
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password);
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                requests.add(extractFriendRequest(rs));
            }

            return requests;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not load friend requests: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Saves a new friend request with a database-generated ID.
     *
     * @param entity request to save
     * @return null on success, or entity if its ID already exists
     */
    @Override
    public FriendRequest save(FriendRequest entity) {

        validateRequest(entity);

        if (entity.getId() != null) {
            if (findOne(entity.getId()) != null) {
                return entity;
            }

            throw new IllegalArgumentException(
                    "New friend requests must not have a predefined ID."
            );
        }

        String sql = """
                INSERT INTO friend_requests
                    (from_id, to_id, status, date)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password);
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(
                    1, entity.getSender().getId()
            );

            statement.setLong(
                    2, entity.getReceiver().getId()
            );

            statement.setString(
                    3, entity.getStatus().name()
            );

            statement.setTimestamp(
                    4, Timestamp.valueOf(entity.getRequestDate())
            );

            try (ResultSet rs = statement.executeQuery()) {

                if (!rs.next()) {
                    throw new RepositoryException(
                            "Database did not return a generated request ID."
                    );
                }

                entity.setId(rs.getLong("id"));
            }

            return null;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not save friend request: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Updates the status of an existing pending request.
     *
     * <p>Only transitions from PENDING to REJECTED are
     * supported through this method. Approval must use
     * approveRequest to ensure transactional consistency.</p>
     *
     * @param entity request containing the new status
     * @return null if updated, or entity if no pending row exists
     */
    @Override
    public FriendRequest update(FriendRequest entity) {

        validateRequest(entity);

        if (entity.getId() == null) {
            throw new IllegalArgumentException(
                    "Request ID cannot be null."
            );
        }

        if (entity.getStatus() != FriendRequestStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "Use approveRequest for approval. "
                            + "Only rejection is supported by update."
            );
        }

        String sql = """
                UPDATE friend_requests
                SET status = 'REJECTED'
                WHERE id = ?
                  AND status = 'PENDING'
                  AND from_id = ?
                  AND to_id = ?
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password);
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, entity.getId());
            statement.setLong(2, entity.getSender().getId());
            statement.setLong(3, entity.getReceiver().getId());

            int affectedRows = statement.executeUpdate();

            return affectedRows == 1 ? null : entity;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not update friend request: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Deletes a friend request by its identifier.
     *
     * @param id request identifier
     * @return deleted request or null if not found
     */
    @Override
    public FriendRequest delete(Long id) {

        validateId(id);

        String sql = """
                DELETE FROM friend_requests
                WHERE id = ?
                RETURNING id, from_id, to_id,
                          status, date
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password);
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {

                if (rs.next()) {
                    return extractFriendRequest(rs);
                }

                return null;
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not delete friend request: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Approves a pending request and creates a friendship
     * within a single database transaction.
     *
     * <p>The request row is locked to prevent concurrent
     * approval or rejection. Only the receiver can approve.</p>
     *
     * @param requestId request identifier
     * @param receiverId identifier of the acting receiver
     * @return true if approval succeeded
     */
    public boolean approveRequest(
            Long requestId,
            Long receiverId) {

        validateId(requestId);
        validateId(receiverId);

        String selectSql = """
                SELECT from_id, to_id
                FROM friend_requests
                WHERE id = ?
                  AND status = 'PENDING'
                FOR UPDATE
                """;

        String insertSql = """
                INSERT INTO friendships
                    (id1, id2, friends_from)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (id1, id2) DO NOTHING
                """;

        String updateSql = """
                UPDATE friend_requests
                SET status = 'APPROVED'
                WHERE id = ?
                  AND to_id = ?
                  AND status = 'PENDING'
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password)) {

            connection.setAutoCommit(false);

            try {
                Long senderId;
                Long actualReceiverId;

                try (PreparedStatement statement =
                             connection.prepareStatement(selectSql)) {

                    statement.setLong(1, requestId);

                    try (ResultSet rs = statement.executeQuery()) {

                        if (!rs.next()) {
                            connection.rollback();
                            return false;
                        }

                        senderId = rs.getLong("from_id");
                        actualReceiverId = rs.getLong("to_id");
                    }
                }

                if (!receiverId.equals(actualReceiverId)) {
                    throw new IllegalArgumentException(
                            "Only the receiver can approve this request."
                    );
                }

                long firstId = Math.min(senderId, receiverId);
                long secondId = Math.max(senderId, receiverId);

                try (PreparedStatement statement =
                             connection.prepareStatement(insertSql)) {

                    statement.setLong(1, firstId);
                    statement.setLong(2, secondId);

                    if (statement.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(updateSql)) {

                    statement.setLong(1, requestId);
                    statement.setLong(2, receiverId);

                    if (statement.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }

                connection.commit();
                return true;

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not approve friend request: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Atomically rejects a pending friend request.
     *
     * <p>The receiver and pending status are checked
     * directly in the UPDATE statement.</p>
     *
     * @param requestId request identifier
     * @param receiverId identifier of the acting receiver
     * @return true if exactly one request was rejected
     */
    public boolean rejectRequest(
            Long requestId,
            Long receiverId) {

        validateId(requestId);
        validateId(receiverId);

        String sql = """
                UPDATE friend_requests
                SET status = 'REJECTED'
                WHERE id = ?
                  AND to_id = ?
                  AND status = 'PENDING'
                """;

        try (Connection connection =
                     DriverManager.getConnection(url, user, password);
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, requestId);
            statement.setLong(2, receiverId);

            return statement.executeUpdate() == 1;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Could not reject friend request: "
                            + e.getMessage(), e
            );
        }
    }

    /**
     * Validates a positive identifier.
     *
     * @param id identifier to validate
     */
    private void validateId(Long id) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "ID must be a positive number."
            );
        }
    }

    /**
     * Validates the basic structure of a friend request.
     *
     * @param request request to validate
     */
    private void validateRequest(FriendRequest request) {

        if (request == null
                || request.getSender() == null
                || request.getReceiver() == null
                || request.getSender().getId() == null
                || request.getReceiver().getId() == null
                || request.getStatus() == null
                || request.getRequestDate() == null) {

            throw new IllegalArgumentException(
                    "Friend request contains invalid or missing data."
            );
        }

        validateId(request.getSender().getId());
        validateId(request.getReceiver().getId());

        if (request.getSender().getId().equals(
                request.getReceiver().getId())) {

            throw new IllegalArgumentException(
                    "A user cannot send a friend request to themselves."
            );
        }
    }
}
