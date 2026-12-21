import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Consumer;

// Jason - Sections 4.4, 4.7, 4.8.
// P and B are Olindo's Passenger and Baggage classes.
// QueuePort and StackPort adapt Rakin's custom Queue and Stack;
// they do not implement or replace those data structures.
public class FlightDispatch<P, B> {
    public interface QueuePort<E> {
        void enqueue(E item);
        E dequeue();
        boolean isEmpty();
    }

    public interface StackPort<E> {
        void push(E item);
        E pop();
        boolean isEmpty();
    }

    public static class Result {
        private final boolean success;
        private final String message;
        private final Flight flight;
        private final Runnable undo;
        private Result(boolean success, String message, Flight flight, Runnable undo) {
            this.success = success;
            this.message = message;
            this.flight = flight;
            this.undo = undo;
        }
        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public Flight getFlight() { return flight; }
        // Push successful actions onto Rakin's undo stack.
        public Runnable getUndo() { return undo; }

        @Override
        public String toString() { return message; }
    }

    private final Map<String, Flight> flights = new HashMap<>();
    private final FlightPriorityQueue waitingFlights = new FlightPriorityQueue();
    private final Map<String, String> occupiedGates = new HashMap<>();

    // References to the same active collections as check-in and baggage routing.
    private final Map<String, P> passengers;
    private final Map<String, B> baggage;
    private final QueuePort<B> waitingBags;
    private final Function<String, StackPort<B>> holdForFlight;
    private final Function<P, String> passengerFlight;
    private final Function<B, String> baggageFlight;
    private final Function<B, String> bagId;
    private final Consumer<B> markDelivered;
    private final Consumer<B> markLoaded;

    public FlightDispatch(Map<String, P> passengers, Map<String, B> baggage,
                          QueuePort<B> waitingBags,
                          Function<String, StackPort<B>> holdForFlight,
                          Function<P, String> passengerFlight,
                          Function<B, String> baggageFlight,
                          Function<B, String> bagId,
                          Consumer<B> markDelivered, Consumer<B> markLoaded) {
        this.passengers = Objects.requireNonNull(passengers);
        this.baggage = Objects.requireNonNull(baggage);
        this.waitingBags = Objects.requireNonNull(waitingBags);
        this.holdForFlight = Objects.requireNonNull(holdForFlight);
        this.passengerFlight = Objects.requireNonNull(passengerFlight);
        this.baggageFlight = Objects.requireNonNull(baggageFlight);
        this.bagId = Objects.requireNonNull(bagId);
        this.markDelivered = Objects.requireNonNull(markDelivered);
        this.markLoaded = Objects.requireNonNull(markLoaded);
    }

    // For Polash's sample data only; not a separate main-menu operation.
    public void preloadFlight(Flight flight) {
        Objects.requireNonNull(flight);
        String number = flight.getFlightNumber();
        if (flights.containsKey(number))
            throw new IllegalArgumentException("Duplicate flight number: " + number);
        if (flight.getStatus() != Flight.Status.Waiting)
            throw new IllegalArgumentException("Preloaded flight must be Waiting.");
        waitingFlights.enqueue(flight);
        flights.put(number, flight);
    }

    public Flight findFlight(String flightNumber) {
        return flights.get(flightNumber);
    }

    public Map<String, Flight> getFlights() {
        return Collections.unmodifiableMap(flights);
    }

    public boolean isGateFree(String gate) {
        return !occupiedGates.containsKey(gate);
    }

    public Flight peekNextFlight() {
        return waitingFlights.peek();
    }

    // 4.4: Highest priority first; earlier departure time breaks ties.
    public Result assignNextFlight() {
        Flight flight = waitingFlights.peek();
        if (flight == null) return failure("No waiting flights.");
        String gate = flight.getDepartureGate();
        String number = flight.getFlightNumber();
        if (!isGateFree(gate))
            return failure("Gate " + gate + " is occupied. " + number
                    + " remains next in the priority queue.");

        waitingFlights.dequeue();
        occupiedGates.put(gate, number);
        flight.setStatus(Flight.Status.Boarding);

        return success(number + " is now Boarding at " + gate + ".", flight, () -> {
            occupiedGates.remove(gate);
            flight.setStatus(Flight.Status.Waiting);
            waitingFlights.enqueue(flight);
        });
    }

