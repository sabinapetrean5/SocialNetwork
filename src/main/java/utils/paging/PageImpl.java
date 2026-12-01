
package utils.paging;

/**
 * Represents an implementation of a page containing a subset of elements.
 *
 * @param <E> the type of elements contained in the page
 */
public class PageImpl<E> implements Page<E> {

    private final Pageable pageable;
    private final Iterable<E> elements;
    private final int totalNumberOfElements;

    /**
     * Creates a page with the specified pagination information,
     * elements, and total number of elements.
     *
     * @param pageable the pagination information
     * @param elements the elements contained in the current page
     * @param totalNumberOfElements the total number of elements across all pages
     */
    public PageImpl(Pageable pageable, Iterable<E> elements, int totalNumberOfElements) {
        this.pageable = pageable;
        this.elements = elements;
        this.totalNumberOfElements = totalNumberOfElements;
    }

    /**
     * Returns the pagination information.
     *
     * @return the pageable associated with this page
     */
    @Override
    public Pageable getPageable() {
        return pageable;
    }

    /**
     * Returns the elements contained in the current page.
     *
     * @return the elements of the current page
     */
    @Override
    public Iterable<E> getElements() {
        return elements;
    }

    /**
     * Returns the total number of elements across all pages.
     *
     * @return the total number of elements
     */
    @Override
    public int getTotalNumberOfElements() {
        return totalNumberOfElements;
    }
}
