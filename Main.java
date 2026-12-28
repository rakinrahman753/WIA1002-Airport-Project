import java.util.Scanner;

/** Olindo - console menu (section 6). Run this class to start the program. */
public class Main {
    private static final int MAX_BAGS = 10;

    private final Scanner scanner = new Scanner(System.in);
    private final AirportSystem airport = new AirportSystem();

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        System.out.println("=== Smart Airport Baggage & Flight Dispatch System ===");
        while (true) {
            System.out.println();
            System.out.println(" 1. Manage locations and routes");
            System.out.println(" 2. Check in a passenger");
            System.out.println(" 3. View passengers / flights / baggage");
            System.out.println(" 4. Assign next flight for departure (priority)");
            System.out.println(" 5. Route baggage to a gate (shortest path)");
            System.out.println(" 6. Load baggage onto aircraft (stack)");
            System.out.println(" 7. Depart a flight");
            System.out.println(" 8. Cancel flight / remove passenger");
            System.out.println(" 9. Undo last operation");
            System.out.println("10. Search (passenger / flight)");
            System.out.println("11. Exit");
            try {
                int choice = readInt("Choose 1-11: ", 1, 11);
                System.out.println();
                if (choice == 11) break;
                handle(choice);
            } catch (IllegalArgumentException | IllegalStateException e) {
                // The operation was not allowed. Nothing was changed.
                System.out.println("Error: " + e.getMessage());
            } catch (EndOfInputException e) {
                System.out.println();
                break;
            }
        }
        System.out.println("Goodbye!");
    }

    private void handle(int choice) {
        switch (choice) {
            case 1: manageMap(); break;
            case 2: checkIn(); break;
            case 3: viewData(); break;
            case 4: System.out.println(airport.assignNextFlight()); break;
            case 5: routeBaggage(); break;
            case 6: loadBaggage(); break;
            case 7: departFlight(); break;
            case 8: cancelOrRemove(); break;
            case 9: System.out.println(airport.undo()); break;
            case 10: search(); break;
            default: break;
        }
    }

    // ---------------------------------------------------------------
    // One method per menu option
    // ---------------------------------------------------------------

    private void manageMap() {
        System.out.println("1. Add a location   2. Add a route   3. Display map   0. Back");
        switch (readInt("Choose 0-3: ", 0, 3)) {
            case 1:
                String name = readText("New location name: ");
                airport.addLocation(name);
                System.out.println("Added " + name + ".");
                break;
            case 2:
                System.out.println(airport.describeMap());
                String from = readLocation("From: ");
                String to = readLocation("To: ");
                int minutes = readInt("Travel time in minutes: ", 1, 1000);
                airport.addRoute(from, to, minutes);
                System.out.println("Added route " + from + " - " + to + " (" + minutes + " min).");
                break;
            case 3:
                System.out.println("Location -> neighbours (minutes)");
                System.out.println(airport.describeMap());
                break;
            default:
                break;
        }
    }

    private void checkIn() {
        String id = readCode("Passenger ID (e.g. P001): ");
        airport.requireNewPassenger(id);
        String name = readText("Name: ");
        printAll("Flights", airport.allFlights());
        String flightNumber = readCode("Flight number: ");
        airport.requireOpenFlight(flightNumber);

        double[] weights = new double[readInt("Number of bags (0-" + MAX_BAGS + "): ", 0, MAX_BAGS)];
        for (int i = 0; i < weights.length; i++) {
            weights[i] = readWeight("Weight of bag " + (i + 1) + " in kg: ");
        }
        System.out.println("Checked in: " + airport.checkIn(id, name, flightNumber, weights));
    }

    private void viewData() {
        System.out.println("1. Passengers by check-in order   2. Passengers by ID");
        System.out.println("3. All flights   4. Flights by status   5. Baggage waiting to be loaded   0. Back");
        switch (readInt("Choose 0-5: ", 0, 5)) {
            case 1: printAll("Passengers", airport.passengersByCheckIn()); break;
            case 2: printAll("Passengers", airport.passengersById()); break;
            case 3: printAll("Flights", airport.allFlights()); break;
            case 4: viewFlightsByStatus(); break;
            case 5: printAll("Waiting baggage (front of queue first)", airport.waitingBags()); break;
            default: break;
        }
    }

    private void viewFlightsByStatus() {
        System.out.println("1. Waiting   2. Boarding   3. Departed   4. Cancelled");
        Flight.Status status = Flight.Status.values()[readInt("Choose 1-4: ", 1, 4) - 1];
        printAll(status + " flights", airport.flightsWithStatus(status));
    }

    private void routeBaggage() {
        String flightNumber = readBoardingFlight();
        if (flightNumber == null) return;
        System.out.println(airport.describeMap());
        String origin = readLocation("Baggage starts at (e.g. CheckIn): ");
        System.out.println(airport.routeBaggage(flightNumber, origin));
    }

    private void loadBaggage() {
        String flightNumber = readBoardingFlight();
        if (flightNumber == null) return;
        while (true) {
            System.out.println("1. Load next bag   2. Unload last bag   3. View aircraft hold   0. Back");
            int choice = readInt("Choose 0-3: ", 0, 3);
            if (choice == 0) return;
            try {
                if (choice == 1) {
                    System.out.println("Loaded: " + airport.loadNextBag(flightNumber));
                } else if (choice == 2) {
                    System.out.println("Unloaded: " + airport.unloadLastBag(flightNumber));
                } else {
                    printAll("Hold of " + flightNumber + " (top of stack first)", airport.hold(flightNumber));
                }
            } catch (IllegalStateException e) {
                System.out.println("Error: " + e.getMessage());   // stay in this submenu
            }
        }
    }

    private void departFlight() {
        String flightNumber = readBoardingFlight();
        if (flightNumber != null) System.out.println(airport.departFlight(flightNumber));
    }

    private void cancelOrRemove() {
        System.out.println("1. Cancel a flight   2. Remove a passenger   0. Back");
        switch (readInt("Choose 0-2: ", 0, 2)) {
            case 1:
                printAll("Flights", airport.allFlights());
                System.out.println(airport.cancelFlight(readCode("Flight number: ")));
                break;
            case 2:
                String id = readCode("Passenger ID: ");
                int released = airport.removePassenger(id);
                System.out.println("Removed " + id + " and released " + released + " bag(s).");
                break;
            default:
                break;
        }
    }

    private void search() {
        System.out.println("1. Passenger by ID   2. Passengers by name   3. Passengers by flight number");
        System.out.println("4. Flight by number   5. Flights by status   0. Back");
        switch (readInt("Choose 0-5: ", 0, 5)) {
            case 1: printFound(airport.findPassenger(readCode("Passenger ID: "))); break;
            case 2: printAll("Matches", airport.passengersNamed(readText("Name or part of it: "))); break;
            case 3: printAll("Matches", airport.passengersOnFlight(readCode("Flight number: "))); break;
            case 4: printFound(airport.findFlight(readCode("Flight number: "))); break;
            case 5: viewFlightsByStatus(); break;
            default: break;
        }
    }

    // ---------------------------------------------------------------
    // Output helpers
    // ---------------------------------------------------------------

    /** Prints a list, queue or stack without removing anything. O(n) */
    private void printAll(String title, Iterable<?> items) {
        System.out.println(title + ":");
        int count = 0;
        for (Object item : items) {
            System.out.println("  " + item);
            count++;
        }
        if (count == 0) System.out.println("  (none)");
    }

    private void printFound(Object item) {
        System.out.println(item == null ? "Not found." : "Found: " + item);
    }

    // ---------------------------------------------------------------
    // Input helpers. Each one asks again until the input is valid.
    // ---------------------------------------------------------------

    /** Thrown when the input ends (Ctrl+D / Ctrl+Z), so the program can close normally. */
    private static class EndOfInputException extends RuntimeException { }

    private String readText(String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!scanner.hasNextLine()) throw new EndOfInputException();
            String text = scanner.nextLine().trim();
            if (!text.isEmpty()) return text;
            System.out.println("Please type something.");
        }
    }

    /** IDs and flight numbers are stored in upper case, so "mh603" finds "MH603". */
    private String readCode(String prompt) {
        return readText(prompt).toUpperCase();
    }

    private int readInt(String prompt, int min, int max) {
        while (true) {
            String text = readText(prompt);
            try {
                int number = Integer.parseInt(text);
                if (number >= min && number <= max) return number;
            } catch (NumberFormatException e) {
                // Not a number: fall through and ask again.
            }
            System.out.println("Please enter a whole number from " + min + " to " + max + ".");
        }
    }

    private double readWeight(String prompt) {
        while (true) {
            String text = readText(prompt);
            try {
                double weight = Double.parseDouble(text);
                if (weight > 0 && weight <= 100) return weight;
            } catch (NumberFormatException e) {
                // Not a number: fall through and ask again.
            }
            System.out.println("Please enter a weight above 0 and up to 100 kg.");
        }
    }

    private String readLocation(String prompt) {
        while (true) {
            String name = readText(prompt);
            if (airport.hasLocation(name)) return name;
            System.out.println("No location called " + name + ". Names are case sensitive.");
        }
    }

    /** Shows the Boarding flights and asks for one. Returns null if there are none. */
    private String readBoardingFlight() {
        LinkedList<Flight> boarding = airport.flightsWithStatus(Flight.Status.Boarding);
        if (boarding.isEmpty()) {
            System.out.println("No flight is Boarding. Use option 4 first.");
            return null;
        }
        printAll("Boarding flights", boarding);
        String flightNumber = readCode("Flight number: ");
        for (Flight flight : boarding) {
            if (flight.getFlightNumber().equals(flightNumber)) return flightNumber;
        }
        throw new IllegalArgumentException(flightNumber + " is not a Boarding flight.");
    }
}
