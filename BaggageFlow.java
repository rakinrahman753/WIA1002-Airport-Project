import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Sections 4.5 and 4.6. Keep one flow per flight for the whole session.
 * Pass the SAME waiting queue and per-flight hold used by FlightDispatch.
 * Check-in registers each bag once in the active map and enqueues it once.
 * The menu passes flight.getStatus() == Flight.Status.Boarding to each action.
 */
public final class BaggageFlow<B extends BaggageFlow.Bag> {
    /** Implement on the shared baggage record. Tag fields must remain stable. */
    public interface Bag {
        String id();
        String flightNumber();
        String gate();
        void load();    // Waiting -> Loaded
        void unload();  // Loaded -> Waiting
    }

    private final String flight;
    private final String gate;
    private final Queue<B> waiting;
    private final Stack<B> hold;
    private final Stack<Runnable> history;

    // A gate tag changes location only. All waiting bags stay in the same FIFO.
    // IDs are unique. If dispatch cancels and restores a flight, its tags survive.
    private final Set<String> routed = new HashSet<>();

    /** Convenience constructor for an isolated flight. */
    public BaggageFlow(String flight, String gate) {
        this(flight, gate, new Queue<>(), new Stack<>());
    }

    public BaggageFlow(String flight, String gate, Queue<B> waiting, Stack<B> hold) {
        this(flight, gate, waiting, hold, null);
    }

    /** Pass the shared undo stack to record one inverse per successful route, load or unload. */
    public BaggageFlow(String flight, String gate, Queue<B> waiting, Stack<B> hold,
                       Stack<Runnable> history) {
        if (blank(flight) || blank(gate)) throw new IllegalArgumentException("Missing flight or gate.");
        this.flight = flight;
        this.gate = gate;
        this.waiting = Objects.requireNonNull(waiting);
        this.hold = Objects.requireNonNull(hold);
        this.history = history;
    }

    private static boolean blank(String text) {
        return text == null || text.trim().isEmpty();
    }

    private boolean belongs(B bag) {
        return flight.equals(bag.flightNumber()) && gate.equals(bag.gate());
    }

    /** Use this instead of a second enqueue. The check-in module validates unique IDs. */
    public void checkIn(B bag) {
        if (bag == null || blank(bag.id()) || !belongs(bag)) {
            throw new IllegalArgumentException("Bag must be tagged for " + flight + " at " + gate + ".");
        }
        waiting.enqueue(bag);
    }

    private void requireBoarding(boolean boarding) {
        if (!boarding) throw new IllegalStateException(flight + " must be Boarding.");
    }

    /** 4.5. Find one path for this batch before changing any bag's location. */
    public String route(WeightedGraph map, String origin, boolean boarding) {
        requireBoarding(boarding);
        List<String> ids = new ArrayList<>();
        for (B bag : waiting) {
            if (belongs(bag) && !routed.contains(bag.id())) ids.add(bag.id());
        }
        if (ids.isEmpty()) throw new IllegalStateException("No bags left in the hall for this flight.");
        WeightedGraph.Path path = map.shortestPath(origin, gate);
        if (path == null) {
            throw new IllegalStateException("No path to " + gate + ". Bags remain in " + origin + ".");
        }
        routed.addAll(ids);
        if (history != null) history.push(() -> ids.forEach(routed::remove));
        return String.join(" -> ", path.zones) + "  |  " + path.time + " min"
                + "\nFIFO to " + gate + "  " + String.join(", ", ids);
    }

