
package utils.paging;

/**
 * Defines the pagination parameters for retrieving data in pages.
 *
 * <p>Each page is identified by a zero-based page number
 * and a positive page size.</p>
 */
public interface Pageable {

    /**
     * Returns the index of the requested page.
     *
     * @return the zero-based page number
     */
    int getPageNumber();

    /**
     * Returns the maximum number of elements per page.
     *
     * @return the page size
     */
    int getPageSize();
}
