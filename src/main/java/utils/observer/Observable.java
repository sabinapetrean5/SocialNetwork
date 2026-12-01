
package utils.observer;

/**
 * Defines an observable component that notifies
 * registered observers when its data changes.
 */
public interface Observable {

    /**
     * Registers an observer.
     *
     * @param observer the observer to register
     */
    void addObserver(Observer observer);

    /**
     * Removes a registered observer.
     *
     * @param observer the observer to remove
     */
    void removeObserver(Observer observer);

    /**
     * Notifies all registered observers.
     */
    void notifyObservers();
}
