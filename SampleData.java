/** Preloads locations, routes and flights (the menu has no "add flight" option). */
public class SampleData {

    public static void loadMap(WeightedGraph graph) {
        String[] locations = {"CheckIn", "Security", "Sorting", "GateA1", "GateA2", "GateB1", "GateB2"};
        for (String name : locations) {
            graph.addZone(name);
        }
        // travel time in minutes
        graph.addRoute("CheckIn", "Security", 5);
        graph.addRoute("Security", "Sorting", 8);
        graph.addRoute("Sorting", "GateA1", 12);
        graph.addRoute("Sorting", "GateB1", 20);
        graph.addRoute("GateA1", "GateA2", 6);
        graph.addRoute("GateA2", "GateB1", 9);
        graph.addRoute("GateB1", "GateB2", 7);
    }

    /** Details: flight number, destination, departure time (HHmm), priority (1 = Urgent), gate. */
    public static void loadFlights(FlightDispatch<?, ?> dispatch) {
        dispatch.preloadFlight(new Flight("MH603", "Singapore", 900, 2, "GateA1"));
        dispatch.preloadFlight(new Flight("AK512", "Penang", 1030, 1, "GateA2"));
        dispatch.preloadFlight(new Flight("MH128", "Melbourne", 1215, 2, "GateB1"));
        dispatch.preloadFlight(new Flight("SQ105", "Singapore", 1500, 2, "GateB2"));
    }
}
