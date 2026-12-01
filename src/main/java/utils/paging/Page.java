
package utils.paging;

/**
 * Defines the contract for a page of entities.
 *
 * @param <E> the type of elements contained in the page
 */
public interface Page<E> {

    /**
     * Returns the pagination information associated with this page.
     *
     * @return the pageable containing the page number and page size
     */
    Pageable getPageable();

    /**
     * Returns the elements contained in the current page.
     *
     * @return the elements of the current page
     */
    Iterable<E> getElements();

    /**
     * Returns the total number of elements across all pages.
     *
     * @return the total number of elements
     */
    int getTotalNumberOfElements();
}
