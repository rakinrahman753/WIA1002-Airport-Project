import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Queue (FIFO - First In, First Out), built on our custom LinkedList (requirement 5.2).
 *
 * Used for: items waiting to be picked.
 * Why a queue? The first item ordered must be the first item picked
 * (first-come, first-served) - exactly what FIFO gives us.
 *
 * enqueue  -> adds at the BACK  (LinkedList.addLast)     O(1)
 * dequeue  -> removes from FRONT (LinkedList.removeFirst) O(1)
 */
public class Queue<E> implements Iterable<E> {

    private final LinkedList<E> list = new LinkedList<>();

    /** Adds an element to the back of the queue. O(1) */
    public void enqueue(E data) {
        list.addLast(data);
    }

    /** Removes and returns the element at the front. O(1) */
    public E dequeue() {
        if (isEmpty()) {
            throw new NoSuchElementException("Queue is empty");
        }
        return list.removeFirst();
    }

    /** Returns the front element without removing it. O(1) */
    public E peek() {
        if (isEmpty()) {
            throw new NoSuchElementException("Queue is empty");
        }
        return list.peekFirst();
    }

    /** Removes a specific element from anywhere in the queue (e.g. a cancelled order's item). O(n) */
    public boolean remove(E data) {
        return list.remove(data);
    }

    public boolean isEmpty() {
        return list.isEmpty();
    }

    public int size() {
        return list.size();
    }

    public void clear() {
        list.clear();
    }

    /** Loops from front to back without removing anything (for "view items waiting"). */
    @Override
    public Iterator<E> iterator() {
        return list.iterator();
    }

    /** Example: Front -> [A, B, C] <- Back */
    @Override
    public String toString() {
        return "Front -> " + list + " <- Back";
    }
}