    // 4.7: Depart only a Boarding flight, clear loaded bags and release its gate.
    public Result departFlight(String flightNumber) {
        Flight flight = findFlight(flightNumber);
        if (flight == null) return failure("Flight not found.");
        if (flight.getStatus() != Flight.Status.Boarding)
            return failure("Only a Boarding flight can depart.");

        StackPort<B> hold = holdForFlight.apply(flightNumber);
        List<B> loaded = drainHold(hold); // top to bottom
        Map<String, B> delivered = new HashMap<>();
        for (B bag : loaded) {
            String id = bagId.apply(bag);
            if (!flightNumber.equals(baggageFlight.apply(bag))
                    || baggage.get(id) != bag || delivered.put(id, bag) != null) {
                restoreHold(hold, loaded);
                return failure("Incorrect baggage in the aircraft hold.");
            }
        }

        // Do not leave a checked-in bag behind in an active structure.
        for (Map.Entry<String, B> entry : baggage.entrySet()) {
            if (flightNumber.equals(baggageFlight.apply(entry.getValue()))
                    && !delivered.containsKey(entry.getKey())) {
                restoreHold(hold, loaded);
                return failure("All baggage for this flight must be loaded before departure.");
            }
        }

        for (B bag : loaded) {
            baggage.remove(bagId.apply(bag));
            markDelivered.accept(bag);
        }
        String gate = flight.getDepartureGate();
        occupiedGates.remove(gate);
        flight.setStatus(Flight.Status.Departed);

        return success(flightNumber + " has Departed. " + loaded.size()
                + " bag(s) delivered; gate " + gate + " is free.", flight, () -> {
            flight.setStatus(Flight.Status.Boarding);
            occupiedGates.put(gate, flightNumber);
            for (B bag : loaded) markLoaded.accept(bag);
            baggage.putAll(delivered);
            restoreHold(hold, loaded);
        });
    }

    // 4.8: Cancel Waiting/Boarding flights; remove linked active passengers and bags.
    public Result cancelFlight(String flightNumber) {
        Flight flight = findFlight(flightNumber);
        if (flight == null) return failure("Flight not found.");
        Flight.Status oldStatus = flight.getStatus();
        if (oldStatus != Flight.Status.Waiting && oldStatus != Flight.Status.Boarding)
            return failure("Only Waiting or Boarding flights can be cancelled.");

        Map<String, P> removedPassengers = new HashMap<>();
        Map<String, B> removedBags = new HashMap<>();
        for (Map.Entry<String, P> entry : passengers.entrySet())
            if (flightNumber.equals(passengerFlight.apply(entry.getValue())))
                removedPassengers.put(entry.getKey(), entry.getValue());
        for (Map.Entry<String, B> entry : baggage.entrySet())
            if (flightNumber.equals(baggageFlight.apply(entry.getValue())))
                removedBags.put(entry.getKey(), entry.getValue());

        // Save exact FIFO order for Undo, keeping other flights' bags in order.
        List<B> beforeQueue = drainQueue();
        for (B bag : beforeQueue)
            if (!flightNumber.equals(baggageFlight.apply(bag)))
                waitingBags.enqueue(bag);

        StackPort<B> hold = holdForFlight.apply(flightNumber);
        List<B> loaded = drainHold(hold);

        for (String id : removedPassengers.keySet()) passengers.remove(id);
        for (String id : removedBags.keySet()) baggage.remove(id);

        String gate = flight.getDepartureGate();
        if (oldStatus == Flight.Status.Waiting)
            waitingFlights.remove(flightNumber);
        else
            occupiedGates.remove(gate);

        flight.setStatus(Flight.Status.Cancelled);
        return success(flightNumber + " cancelled. Removed " + removedPassengers.size()
                + " passenger(s) and " + removedBags.size() + " bag(s).", flight, () -> {
            flight.setStatus(oldStatus);
            if (oldStatus == Flight.Status.Waiting)
                waitingFlights.enqueue(flight);
            else
                occupiedGates.put(gate, flightNumber);
            passengers.putAll(removedPassengers);
            baggage.putAll(removedBags);
            drainQueue();
            for (B bag : beforeQueue) waitingBags.enqueue(bag);
            restoreHold(hold, loaded);
        });
    }

    private List<B> drainQueue() {
        List<B> items = new ArrayList<>();
        while (!waitingBags.isEmpty()) items.add(waitingBags.dequeue());
        return items;
    }

    private List<B> drainHold(StackPort<B> hold) {
        List<B> items = new ArrayList<>();
        while (!hold.isEmpty()) items.add(hold.pop());
        return items;
    }

    private void restoreHold(StackPort<B> hold, List<B> items) {
        for (int i = items.size() - 1; i >= 0; i--) hold.push(items.get(i));
    }

    private Result failure(String message) {
        return new Result(false, message, null, null);
    }

    private Result success(String message, Flight flight, Runnable undo) {
        return new Result(true, message, flight, undo);
    }
}
