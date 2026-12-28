import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Olindo - checks the combined system. Prints one line if everything passes. */
public class AirportSystemTest {
    private static int checks;

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) throw new AssertionError(label);
    }

    private static void rejects(Runnable action, AirportSystem a, String label) {
        String before = state(a);
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException e) {
            check(before.equals(state(a)), label + ": state changed");
            return;
        }
        throw new AssertionError(label + ": was allowed");
    }

    /** Everything visible, in order, so two states can be compared. */
    private static String state(AirportSystem a) {
        StringBuilder s = new StringBuilder(a.describeMap());
        s.append(a.passengersByCheckIn()).append(a.allFlights()).append(a.waitingBags());
        for (Flight f : a.allFlights()) s.append(a.hold(f.getFlightNumber()));
        return s.toString();
    }

    private static String ids(Iterable<Baggage> bags) {
        StringBuilder s = new StringBuilder();
        for (Baggage b : bags) s.append(b.getBagId()).append(' ');
        return s.toString().trim();
    }

    private static void testFullJourney() {
        AirportSystem a = new AirportSystem();
        a.checkIn("P001", "Aisyah Rahman", "AK512", new double[] {18.5, 7});
        a.checkIn("P002", "Tan Wei Ming", "MH603", new double[] {12});
        a.checkIn("P003", "Aisyah Lim", "AK512", new double[] {9});
        check(ids(a.waitingBags()).equals("B001 B002 B003 B004"), "FIFO order");
        check(a.waitingBags().peek().getDestinationGate().equals("GateA2"), "gate tag");

        rejects(() -> a.checkIn("P001", "X", "AK512", new double[0]), a, "duplicate ID");
        rejects(() -> a.checkIn("P009", "X", "ZZ1", new double[0]), a, "unknown flight");
        rejects(() -> a.checkIn("P009", "X", "AK512", new double[] {5, -1}), a, "bad weight");
        rejects(() -> a.checkIn("P009", "X", "AK512", new double[] {Double.NaN}), a, "NaN weight");
        rejects(() -> a.removePassenger("P999"), a, "unknown passenger");
        rejects(() -> a.routeBaggage("AK512", "CheckIn"), a, "route before boarding");

        check(a.assignNextFlight().startsWith("AK512"), "urgent flight first");
        check(a.assignNextFlight().startsWith("MH603"), "then earliest normal flight");
        rejects(() -> a.loadNextBag("AK512"), a, "load before routing");
        check(a.routeBaggage("AK512", "CheckIn").startsWith(
                "CheckIn -> Security -> Sorting -> GateA1 -> GateA2  |  31 min"), "shortest path");
        a.loadNextBag("AK512");
        a.loadNextBag("AK512");
        a.loadNextBag("AK512");
        check(ids(a.hold("AK512")).equals("B004 B002 B001"), "LIFO order");
        check(a.unloadLastBag("AK512").getBagId().equals("B004"), "unload last bag");
        check(a.departFlight("AK512").startsWith("All baggage"), "departure blocked");

        // P001 has two loaded bags, P003 has one waiting at the gate.
        String before = state(a);
        check(a.removePassenger("P001") == 2 && a.hold("AK512").isEmpty(), "loaded bags released");
        a.undo();
        check(before.equals(state(a)), "undo remove (loaded)");
        check(a.removePassenger("P003") == 1, "waiting bag released");
        check(ids(a.waitingBags()).equals("B003"), "other bag kept");
        a.undo();
        check(before.equals(state(a)), "undo remove (waiting)");
        a.loadNextBag("AK512");     // still routed after the undo

        check(a.departFlight("AK512").contains("has Departed"), "depart");
        check(a.flightsWithStatus(Flight.Status.Departed).size() == 1, "status search");
        rejects(() -> a.removePassenger("P001"), a, "remove after departure");
        rejects(() -> a.checkIn("P010", "X", "AK512", new double[0]), a, "check in after departure");

        check(a.cancelFlight("MH603").contains("1 passenger(s) and 1 bag(s)"), "cancel");
        check(a.findPassenger("P002") == null && a.waitingBags().isEmpty(), "cancel cleans up");
        a.undo();
        check(a.findPassenger("P002") != null && a.waitingBags().size() == 1, "undo cancel");
        check(a.passengersNamed("aisyah").size() == 2, "search by name");
        check(a.passengersOnFlight("AK512").size() == 2, "search by flight");
    }

    private static void testMapUndo() {
        AirportSystem a = new AirportSystem();
        String before = state(a);
        a.addLocation("GateC1");
        a.addRoute("GateC1", "Sorting", 3);
        rejects(() -> a.addLocation("GateC1"), a, "duplicate location");
        rejects(() -> a.addRoute("GateC1", "Sorting", 4), a, "duplicate route");
        a.undo();
        a.undo();
        check(before.equals(state(a)), "undo map changes");
        check(a.undo().equals("Nothing to undo."), "empty history");
    }

    /** Random operations, then undo them all. Every earlier state must come back exactly. */
    private static void testRandomUndo() {
        String[] flights = {"MH603", "AK512", "MH128", "SQ105"};
        for (int seed = 0; seed < 300; seed++) {
            Random r = new Random(seed);
            AirportSystem a = new AirportSystem();
            List<String> states = new ArrayList<>();
            for (int step = 0; step < 80; step++) {
                String f = flights[r.nextInt(4)];
                String p = "P" + r.nextInt(12);
                String before = state(a);
                try {
                    switch (r.nextInt(12)) {
                        case 0: case 1: case 2:
                            double[] w = new double[r.nextInt(4)];
                            java.util.Arrays.fill(w, 10);
                            a.checkIn(p, "N", f, w);
                            break;
                        case 3: a.removePassenger(p); break;
                        case 4: a.assignNextFlight(); break;
                        case 5: case 6: a.routeBaggage(f, "CheckIn"); break;
                        case 7: case 8: case 9: a.loadNextBag(f); break;
                        case 10: a.unloadLastBag(f); break;
                        default:
                            if (r.nextInt(6) == 0) a.cancelFlight(f); else a.departFlight(f);
                    }
                } catch (IllegalArgumentException | IllegalStateException e) {
                    check(before.equals(state(a)), "rejected operation changed the state");
                    continue;
                }
                // Routing changes a bag's location only, which state() does not show.
                if (!before.equals(state(a))) states.add(before);
            }
            for (int i = states.size() - 1; i >= 0; i--) {
                String now = state(a);
                while (now.equals(state(a))) {
                    check(!a.undo().equals("Nothing to undo."), "history too short");
                }
                check(states.get(i).equals(state(a)), "undo did not restore, seed " + seed);
            }
        }
    }

    public static void main(String[] args) {
        testFullJourney();
        testMapUndo();
        testRandomUndo();
        System.out.println("All " + checks + " checks passed.");
    }
}