    /** 4.6. Take the first routed bag for this flight. Preserve other flights' order. */
    public B loadNext(boolean boarding) {
        requireBoarding(boarding);
        int index = 0;
        for (B bag : waiting) {
            if (belongs(bag) && routed.contains(bag.id())) break;
            index++;
        }
        if (index == waiting.size()) {
            throw new IllegalStateException("No bag at the gate. Check the route first.");
        }

        // Skip the prefix, remove the selected bag, then bring the prefix back.
        int position = index;
        rotate(position);
        B bag = waiting.dequeue();
        if (position > 0) rotate(waiting.size() - position);
        routed.remove(bag.id());
        bag.load();
        hold.push(bag);
        if (history != null) history.push(() -> {
            hold.pop();
            bag.unload();
            routed.add(bag.id());
            insertAt(position, bag);
        });
        return bag;
    }

    /** Pop the most recent load and put it first for reloading at this gate. */
    public B unloadLast(boolean boarding) {
        requireBoarding(boarding);
        if (hold.isEmpty()) throw new IllegalStateException("The hold is empty.");
        B bag = hold.pop();
        bag.unload();
        routed.add(bag.id());
        insertAt(0, bag);
        if (history != null) history.push(() -> {
            waiting.dequeue();
            routed.remove(bag.id());
            bag.load();
            hold.push(bag);
        });
        return bag;
    }

    private void rotate(int count) {
        for (int i = 0; i < count; i++) waiting.enqueue(waiting.dequeue());
    }

    private void insertAt(int index, B bag) {
        int count = waiting.size();
        rotate(index);
        waiting.enqueue(bag);
        rotate(count - index);
    }

    // Read the live structures so that cancellation, departure and undo are visible.
    private List<B> waitingBags(boolean atGate) {
        List<B> result = new ArrayList<>();
        for (B bag : waiting) {
            if (belongs(bag) && routed.contains(bag.id()) == atGate) result.add(bag);
        }
        return result;
    }

    public List<B> hallBags() { return waitingBags(false); }
    public List<B> gateBags() { return waitingBags(true); }

    public List<B> holdBags() {
        List<B> result = new ArrayList<>();
        for (B bag : hold) result.add(bag);
        return result;
    }

    public int hallCount() { return hallBags().size(); }
    public int gateCount() { return gateBags().size(); }
    public int holdCount() { return hold.size(); }
    public int activeCount() { return hallCount() + gateCount() + holdCount(); }

    /** Passenger removal. Keep unrelated bags in FIFO and LIFO order. */
    public int removeIf(Predicate<B> remove) {
        int removed = 0;
        int count = waiting.size();
        for (int i = 0; i < count; i++) {
            B bag = waiting.dequeue();
            if (belongs(bag) && remove.test(bag)) {
                routed.remove(bag.id());
                removed++;
            } else {
                waiting.enqueue(bag);
            }
        }
        Stack<B> kept = new Stack<>();
        while (!hold.isEmpty()) {
            B bag = hold.pop();
            if (remove.test(bag)) removed++;
            else kept.push(bag);
        }
        while (!kept.isEmpty()) hold.push(kept.pop());
        return removed;
    }

    // Standalone helpers. In the team menu, FlightDispatch handles departure and
    // cancellation directly on the shared containers and supplies its own undo.
    public int clear() { return removeIf(bag -> true); }

    public List<B> takeForDeparture() {
        for (B bag : waiting) {
            if (belongs(bag)) throw new IllegalStateException("Departure blocked. Route and load every bag first.");
        }
        List<B> delivered = new ArrayList<>();
        while (!hold.isEmpty()) delivered.add(hold.pop());
        return delivered;
    }

    /** Independent snapshot of this flight only, without shared history. */
    public BaggageFlow<B> copy(UnaryOperator<B> copyBag) {
        BaggageFlow<B> copy = new BaggageFlow<>(flight, gate);
        for (B bag : waiting) {
            if (!belongs(bag)) continue;
            copy.waiting.enqueue(copyBag.apply(bag));
            if (routed.contains(bag.id())) copy.routed.add(bag.id());
        }
        List<B> topFirst = holdBags();
        for (int i = topFirst.size() - 1; i >= 0; i--) copy.hold.push(copyBag.apply(topFirst.get(i)));
        return copy;
    }
}
