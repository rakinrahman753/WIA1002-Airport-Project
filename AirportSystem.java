import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Olindo - combines everyone's modules into one system.
 *
 * All modules share the SAME collections, so a change made by one of them is
 * seen by the others. Main only handles the menu; the work is done here.
 *
 * Methods throw IllegalArgumentException / IllegalStateException with a
 * readable message when an operation is not allowed. Nothing is changed then.
 */
public class AirportSystem {

    // Shared data
    private final Map<String, Passenger> passengers = new HashMap<>();      // by passenger ID
    private final Map<String, Baggage> activeBags = new HashMap<>();        // by bag ID
    private final Queue<Baggage> waitingBags = new Queue<>();               // FIFO, all flights
    private final Map<String, Stack<Baggage>> holds = new HashMap<>();      // LIFO, one per flight
    private final Stack<Runnable> undoHistory = new Stack<>();              // most recent on top

    // Team modules
    private WeightedGraph map = new WeightedGraph();                                    // Xu
    private final Map<String, BaggageFlow<Baggage>> flows = new HashMap<>();            // Xu
    private final FlightDispatch<Passenger, Baggage> dispatch = new FlightDispatch<>(   // Jason
            passengers, activeBags, waitingBags, holds,
            Passenger::getFlightNumber,
            Baggage::getFlightNumber,
            Baggage::getBagId,
            bag -> bag.setStatus(Baggage.Status.Delivered),
            bag -> bag.setStatus(Baggage.Status.Loaded));

    // These only go up, even after an undo, so an ID is never used twice.
    private int nextCheckInNumber = 1;
    private int nextBagNumber = 1;

    private String lastUndone;   // label shown after an undo

    public AirportSystem() {
        SampleData.loadMap(map);                                                        // Polash
        SampleData.loadFlights(dispatch);
        for (Flight flight : dispatch.getFlights().values()) {
            String number = flight.getFlightNumber();
            Stack<Baggage> hold = new Stack<>();
            holds.put(number, hold);
            flows.put(number, new BaggageFlow<>(number, flight.getDepartureGate(),
                    waitingBags, hold, undoHistory));
        }
    }

    // ---------------------------------------------------------------
    // 4.1 Locations and routes
    // ---------------------------------------------------------------

    public void addLocation(String name) {
        WeightedGraph before = new WeightedGraph(map);
        map.addZone(name);
        record("add location " + name, () -> map = before);
    }

    public void addRoute(String from, String to, int minutes) {
        WeightedGraph before = new WeightedGraph(map);
        map.addRoute(from, to, minutes);
        record("add route " + from + " - " + to, () -> map = before);
    }

    public boolean hasLocation(String name) { return map.contains(name); }

    public String describeMap() { return map.describe(); }

    // ---------------------------------------------------------------
    // 4.2 Check in a passenger
    // ---------------------------------------------------------------

    /**
     * Checks in one passenger with one bag per weight given.
     * Each bag is tagged with the flight and its gate, then joins the back of
     * the waiting queue. O(k) for k bags; the HashMap inserts are O(1) average.
     */
    public Passenger checkIn(String passengerId, String name, String flightNumber, double[] weights) {
        requireNewPassenger(passengerId);
        Flight flight = requireOpenFlight(flightNumber);

        // Create everything first. If a detail is invalid, nothing has been stored yet.
        Passenger passenger = new Passenger(passengerId, name, flightNumber,
                weights.length, nextCheckInNumber);
        LinkedList<Baggage> bags = new LinkedList<>();
        for (int i = 0; i < weights.length; i++) {
            bags.add(new Baggage(String.format("B%03d", nextBagNumber + i), passengerId,
                    flightNumber, flight.getDepartureGate(), weights[i]));
        }

        nextCheckInNumber++;
        nextBagNumber += weights.length;
        passengers.put(passengerId, passenger);
        for (Baggage bag : bags) {
            activeBags.put(bag.getBagId(), bag);
            flows.get(flightNumber).checkIn(bag);   // enqueues into waitingBags
        }

        record("check in " + passengerId, () -> {
            passengers.remove(passengerId);
            for (Baggage bag : bags) {
                activeBags.remove(bag.getBagId());
                waitingBags.remove(bag);
            }
        });
        return passenger;
    }

