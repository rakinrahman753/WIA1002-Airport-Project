import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

// Standalone test fixtures only: do not copy this file into the group submission.
public class FlightDispatchTest {
    private static int checks;

    private static class Passenger {
        String flight;
        Passenger(String flight) { this.flight = flight; }
    }
    private static class Bag {
        String id, flight, status = "Waiting";
        Bag(String id, String flight) { this.id = id; this.flight = flight; }
    }
    // Minimal linked nodes for testing the ports without Rakin's source code.
    private static class Node<E> {
        E item;
        Node<E> next;
        Node(E item) { this.item = item; }
    }
    private static class TestQueue<E> implements FlightDispatch.QueuePort<E> {
        Node<E> first, last;
        public void enqueue(E item) {
            Node<E> node = new Node<>(item);
            if (last == null) first = node;
            else last.next = node;
            last = node;
        }
        public E dequeue() {
            if (first == null) return null;
            E item = first.item;
            first = first.next;
            if (first == null) last = null;
            return item;
        }
        public boolean isEmpty() { return first == null; }
    }
    private static class TestStack<E> implements FlightDispatch.StackPort<E> {
        Node<E> top;
        public void push(E item) {
            Node<E> node = new Node<>(item);
            node.next = top;
            top = node;
        }
        public E pop() {
            if (top == null) return null;
            E item = top.item;
            top = top.next;
            return item;
        }
        public boolean isEmpty() { return top == null; }
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) throw new AssertionError(label);
    }

    private static void print(FlightDispatch.Result result) {
        System.out.println(result.getMessage());
    }

    private static void testHeap() {
        FlightPriorityQueue heap = new FlightPriorityQueue();
        ArrayList<Flight> expected = new ArrayList<>();
        Random random = new Random(42);
        for (int i = 0; i < 250; i++) {
            Flight flight = new Flight("F" + i, "KUL", random.nextInt(50),
                    1 + random.nextInt(2), "A1");
            heap.enqueue(flight);
            expected.add(flight);
        }
        for (int i = 0; i < 250; i += 3) {
            String number = "F" + i;
            check(heap.remove(number), "Heap arbitrary cancellation " + number);
            expected.removeIf(f -> f.getFlightNumber().equals(number));
        }
        expected.sort(Comparator.comparingInt(Flight::getPriority)
                .thenComparingInt(Flight::getDepartureTime)
                .thenComparing(Flight::getFlightNumber));
        for (Flight flight : expected)
            check(heap.dequeue() == flight, "Heap priority/order " + flight.getFlightNumber());
        check(heap.isEmpty() && heap.dequeue() == null && heap.peek() == null, "Empty heap");
        check(!heap.remove("missing"), "Missing heap item");
        System.out.println("Custom heap ordering and arbitrary removals: PASS");
    }

    public static void main(String[] args) {
        testHeap();
        Map<String, Passenger> passengers = new HashMap<>();
        Map<String, Bag> bags = new HashMap<>();
        TestQueue<Bag> queue = new TestQueue<>();
        Map<String, TestStack<Bag>> holds = new HashMap<>();
        FlightDispatch<Passenger, Bag> dispatch = new FlightDispatch<>(
                passengers, bags, queue, f -> holds.computeIfAbsent(f, k -> new TestStack<>()),
                p -> p.flight, b -> b.flight, b -> b.id,
                b -> b.status = "Delivered", b -> b.status = "Loaded");

        Flight normal = new Flight("MH300", "Tokyo", 800, 2, "A1");
        Flight urgentLate = new Flight("MH200", "Bangkok", 1100, 1, "A1");
        Flight urgentEarly = new Flight("MH100", "Singapore", 900, 1, "A1");
        Flight other = new Flight("MH400", "Seoul", 1200, 2, "B2");
        dispatch.preloadFlight(normal);
        dispatch.preloadFlight(urgentLate);
        dispatch.preloadFlight(urgentEarly);
        dispatch.preloadFlight(other);
        check(dispatch.peekNextFlight() == urgentEarly, "Urgency, then time");
        try {
            dispatch.preloadFlight(normal);
            throw new AssertionError("Duplicate accepted");
        } catch (IllegalArgumentException expected) { checks++; }

        Bag b1 = new Bag("B1", "MH100");
        Bag b2 = new Bag("B2", "MH400");
        Bag b3 = new Bag("B3", "MH100");
        Bag b4 = new Bag("B4", "MH200");
        for (Bag bag : new Bag[]{b1,b2,b3,b4}) {
            bags.put(bag.id, bag);
            queue.enqueue(bag);
        }
        passengers.put("P1", new Passenger("MH100"));
        passengers.put("P2", new Passenger("MH400"));
        passengers.put("P3", new Passenger("MH200"));

        FlightDispatch.Result assign = dispatch.assignNextFlight();
        print(assign);
        check(assign.isSuccess() && urgentEarly.getStatus() == Flight.Status.Boarding, "Boarding");
        check(!dispatch.isGateFree("A1"), "Gate occupied");
        check(!dispatch.assignNextFlight().isSuccess() && dispatch.peekNextFlight() == urgentLate,
                "Occupied gate does not drop next flight");
        check(!dispatch.departFlight("MH300").isSuccess(), "Cannot depart Waiting flight");

        // Simulate Xu's route/load operation (only MH100).
        check(queue.dequeue() == b1, "FIFO bag 1");
        b1.status = "Loaded";
        holds.computeIfAbsent("MH100", k -> new TestStack<>()).push(b1);
        check(!dispatch.departFlight("MH100").isSuccess(), "Unloaded baggage blocks departure");
        check(holds.get("MH100").top.item == b1, "Failed departure restores hold");
        check(queue.dequeue() == b2, "FIFO bag 2");
        check(queue.dequeue() == b3, "FIFO bag 3");
        check(queue.dequeue() == b4, "FIFO bag 4");
        queue.enqueue(b2);
        queue.enqueue(b4);
        b3.status = "Loaded";
        holds.get("MH100").push(b3);

        FlightDispatch.Result departed = dispatch.departFlight("MH100");
        print(departed);
        check(departed.isSuccess() && urgentEarly.getStatus() == Flight.Status.Departed,
                "Departure state");
        check(dispatch.isGateFree("A1") && holds.get("MH100").isEmpty(), "Release gate and hold");
        check(!bags.containsKey("B1") && !bags.containsKey("B3") && bags.size() == 2,
                "Remove only departed baggage");
        check("Delivered".equals(b1.status) && "Delivered".equals(b3.status), "Delivered status");
        check(!dispatch.cancelFlight("MH100").isSuccess(), "Cannot cancel departed flight");

        departed.getUndo().run();
        check(urgentEarly.getStatus() == Flight.Status.Boarding && !dispatch.isGateFree("A1"),
                "Undo departure gate and state");
        check(bags.size() == 4 && "Loaded".equals(b3.status), "Undo departure baggage");
        check(holds.get("MH100").pop() == b3 && holds.get("MH100").pop() == b1,
                "Undo restores exact LIFO order");
        holds.get("MH100").push(b1);
        holds.get("MH100").push(b3);

        FlightDispatch.Result boardedCancel = dispatch.cancelFlight("MH100");
        print(boardedCancel);
        check(boardedCancel.isSuccess() && urgentEarly.getStatus() == Flight.Status.Cancelled,
                "Cancel Boarding flight");
        check(!passengers.containsKey("P1") && !bags.containsKey("B1") && !bags.containsKey("B3"),
                "Cancel linked passenger and bags");
        check(dispatch.isGateFree("A1") && holds.get("MH100").isEmpty(), "Cancel clears gate and hold");
        boardedCancel.getUndo().run();
        check(passengers.containsKey("P1") && bags.size() == 4 && !dispatch.isGateFree("A1"),
                "Undo Boarding cancellation");
        check(holds.get("MH100").top.item == b3, "Undo restores hold");

        // Cancel a waiting flight while a different flight occupies its gate.
        FlightDispatch.Result cancel = dispatch.cancelFlight("MH200");
        print(cancel);
        check(cancel.isSuccess() && urgentLate.getStatus() == Flight.Status.Cancelled,
                "Cancel Waiting flight");
        check(dispatch.peekNextFlight() == normal && !dispatch.isGateFree("A1"),
                "Heap removal does not release another flight's gate");
        check(!passengers.containsKey("P3") && !bags.containsKey("B4"), "Remove waiting flight records");
        check(queue.first.item == b2 && queue.first.next == null, "Keep remaining FIFO");
        cancel.getUndo().run();
        check(dispatch.peekNextFlight() == urgentLate && passengers.containsKey("P3"),
                "Undo waiting cancellation restores heap");
        check(queue.dequeue() == b2 && queue.dequeue() == b4 && queue.isEmpty(),
                "Undo cancellation restores FIFO");
        queue.enqueue(b2);
        queue.enqueue(b4);

        // Depart then assign again to demonstrate actual gate reuse.
        check(dispatch.departFlight("MH100").isSuccess(), "Final departure");
        FlightDispatch.Result next = dispatch.assignNextFlight();
        print(next);
        check(next.isSuccess() && next.getFlight() == urgentLate, "Gate reused by next flight");
        next.getUndo().run();
        check(dispatch.peekNextFlight() == urgentLate && dispatch.isGateFree("A1"), "Undo assign");
        check(!dispatch.cancelFlight("UNKNOWN").isSuccess(), "Unknown flight");
        check(!dispatch.departFlight("UNKNOWN").isSuccess(), "Unknown departure");
        System.out.println("All " + checks + " checks passed.");
    }
}
