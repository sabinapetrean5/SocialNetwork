
package repository;

import domain.Entity;
import utils.paging.Page;
import utils.paging.Pageable;

/**
 * Defines a repository that supports paginated retrieval of entities.
 *
 * @param <ID> the identifier type
 * @param <E> the entity type
 */
public interface PagingRepository<ID, E extends Entity<ID>>
        extends Repository<ID, E> {

    /**
     * Retrieves a page of entities.
     *
     * @param pageable the requested page number and size
     * @return the page containing the requested entities
     * @throws IllegalArgumentException if pageable is null or invalid
     */
    Page<E> findAllOnPage(Pageable pageable);
}