    /** Lets the menu reject a used ID before asking for the other details. O(1) average. */
    public void requireNewPassenger(String passengerId) {
        if (passengers.containsKey(passengerId)) {
            throw new IllegalArgumentException("Passenger ID " + passengerId + " is already used.");
        }
    }

    /** Check-in is open while the flight is Waiting or Boarding. O(1) average. */
    public Flight requireOpenFlight(String flightNumber) {
        Flight flight = dispatch.findFlight(flightNumber);
        if (flight == null) {
            throw new IllegalArgumentException("Flight " + flightNumber + " not found.");
        }
        if (flight.getStatus() != Flight.Status.Waiting && flight.getStatus() != Flight.Status.Boarding) {
            throw new IllegalStateException("Check-in is closed. " + flightNumber
                    + " is " + flight.getStatus() + ".");
        }
        return flight;
    }

    // ---------------------------------------------------------------
    // 4.8 Remove a passenger
    // ---------------------------------------------------------------

    /**
     * Removes a passenger and releases all their bags, whether the bags are
     * still waiting or already loaded. The order of all other bags is kept.
     * O(1) average to find the passenger, then O(B + Q + L) to go through the
     * active bags, the waiting queue and the aircraft hold.
     * Returns the number of bags released.
     */
    public int removePassenger(String passengerId) {
        Passenger passenger = passengers.get(passengerId);
        if (passenger == null) {
            throw new IllegalArgumentException("Passenger " + passengerId + " not found.");
        }
        String flightNumber = passenger.getFlightNumber();
        if (dispatch.findFlight(flightNumber).getStatus() == Flight.Status.Departed) {
            throw new IllegalStateException(passengerId + " cannot be removed. "
                    + flightNumber + " has already departed.");
        }

        // Remember the exact order of the queue and the hold for undo.
        Stack<Baggage> hold = holds.get(flightNumber);
        LinkedList<Baggage> queueBefore = copyOf(waitingBags);
        LinkedList<Baggage> holdBefore = copyOf(hold);      // top to bottom

        LinkedList<Baggage> released = new LinkedList<>();
        for (Baggage bag : activeBags.values()) {
            if (bag.getOwnerId().equals(passengerId)) released.add(bag);
        }

        passengers.remove(passengerId);
        for (Baggage bag : released) activeBags.remove(bag.getBagId());
        refillQueue(queueBefore, passengerId);
        refillHold(hold, holdBefore, passengerId);

        record("remove passenger " + passengerId, () -> {
            passengers.put(passengerId, passenger);
            for (Baggage bag : released) activeBags.put(bag.getBagId(), bag);
            refillQueue(queueBefore, null);
            refillHold(hold, holdBefore, null);
        });
        return released.size();
    }

    private LinkedList<Baggage> copyOf(Iterable<Baggage> bags) {
        LinkedList<Baggage> copy = new LinkedList<>();
        for (Baggage bag : bags) copy.add(bag);
        return copy;
    }

    /** Rebuilds the waiting queue in the given order, leaving out one owner (null = nobody). */
    private void refillQueue(LinkedList<Baggage> frontToBack, String excludedOwner) {
        waitingBags.clear();
        for (Baggage bag : frontToBack) {
            if (!bag.getOwnerId().equals(excludedOwner)) waitingBags.enqueue(bag);
        }
    }

    /** Rebuilds a hold. The bags go through a second stack so the top bag is pushed last. */
    private void refillHold(Stack<Baggage> hold, LinkedList<Baggage> topToBottom, String excludedOwner) {
        Stack<Baggage> reversed = new Stack<>();
        for (Baggage bag : topToBottom) {
            if (!bag.getOwnerId().equals(excludedOwner)) reversed.push(bag);
        }
        hold.clear();
        while (!reversed.isEmpty()) hold.push(reversed.pop());
    }

    // ---------------------------------------------------------------
    // 4.3 View data
    // ---------------------------------------------------------------

    /** O(n log n) because a HashMap has no order, so the passengers are sorted. */
    public LinkedList<Passenger> passengersByCheckIn() {
        return sorted(passengers.values(), Comparator.comparingInt(Passenger::getCheckInNumber));
    }

    /** O(n log n) */
    public LinkedList<Passenger> passengersById() {
        return sorted(passengers.values(), Comparator.comparing(Passenger::getPassengerId));
    }

