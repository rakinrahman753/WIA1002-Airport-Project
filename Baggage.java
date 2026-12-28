/**
 * Olindo - Baggage record (section 3.3).
 * Implements BaggageFlow.Bag so Xu's routing and loading code can use it directly.
 * Only the status changes after the bag is created.
 */
public class Baggage implements BaggageFlow.Bag {
    public enum Status { Waiting, Loaded, Delivered }

    private final String bagId;             // unique, used as the HashMap key
    private final String ownerId;           // Passenger ID of the owner
    private final String flightNumber;
    private final String destinationGate;
    private final double weight;            // kg
    private Status status = Status.Waiting;

    public Baggage(String bagId, String ownerId, String flightNumber,
                   String destinationGate, double weight) {
        // !(weight > 0) also rejects NaN, which "weight <= 0" would let through.
        if (!(weight > 0) || Double.isInfinite(weight)) {
            throw new IllegalArgumentException("Baggage weight must be more than 0 kg.");
        }
        this.bagId = bagId;
        this.ownerId = ownerId;
        this.flightNumber = flightNumber;
        this.destinationGate = destinationGate;
        this.weight = weight;
    }

    public String getBagId() { return bagId; }
    public String getOwnerId() { return ownerId; }
    public String getFlightNumber() { return flightNumber; }
    public String getDestinationGate() { return destinationGate; }
    public double getWeight() { return weight; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    // The five methods Xu's BaggageFlow needs.
    @Override public String id() { return bagId; }
    @Override public String flightNumber() { return flightNumber; }
    @Override public String gate() { return destinationGate; }
    @Override public void load() { status = Status.Loaded; }
    @Override public void unload() { status = Status.Waiting; }

    @Override
    public String toString() {
        return bagId + " | Owner: " + ownerId + " | Flight: " + flightNumber
                + " | Gate: " + destinationGate + " | " + weight + " kg | " + status;
    }
}
