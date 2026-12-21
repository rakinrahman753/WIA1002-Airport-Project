import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Undirected, positive travel times. Zone names are case sensitive. */
public final class WeightedGraph {
    private static final class Edge {
        final String to;
        final int time;

        Edge(String to, int time) {
            this.to = to;
            this.time = time;
        }
    }

    /** A candidate in Dijkstra's frontier. Its priority never changes in place. */
    private static final class Visit {
        final String zone;
        final long time;

        Visit(String zone, long time) {
            this.zone = zone;
            this.time = time;
        }
    }

    public static final class Path {
        public final List<String> zones;
        public final long time;

        private Path(List<String> zones, long time) {
            this.zones = Collections.unmodifiableList(zones);
            this.time = time;
        }

        @Override
        public String toString() {
            return String.join(" -> ", zones) + " (" + time + ")";
        }
    }

    // Hash lookup by zone, with insertion order preserved for the menu.
    private final Map<String, List<Edge>> adjacency = new LinkedHashMap<>();

    public WeightedGraph() {
    }

    /** Independent copy for undo. Each original edge is already stored twice. */
    public WeightedGraph(WeightedGraph other) {
        for (String zone : other.adjacency.keySet()) {
            addZone(zone);
            for (Edge edge : other.adjacency.get(zone)) {
                adjacency.get(zone).add(new Edge(edge.to, edge.time));
            }
        }
    }

    public boolean contains(String zone) {
        return adjacency.containsKey(zone);
    }

    public void addZone(String zone) {
        if (zone == null || zone.trim().isEmpty()) {
            throw new IllegalArgumentException("Zone name is required.");
        }
        if (contains(zone)) {
            throw new IllegalArgumentException("Duplicate zone: " + zone);
        }
        adjacency.put(zone, new ArrayList<>());
    }

    private void requireZone(String zone) {
        if (!contains(zone)) {
            throw new IllegalArgumentException("Unknown zone: " + zone);
        }
    }

    public void addRoute(String from, String to, int time) {
        requireZone(from);
        requireZone(to);
        if (time <= 0 || from.equals(to)) {
            throw new IllegalArgumentException("Use two different zones and a positive time.");
        }
        for (Edge edge : adjacency.get(from)) {
            if (edge.to.equals(to)) {
                throw new IllegalArgumentException("A route already connects these zones.");
            }
        }
        adjacency.get(from).add(new Edge(to, time));
        adjacency.get(to).add(new Edge(from, time));
    }

    public String describe() {
        StringBuilder out = new StringBuilder();
        for (String zone : adjacency.keySet()) {
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(zone).append(" -> ");
            List<String> neighbours = new ArrayList<>();
            for (Edge edge : adjacency.get(zone)) {
                neighbours.add(edge.to + " (" + edge.time + ")");
            }
            out.append(neighbours.isEmpty() ? "(none)" : String.join(", ", neighbours));
        }
        return out.length() == 0 ? "No zones." : out.toString();
    }

    /** Dijkstra with lazy heap updates. Returns null only for disconnected zones. */
    public Path shortestPath(String from, String to) {
        requireZone(from);
        requireZone(to);
        Map<String, Long> best = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        // Route candidates are independent of the team's flight dispatch heap.
        PriorityQueue<Visit> frontier = new PriorityQueue<>(
                Comparator.comparingLong((Visit v) -> v.time).thenComparing(v -> v.zone));
        best.put(from, 0L);
        frontier.add(new Visit(from, 0));

        while (!frontier.isEmpty()) {
            Visit current = frontier.poll();
            if (current.time != best.get(current.zone)) {
                continue; // A shorter route has already superseded this entry.
            }
            if (current.zone.equals(to)) {
                List<String> path = new ArrayList<>();
                for (String zone = to; zone != null; zone = previous.get(zone)) {
                    path.add(zone);
                }
                Collections.reverse(path);
                return new Path(path, current.time);
            }
            for (Edge edge : adjacency.get(current.zone)) {
                long candidate = current.time + edge.time;
                if (candidate < best.getOrDefault(edge.to, Long.MAX_VALUE)) {
                    best.put(edge.to, candidate);
                    previous.put(edge.to, current.zone);
                    frontier.add(new Visit(edge.to, candidate));
                }
            }
        }
        return null;
    }
}
