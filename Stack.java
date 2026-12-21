import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Stack (LIFO - Last In, First Out), built on our custom LinkedList (requirement 5.3).
 *
 * Used for:
 *  1. Packing items into the shipping box - the last item packed is the
 *     first item unpacked, so "remove last packed item" is just pop().
 *  2. Undo history - the most recent operation is undone first.
 *
 * We use the FRONT of the linked list as the top of the stack,
 * so push and pop are both O(1).
 */
public class Stack<E> implements Iterable<E> {

    private final LinkedList<E> list = new LinkedList<>();

    /** Puts an element on top. O(1) */
    public void push(E data) {
        list.addFirst(data);
    }

    /** Removes and returns the top element. O(1) */
    public E pop() {
        if (isEmpty()) {
            throw new NoSuchElementException("Stack is empty");
        }
        return list.removeFirst();
    }

    /** Returns the top element without removing it. O(1) */
    public E peek() {
        if (isEmpty()) {
            throw new NoSuchElementException("Stack is empty");
        }
        return list.peekFirst();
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

    /** Loops from TOP to BOTTOM without removing anything (for displaying the box). */
    @Override
    public Iterator<E> iterator() {
        return list.iterator();
    }

    /** Example: Top -> [C, B, A] */
    @Override
    public String toString() {
        return "Top -> " + list;
    }
}