    /** All flights, earliest departure first. O(n log n) */
    public LinkedList<Flight> allFlights() {
        return sorted(dispatch.getFlights().values(),
                Comparator.comparingInt(Flight::getDepartureTime).thenComparing(Flight::getFlightNumber));
    }

    /** Bags not loaded yet, front of the queue first. Read only: do not enqueue or dequeue. */
    public Queue<Baggage> waitingBags() { return waitingBags; }

    /** The hold of one flight. Read only: do not push or pop. */
    public Stack<Baggage> hold(String flightNumber) { return holds.get(flightNumber); }

    private <T> LinkedList<T> sorted(Iterable<T> items, Comparator<T> order) {
        List<T> list = new ArrayList<>();
        for (T item : items) list.add(item);
        list.sort(order);
        LinkedList<T> result = new LinkedList<>();
        for (T item : list) result.add(item);
        return result;
    }

    // ---------------------------------------------------------------
    // 4.4, 4.7, 4.8 Flight dispatch (Jason)
    // ---------------------------------------------------------------

    public String assignNextFlight() {
        return finish("assign next flight", dispatch.assignNextFlight());
    }

    public String departFlight(String flightNumber) {
        return finish("depart " + flightNumber, dispatch.departFlight(flightNumber));
    }

    public String cancelFlight(String flightNumber) {
        return finish("cancel " + flightNumber, dispatch.cancelFlight(flightNumber));
    }

    private String finish(String label, FlightDispatch.Result result) {
        if (result.isSuccess()) record(label, result.getUndo());
        return result.getMessage();
    }

    // ---------------------------------------------------------------
    // 4.5, 4.6 Baggage routing and loading (Xu)
    // ---------------------------------------------------------------

    public String routeBaggage(String flightNumber, String origin) {
        String text = flow(flightNumber).route(map, origin, isBoarding(flightNumber));
        relabel("route baggage of " + flightNumber);
        return text;
    }

    public Baggage loadNextBag(String flightNumber) {
        Baggage bag = flow(flightNumber).loadNext(isBoarding(flightNumber));
        relabel("load " + bag.getBagId());
        return bag;
    }

    public Baggage unloadLastBag(String flightNumber) {
        Baggage bag = flow(flightNumber).unloadLast(isBoarding(flightNumber));
        relabel("unload " + bag.getBagId());
        return bag;
    }

    private BaggageFlow<Baggage> flow(String flightNumber) {
        BaggageFlow<Baggage> flow = flows.get(flightNumber);
        if (flow == null) throw new IllegalArgumentException("Flight " + flightNumber + " not found.");
        return flow;
    }

    private boolean isBoarding(String flightNumber) {
        return dispatch.findFlight(flightNumber).getStatus() == Flight.Status.Boarding;
    }

    // ---------------------------------------------------------------
    // 4.9 Undo (Rakin's Stack)
    // ---------------------------------------------------------------

    /** Every operation pushes the action that reverses it. O(1) */
    private void record(String label, Runnable inverse) {
        undoHistory.push(() -> {
            inverse.run();
            lastUndone = label;
        });
    }

    /** BaggageFlow pushes its own undo action, so only the label is added here. */
    private void relabel(String label) {
        record(label, undoHistory.pop());
    }

    /** Pops the most recent operation and reverses it. */
    public String undo() {
        if (undoHistory.isEmpty()) return "Nothing to undo.";
        undoHistory.pop().run();
        return "Undone: " + lastUndone + ".";
    }

    // ---------------------------------------------------------------
    // 4.10 Search (Polash). IDs use the HashMaps, the rest use SearchService.
    // ---------------------------------------------------------------

    /** Returns null if not found. O(1) average */
    public Passenger findPassenger(String passengerId) { return passengers.get(passengerId); }

    /** Returns null if not found. O(1) average */
    public Flight findFlight(String flightNumber) { return dispatch.findFlight(flightNumber); }

    public LinkedList<Passenger> passengersNamed(String keyword) {
        return SearchService.findPassengersByName(passengersByCheckIn(), keyword);
    }

    public LinkedList<Passenger> passengersOnFlight(String flightNumber) {
        return SearchService.findPassengersByFlight(passengersByCheckIn(), flightNumber);
    }

    public LinkedList<Flight> flightsWithStatus(Flight.Status status) {
        return SearchService.findFlightsByStatus(allFlights(), status);
    }
}
