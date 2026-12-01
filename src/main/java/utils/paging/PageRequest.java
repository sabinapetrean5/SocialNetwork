
package utils.paging;

/**
 * Represents a request for a specific page of data.
 *
 * <p>Page numbering starts at zero, and the page size
 * must be greater than zero.</p>
 *
 * <p>Implements the Pageable interface and provides
 * immutable pagination parameters.</p>
 */
public class PageRequest implements Pageable {

    private final int pageNumber;
    private final int pageSize;

    /**
     * Creates a pagination request.
     *
     * @param pageNumber the zero-based index of the requested page
     * @param pageSize the maximum number of elements per page
     * @throws IllegalArgumentException if pageNumber is negative
     *         or pageSize is not positive
     */
    public PageRequest(int pageNumber, int pageSize) {
        if (pageNumber < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative."
            );
        }

        if (pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page size must be positive."
            );
        }

        this.pageNumber = pageNumber;
        this.pageSize = pageSize;
    }

    /**
     * Returns the index of the requested page.
     *
     * @return the zero-based page number
     */
    @Override
    public int getPageNumber() {
        return pageNumber;
    }

    /**
     * Returns the maximum number of elements per page.
     *
     * @return the page size
     */
    @Override
    public int getPageSize() {
        return pageSize;
    }
}
