// Jason - Flight model (Section 3.2)
public class Flight {
    public enum Status { Waiting, Boarding, Departed, Cancelled }

    private final String flightNumber;
    private final String destination;
    private final int departureTime; // Scheduled time as an integer sequence / HHmm.
    private final int priority;      // 1 = urgent, 2 = normal.
    private final String departureGate;
    private Status status = Status.Waiting;

    public Flight(String flightNumber, String destination, int departureTime,
                  int priority, String departureGate) {
        if (flightNumber == null || flightNumber.trim().isEmpty()
                || destination == null || destination.trim().isEmpty()
                || departureGate == null || departureGate.trim().isEmpty()
                || departureTime < 0 || (priority != 1 && priority != 2)) {
            throw new IllegalArgumentException("Invalid flight details.");
        }
        this.flightNumber = flightNumber;
        this.destination = destination;
        this.departureTime = departureTime;
        this.priority = priority;
        this.departureGate = departureGate;
    }

    public String getFlightNumber() { return flightNumber; }
    public String getDestination() { return destination; }
    public int getDepartureTime() { return departureTime; }
    public int getPriority() { return priority; }
    public String getDepartureGate() { return departureGate; }
    public Status getStatus() { return status; }

    // Only the dispatch module should change status.
    void setStatus(Status status) { this.status = status; }

    @Override
    public String toString() {
        return flightNumber + " | " + destination + " | Time: " + departureTime
                + " | Priority: " + priority + " | Gate: " + departureGate
                + " | " + status;
    }
}
