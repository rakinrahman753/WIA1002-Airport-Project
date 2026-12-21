# WIA1002 — Smart Airport Baggage & Flight Dispatch System
## Jason's flight dispatch module

This folder covers Jason's assigned requirements from the project brief.

| Requirement | Implementation |
|---|---|
| 3.2 Flight details | `Flight.java`: flight number, destination, departure time, priority, gate and status |
| 5.4 Priority queue / heap | `FlightPriorityQueue.java`: custom binary min-heap |
| 4.4 Assign next flight | `FlightDispatch.assignNextFlight()` |
| 4.7 Depart a flight | `FlightDispatch.departFlight(flightNumber)` |
| 4.8 Cancel a flight | `FlightDispatch.cancelFlight(flightNumber)` |
| 4.9 Undo integration | Each successful operation returns a Runnable for Rakin's undo stack |

Only the three Java files in **src/** are intended for the integrated project.
The test folder is a standalone demonstration and must not replace the other members' code.

## 1. Integration with the group project

The project specification permits a custom binary heap. This implementation uses an
ArrayList only as an indexed array for the heap; it does not use Java's built-in
PriorityQueue, LinkedList, ArrayDeque or Stack. Flight lookup and gate occupancy use HashMap.

No package declaration is included. Put the three files in the same package as
the group's other source files (or add the group's package declaration to each file).

The actual Passenger/Baggage and custom queue/stack files were not provided,
so the dispatch module accepts the group's existing objects through small adapters.
There is no need to duplicate those classes or data collections.

### Shared data (agree with Olindo and Xu)

- One passenger map, keyed by passenger ID.
- One active baggage map, keyed by baggage ID. It includes bags waiting, being
  routed, and loaded; remove a bag only when it is delivered/cancelled.
- One custom FIFO baggage queue. Keep waiting baggage in this queue until it is loaded
  or removed. No separate untracked staging collection should be used.
- One custom LIFO baggage stack (aircraft hold) per flight number.
- A single FlightDispatch instance for the whole system.
- All locations/gates used in the sample flights must already exist in Xu's graph.
- Only check in passengers for Waiting or Boarding flights. Use
  getDepartureGate() for tagging baggage, including when the flight is Waiting.
- Xu should move a baggage object from the same waiting queue into its flight's
  hold and mark it Loaded; when unloaded, move it back to the active queue
  and mark it Waiting. The active baggage map retains the same object throughout.
- Do not directly change flight status; use the dispatch service.
- When a passenger is removed, also remove their baggage from the shared queue,
  hold and active baggage map (Olindo's part). All undoable group operations
  must be pushed onto the same history stack in chronological order.

### Example initialization in the main program

This is an integration example, not a fourth production source file. Adapt getter
names and status setters to Olindo's actual classes, and use Rakin's actual Queue
and Stack class names. The queue and per-flight stacks below must be the exact
same instances used by check-in and routing/loading.

```java
HashMap<String, Passenger> passengers = new HashMap<>();
HashMap<String, Baggage> baggage = new HashMap<>();
Queue<Baggage> baggageQueue = new Queue<>();  // Rakin's custom Queue
HashMap<String, Stack<Baggage>> aircraftHolds = new HashMap<>();

FlightDispatch.QueuePort<Baggage> queuePort =
        new FlightDispatch.QueuePort<Baggage>() {
    public void enqueue(Baggage b) { baggageQueue.enqueue(b); }
    public Baggage dequeue() { return baggageQueue.dequeue(); }
    public boolean isEmpty() { return baggageQueue.isEmpty(); }
};

FlightDispatch<Passenger, Baggage> dispatch = new FlightDispatch<>(
    passengers,
    baggage,
    queuePort,
    number -> {
        Stack<Baggage> hold = aircraftHolds.computeIfAbsent(
                number, k -> new Stack<Baggage>());
        return new FlightDispatch.StackPort<Baggage>() {
            public void push(Baggage b) { hold.push(b); }
            public Baggage pop() { return hold.pop(); }
            public boolean isEmpty() { return hold.isEmpty(); }
        };
    },
    Passenger::getFlightNumber,
    Baggage::getFlightNumber,
    Baggage::getBaggageId,
    b -> b.setStatus("Delivered"),
    b -> b.setStatus("Loaded")
);
```

If Baggage uses an enum, replace the last two lambdas with the corresponding
enum constants. The adapters assume non-null baggage, no concurrent
modification, and ordinary non-throwing queue/stack methods and status setters.
If Rakin's Queue/Stack only expose size(), implement isEmpty() as size() == 0.

### Polash: preload sample flights and search

```java
dispatch.preloadFlight(new Flight("MH100", "Singapore", 900, 1, "A1"));
dispatch.preloadFlight(new Flight("MH200", "Bangkok", 1100, 1, "A1"));
dispatch.preloadFlight(new Flight("MH300", "Tokyo", 800, 2, "B2"));

Flight flight = dispatch.findFlight("MH100");  // null if not found
for (Flight f : dispatch.getFlights().values()) {
    System.out.println(f);
}
// Search by status:
for (Flight f : dispatch.getFlights().values()) {
    if (f.getStatus() == Flight.Status.Boarding) System.out.println(f);
}
```

Gate names and sample data are illustrative: use gates from the actual graph.
Use one common integer departure-time convention (HHmm in a single day,
or a sequence number). Lower number means earlier. Equal priority and time
are broken by flight number. Flight numbers should be consistently formatted;
lookup is exact and case-sensitive. The flight map is read-only to outside code.
There is no add-flight menu option.

### Olindo: connect menu 4, 7 and 8

```java
// Menu option 4
FlightDispatch.Result result = dispatch.assignNextFlight();
System.out.println(result.getMessage());
if (result.isSuccess()) undoHistory.push(result.getUndo());

// Menu option 7 (read number from scanner)
result = dispatch.departFlight(flightNumber);
System.out.println(result.getMessage());
if (result.isSuccess()) undoHistory.push(result.getUndo());

// Menu option 8, cancel-flight branch
result = dispatch.cancelFlight(flightNumber);
System.out.println(result.getMessage());
if (result.isSuccess()) undoHistory.push(result.getUndo());
```

The remove-passenger branch is Olindo's own operation.

### Rakin: connect Undo

Use the existing custom history stack. For example, if it stores Runnable:

```java
Stack<Runnable> undoHistory = new Stack<>();

// Menu option 9
if (!undoHistory.isEmpty()) {
    undoHistory.pop().run();
    System.out.println("Last operation undone.");
} else {
    System.out.println("Nothing to undo.");
}
```

If the group has an Operation class, wrap result.getUndo() in that class.
Only push successful operations and execute each inverse once, in LIFO order.
Do not allow any unrecorded changes between an operation and an undo.
The service returns undo actions but doesn't provide a second history stack.

## 2. Behavior and design decisions

- Preloaded flights begin in Waiting and enter the heap once. Duplicate flight
  numbers are rejected.
- Assigning takes the root of the heap. Priority 1 always beats priority 2,
  regardless of departure time. For equal priority, earlier time wins.
- If the top flight's preassigned gate is occupied, it remains next in the heap
  and the operation reports the conflict. It does not silently reorder flights.
- Boarding reserves the gate. Departure or cancellation of a Boarding flight
  releases it; cancellation of a Waiting flight must not free a different
  flight's gate.
- Only Boarding flights may depart. A flight is blocked if any of its active
  baggage has not been loaded. On departure, loaded bags are popped, marked
  Delivered and removed from the active baggage map. The flight remains in
  the flight catalog for status searches; passengers stay as historical records.
- Waiting and Boarding flights can be cancelled. Departed and already Cancelled
  flights cannot. Linked passengers and baggage are removed from active
  collections; other flights' queue order stays unchanged. The flight is
  retained with Cancelled status. Removed passenger/baggage objects are retained
  by the undo action, not in active structures. This avoids introducing a
  baggage status outside the project's Waiting/Loaded/Delivered definitions.
- Undo restores the original flight status, gate ownership, queue order and
  stack order. Undo can require O(B) memory to preserve a snapshot.
- Assumptions above should be confirmed with the group when merging.

## 3. Test instructions

From this folder, with Java 8+ JDK installed:

```sh
mkdir build
javac -d build src/*.java test/FlightDispatchTest.java
java -cp build FlightDispatchTest
```

From Windows PowerShell, if the wildcard command does not work:

```powershell
mkdir build
javac -d build src/Flight.java src/FlightPriorityQueue.java src/FlightDispatch.java test/FlightDispatchTest.java
java -cp build FlightDispatchTest
```

The test uses minimal local linked-node queue/stack fixtures rather than Rakin's
unavailable source. It tests 288 conditions, including randomized heap insertions
and removals, priority/time ordering, duplicates, invalid departures, gate
conflict/reuse, waiting and boarding cancellations, preservation of other
records and FIFO/LIFO ordering, and undo. Actual execution output is in
test/Test_Output.txt. Compiled and run on OpenJDK 21 using Java 8 source/target
syntax settings; the full integrated application has not yet been tested.

## 4. Time complexity (presentation)

Let F = waiting flights, P = passengers, B = active baggage map entries,
Q = queued baggage, and L = loaded baggage of the selected flight.

| Operation | Time | Why |
|---|---|---|
| Heap peek | O(1) | Root at index 0 |
| Heap enqueue | O(log F) amortized | Sift up; occasional ArrayList resize |
| Heap dequeue | O(log F) | Move last element to root, then sift down |
| Heap remove by flight number | O(F) | Linear search followed by O(log F) heap repair |
| Find flight by number | O(1) average | HashMap lookup |
| Assign next flight | O(log F) amortized | Dequeue root; gate HashMap and status update |
| Depart flight | O(B + L) average | Verify baggage registry, empty selected hold, remove delivered entries |
| Cancel Waiting flight | O(F + P + B + Q + L) average | Scan/remove linked records; filter FIFO; clear hold; remove from heap |
| Cancel Boarding flight | O(P + B + Q + L) average | Same cleanup but no heap removal |

Undo of assignment re-enqueues in O(log F) amortized; departure undo restores L
bags in O(L) average; cancellation undo restores the queue and affected
records/hold, and re-enqueues if necessary. Heap storage uses O(F) space.

Heap index rules for element i:
- Parent: (i - 1) / 2 (integer division)
- Left child: 2 * i + 1
- Right child: 2 * i + 2

Example: MH300 is Normal at 0800; MH200 is Urgent at 1100; MH100 is
Urgent at 0900. Dispatch order is MH100, MH200, MH300 if their gates are free.
The heap gives the best flight without sorting the entire list after each insert.
