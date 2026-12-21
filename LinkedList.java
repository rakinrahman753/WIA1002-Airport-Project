import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Custom generic singly linked list, built from scratch (WIA1002 requirement 5.1).
 * It is the backbone of Queue<E> and Stack<E>.
 *
 * We keep a reference to BOTH head and tail, so adding at either end is O(1).
 * The class implements Iterable, so other members can loop with:
 *     for (Order o : list) { ... }
 */
public class LinkedList<E> implements Iterable<E> {

    /** One box in the chain: holds the data and a link to the next box. */
    private static class Node<E> {
        E data;
        Node<E> next;

        Node(E data) {
            this.data = data;
            this.next = null;
        }
    }

    private Node<E> head;   // first node
    private Node<E> tail;   // last node
    private int size;       // number of elements

    public LinkedList() {
        head = null;
        tail = null;
        size = 0;
    }

    // ---------------------------------------------------------------
    // Adding
    // ---------------------------------------------------------------

    /** Adds to the end of the list. O(1) */
    public void add(E data) {
        addLast(data);
    }

    /** Adds to the front of the list. O(1) */
    public void addFirst(E data) {
        Node<E> node = new Node<>(data);
        if (isEmpty()) {
            head = tail = node;
        } else {
            node.next = head;
            head = node;
        }
        size++;
    }

    /** Adds to the end of the list. O(1) because we keep a tail reference. */
    public void addLast(E data) {
        Node<E> node = new Node<>(data);
        if (isEmpty()) {
            head = tail = node;
        } else {
            tail.next = node;
            tail = node;
        }
        size++;
    }

    /**
     * Inserts at a given position (0 = front). O(n)
     * Useful for a priority queue built by "ordered insertion".
     */
    public void add(int index, E data) {
        if (index < 0 || index > size) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
        }
        if (index == 0) {
            addFirst(data);
        } else if (index == size) {
            addLast(data);
        } else {
            Node<E> prev = nodeAt(index - 1);
            Node<E> node = new Node<>(data);
            node.next = prev.next;
            prev.next = node;
            size++;
        }
    }

    // ---------------------------------------------------------------
    // Removing
    // ---------------------------------------------------------------

    /** Removes and returns the first element. O(1) */
    public E remove() {
        return removeFirst();
    }

    /** Removes and returns the first element. O(1) */
    public E removeFirst() {
        if (isEmpty()) {
            throw new NoSuchElementException("List is empty");
        }
        E data = head.data;
        head = head.next;
        size--;
        if (head == null) {
            tail = null;   // list became empty
        }
        return data;
    }

    /** Removes and returns the last element. O(n) because the list is singly linked. */
    public E removeLast() {
        if (isEmpty()) {
            throw new NoSuchElementException("List is empty");
        }
        if (size == 1) {
            return removeFirst();
        }
        Node<E> prev = nodeAt(size - 2);
        E data = tail.data;
        prev.next = null;
        tail = prev;
        size--;
        return data;
    }

    /** Removes and returns the element at a position. O(n) */
    public E removeAt(int index) {
        checkIndex(index);
        if (index == 0) {
            return removeFirst();
        }
        Node<E> prev = nodeAt(index - 1);
        Node<E> target = prev.next;
        prev.next = target.next;
        if (target == tail) {
            tail = prev;
        }
        size--;
        return target.data;
    }

    /**
     * Removes the first element equal to the given one (uses equals()).
     * Returns true if something was removed. O(n)
     * Useful e.g. when an order is cancelled and its items must be removed.
     */
    public boolean remove(E data) {
        Node<E> prev = null;
        Node<E> current = head;
        while (current != null) {
            if (same(current.data, data)) {
                if (prev == null) {
                    head = current.next;
                } else {
                    prev.next = current.next;
                }
                if (current == tail) {
                    tail = prev;
                }
                size--;
                return true;
            }
            prev = current;
            current = current.next;
        }
        return false;
    }

    /** Removes everything. O(1) */
    public void clear() {
        head = tail = null;
        size = 0;
    }

    // ---------------------------------------------------------------
    // Looking without removing
    // ---------------------------------------------------------------

    /** Returns the first element without removing it. O(1) */
    public E peek() {
        return peekFirst();
    }

    /** Returns the first element without removing it. O(1) */
    public E peekFirst() {
        if (isEmpty()) {
            throw new NoSuchElementException("List is empty");
        }
        return head.data;
    }

    /** Returns the last element without removing it. O(1) */
    public E peekLast() {
        if (isEmpty()) {
            throw new NoSuchElementException("List is empty");
        }
        return tail.data;
    }

    /** Returns the element at a position. O(n) */
    public E get(int index) {
        checkIndex(index);
        return nodeAt(index).data;
    }

    /** Replaces the element at a position. O(n) */
    public void set(int index, E data) {
        checkIndex(index);
        nodeAt(index).data = data;
    }

    /** True if the list contains the element (uses equals()). O(n) */
    public boolean contains(E data) {
        return indexOf(data) != -1;
    }

    /** Position of the first matching element, or -1. O(n) */
    public int indexOf(E data) {
        int i = 0;
        for (Node<E> cur = head; cur != null; cur = cur.next) {
            if (same(cur.data, data)) {
                return i;
            }
            i++;
        }
        return -1;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    // ---------------------------------------------------------------
    // Traversal
    // ---------------------------------------------------------------

    /** Lets other classes use: for (E x : list) { ... }  (traversal is O(n)) */
    @Override
    public Iterator<E> iterator() {
        return new Iterator<E>() {
            private Node<E> current = head;

            @Override
            public boolean hasNext() {
                return current != null;
            }

            @Override
            public E next() {
                if (current == null) {
                    throw new NoSuchElementException();
                }
                E data = current.data;
                current = current.next;
                return data;
            }
        };
    }

    /** Example output: [A, B, C] */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("[");
        for (Node<E> cur = head; cur != null; cur = cur.next) {
            sb.append(cur.data);
            if (cur.next != null) {
                sb.append(", ");
            }
        }
        return sb.append("]").toString();
    }

    // ---------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------

    private Node<E> nodeAt(int index) {
        Node<E> cur = head;
        for (int i = 0; i < index; i++) {
            cur = cur.next;
        }
        return cur;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
        }
    }

    private boolean same(E a, E b) {
        return (a == null) ? b == null : a.equals(b);
    }
}
