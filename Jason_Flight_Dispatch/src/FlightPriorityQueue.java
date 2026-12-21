import java.util.ArrayList;

// Jason - Custom binary min-heap (Section 5.4).
// No java.util.PriorityQueue is used.
public class FlightPriorityQueue {
    private final ArrayList<Flight> heap = new ArrayList<>();

    // A smaller priority number ranks first. Earlier time breaks a tie.
    private int compare(Flight a, Flight b) {
        int result = Integer.compare(a.getPriority(), b.getPriority());
        if (result != 0) return result;
        result = Integer.compare(a.getDepartureTime(), b.getDepartureTime());
        if (result != 0) return result;
        // Deterministic tie-break when both values are equal.
        return a.getFlightNumber().compareTo(b.getFlightNumber());
    }

    public void enqueue(Flight flight) {
        if (flight == null || flight.getStatus() != Flight.Status.Waiting)
            throw new IllegalArgumentException("Only waiting flights can be queued.");
        heap.add(flight);
        siftUp(heap.size() - 1);
    }

    public Flight peek() {
        return isEmpty() ? null : heap.get(0);
    }

    public Flight dequeue() {
        return isEmpty() ? null : removeAt(0);
    }

    // Used when a waiting flight is cancelled.
    public boolean remove(String flightNumber) {
        for (int i = 0; i < heap.size(); i++) {
            if (heap.get(i).getFlightNumber().equals(flightNumber)) {
                removeAt(i);
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() { return heap.isEmpty(); }
    public int size() { return heap.size(); }

    private Flight removeAt(int index) {
        Flight removed = heap.get(index);
        Flight last = heap.remove(heap.size() - 1);
        if (index < heap.size()) {
            heap.set(index, last);
            int parent = (index - 1) / 2;
            if (index > 0 && compare(heap.get(index), heap.get(parent)) < 0)
                siftUp(index);
            else
                siftDown(index);
        }
        return removed;
    }

    private void siftUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (compare(heap.get(index), heap.get(parent)) >= 0) break;
            swap(index, parent);
            index = parent;
        }
    }

    private void siftDown(int index) {
        while (2 * index + 1 < heap.size()) {
            int left = 2 * index + 1;
            int right = left + 1;
            int smaller = left;
            if (right < heap.size() && compare(heap.get(right), heap.get(left)) < 0)
                smaller = right;
            if (compare(heap.get(index), heap.get(smaller)) <= 0) break;
            swap(index, smaller);
            index = smaller;
        }
    }

    private void swap(int a, int b) {
        Flight temp = heap.get(a);
        heap.set(a, heap.get(b));
        heap.set(b, temp);
    }
}
