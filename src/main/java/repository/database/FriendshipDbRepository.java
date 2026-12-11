package repository.database;

import domain.Friendship;
import domain.User;
import exceptions.RepositoryException;
import repository.PagingRepository;
import repository.Repository;
import utils.Tuple;
import utils.paging.Page;
import utils.paging.PageImpl;
import utils.paging.Pageable;
import validation.Validator;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** JDBC repository for normalized, undirected friendships. */
public class FriendshipDbRepository implements PagingRepository<Tuple<Long, Long>, Friendship> {
    private final Validator<Friendship> validator;
    private final String url, user, password;
    private final Repository<Long, User> userRepository;

    /** Creates the repository with its validator and database configuration.
     * @param validator friendship validator
     * @param url JDBC URL
     * @param user database username
     * @param password database password
     * @param userRepository user repository
     */
    public FriendshipDbRepository(Validator<Friendship> validator, String url,
                                  String user, String password, Repository<Long, User> userRepository) {
        this.validator = validator;
        this.url = url;
        this.user = user;
        this.password = password;
        this.userRepository = userRepository;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private Friendship extract(ResultSet rs) throws SQLException {
        long a = rs.getLong("id1"), b = rs.getLong("id2");
        User first = userRepository.findOne(a), second = userRepository.findOne(b);
        if (first == null || second == null) {
            throw new RepositoryException("Friendship references a missing user.");
        }
        return new Friendship(new Tuple<>(a, b), first, second,
                rs.getTimestamp("friends_from").toLocalDateTime());
    }

    private void bindId(PreparedStatement statement, Tuple<Long, Long> id) throws SQLException {
        if (id == null || id.getT1() == null || id.getT2() == null) {
            throw new IllegalArgumentException("Friendship ID cannot be null.");
        }
        statement.setLong(1, Math.min(id.getT1(), id.getT2()));
        statement.setLong(2, Math.max(id.getT1(), id.getT2()));
    }

    /** {@inheritDoc} */
    @Override
    public Friendship findOne(Tuple<Long, Long> id) {
        String sql = "SELECT id1, id2, friends_from FROM friendships WHERE id1 = ? AND id2 = ?";
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(sql)) {
            bindId(s, id);
            try (ResultSet rs = s.executeQuery()) {
                return rs.next() ? extract(rs) : null;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Could not find friendship: " + e.getMessage(), e);
        }
    }

    /**
     * Loads all friendships with both users in a single SQL query.
     *
     * @return the stored friendships ordered by identifier
     */
    @Override
    public Iterable<Friendship> findAll() {
        List<Friendship> result = new ArrayList<>();
        String sql = """
                SELECT f.id1, f.id2, f.friends_from,
                       a.first_name AS first_a, a.last_name AS last_a,
                       b.first_name AS first_b, b.last_name AS last_b
                FROM friendships f
                JOIN users a ON a.id = f.id1
                JOIN users b ON b.id = f.id2
                ORDER BY f.id1, f.id2
                """;
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(sql);
             ResultSet rs = s.executeQuery()) {
            while (rs.next()) {
                long a = rs.getLong("id1"), b = rs.getLong("id2");
                User first = new User(rs.getString("first_a"), rs.getString("last_a"), a);
                User second = new User(rs.getString("first_b"), rs.getString("last_b"), b);
                result.add(new Friendship(new Tuple<>(a, b), first, second,
                        rs.getTimestamp("friends_from").toLocalDateTime()));
            }
            return result;
        } catch (SQLException e) {
            throw new RepositoryException("Could not load friendships: " + e.getMessage(), e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Friendship save(Friendship entity) {
        validator.validate(entity);
        String sql = "INSERT INTO friendships (id1, id2, friends_from) VALUES (?, ?, ?) ON CONFLICT (id1, id2) DO NOTHING";
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(sql)) {
            bindId(s, entity.getId());
            s.setTimestamp(3, Timestamp.valueOf(entity.getFriendshipDate()));
            return s.executeUpdate() == 1 ? null : entity;
        } catch (SQLException e) {
            throw new RepositoryException("Could not save friendship: " + e.getMessage(), e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Friendship update(Friendship entity) {
        validator.validate(entity);
        String sql = "UPDATE friendships SET friends_from = ? WHERE id1 = ? AND id2 = ?";
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setTimestamp(1, Timestamp.valueOf(entity.getFriendshipDate()));
            s.setLong(2, Math.min(entity.getId().getT1(), entity.getId().getT2()));
            s.setLong(3, Math.max(entity.getId().getT1(), entity.getId().getT2()));
            return s.executeUpdate() == 1 ? null : entity;
        } catch (SQLException e) {
            throw new RepositoryException("Could not update friendship: " + e.getMessage(), e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Friendship delete(Tuple<Long, Long> id) {
        Friendship existing = findOne(id);
        if (existing == null) return null;
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(
                "DELETE FROM friendships WHERE id1 = ? AND id2 = ?")) {
            bindId(s, id);
            return s.executeUpdate() == 1 ? existing : null;
        } catch (SQLException e) {
            throw new RepositoryException("Could not delete friendship: " + e.getMessage(), e);
        }
    }

    private void validatePage(Pageable p) {
        if (p == null || p.getPageNumber() < 0 || p.getPageSize() <= 0)
            throw new IllegalArgumentException("Invalid pagination parameters.");
    }

    /** {@inheritDoc} */
    @Override
    public Page<Friendship> findAllOnPage(Pageable pageable) {
        validatePage(pageable);
        List<Friendship> result = new ArrayList<>();
        try (Connection c = connect();
             PreparedStatement count = c.prepareStatement("SELECT COUNT(*) FROM friendships");
             PreparedStatement page = c.prepareStatement("SELECT id1, id2, friends_from FROM friendships ORDER BY id1, id2 LIMIT ? OFFSET ?")) {
            int total;
            try (ResultSet rs = count.executeQuery()) { rs.next(); total = rs.getInt(1); }
            page.setInt(1, pageable.getPageSize());
            page.setLong(2, (long) pageable.getPageNumber() * pageable.getPageSize());
            try (ResultSet rs = page.executeQuery()) { while (rs.next()) result.add(extract(rs)); }
            return new PageImpl<>(pageable, result, total);
        } catch (SQLException e) {
            throw new RepositoryException("Could not load friendship page: " + e.getMessage(), e);
        }
    }

    /** Returns one page of friends of a user, in either direction.
     * @param userId selected user's identifier
     * @param pageable pagination parameters
     * @return page of friends and total friend count
     */
    public Page<User> findFriendsOnPage(Long userId, Pageable pageable) {
        validatePage(pageable);
        if (userId == null) throw new IllegalArgumentException("User ID cannot be null.");
        String countSql = "SELECT COUNT(*) FROM friendships WHERE id1 = ? OR id2 = ?";
        String pageSql = """
                SELECT u.id, u.first_name, u.last_name
                FROM friendships f
                JOIN users u ON u.id = CASE WHEN f.id1 = ? THEN f.id2 ELSE f.id1 END
                WHERE f.id1 = ? OR f.id2 = ?
                ORDER BY u.id LIMIT ? OFFSET ?
                """;
        List<User> result = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement count = c.prepareStatement(countSql);
             PreparedStatement page = c.prepareStatement(pageSql)) {
            count.setLong(1, userId);
            count.setLong(2, userId);
            int total;
            try (ResultSet rs = count.executeQuery()) { rs.next(); total = rs.getInt(1); }
            page.setLong(1, userId);
            page.setLong(2, userId);
            page.setLong(3, userId);
            page.setInt(4, pageable.getPageSize());
            page.setLong(5, (long) pageable.getPageNumber() * pageable.getPageSize());
            try (ResultSet rs = page.executeQuery()) {
                while (rs.next()) result.add(new User(rs.getString("first_name"), rs.getString("last_name"), rs.getLong("id")));
            }
            return new PageImpl<>(pageable, result, total);
        } catch (SQLException e) {
            throw new RepositoryException("Could not load friends: " + e.getMessage(), e);
        }
    }
}
