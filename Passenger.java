/**
 * Olindo - Passenger record (section 3.1).
 * A passenger never changes after check-in, so every field is final.
 */
public class Passenger {
    private final String passengerId;   // unique, used as the HashMap key
    private final String name;
    private final String flightNumber;
    private final int baggageCount;
    private final int checkInNumber;    // 1 = first passenger checked in, 2 = second, ...

    public Passenger(String passengerId, String name, String flightNumber,
                     int baggageCount, int checkInNumber) {
        if (passengerId == null || passengerId.trim().isEmpty()
                || name == null || name.trim().isEmpty()
                || flightNumber == null || flightNumber.trim().isEmpty()
                || baggageCount < 0) {
            throw new IllegalArgumentException("Invalid passenger details.");
        }
        this.passengerId = passengerId;
        this.name = name;
        this.flightNumber = flightNumber;
        this.baggageCount = baggageCount;
        this.checkInNumber = checkInNumber;
    }

    public String getPassengerId() { return passengerId; }
    public String getName() { return name; }
    public String getFlightNumber() { return flightNumber; }
    public int getBaggageCount() { return baggageCount; }
    public int getCheckInNumber() { return checkInNumber; }

    @Override
    public String toString() {
        return "#" + checkInNumber + " | " + passengerId + " | " + name
                + " | Flight: " + flightNumber + " | Bags: " + baggageCount;
    }
}
