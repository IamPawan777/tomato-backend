import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Creates moving riders and orders against a running app, delivers everything,
 * and checks that no order got two riders and no rider went over capacity.
 *
 * Run:  java scripts/Simulator.java [baseUrl] [riders] [orders] [secondsToCreateOrders]
 * Needs EVAL_ENABLED=true on the app.
 */
public class Simulator {

    record Actor(long id, String token) {
    }

    // HTTP/1.1: a hosting proxy limits how many requests one HTTP/2 connection may carry at once
    static final HttpClient HTTP = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    static final int CAPACITY = 2;

    static String base = "http://localhost:8080";
    static String secret = System.getenv().getOrDefault("PAYMENT_WEBHOOK_SECRET", "whsec_aiopen_r2_test");

    static final Map<Long, Long> riderOfOrder = new ConcurrentHashMap<>();
    static final Map<Long, AtomicInteger> load = new ConcurrentHashMap<>();
    static final AtomicInteger delivered = new AtomicInteger();
    static final AtomicInteger doubleAssigned = new AtomicInteger();
    static final AtomicInteger overCapacity = new AtomicInteger();
    static final AtomicInteger errors = new AtomicInteger();

    public static void main(String[] args) throws Exception {
        if (args.length > 0) base = args[0];
        int riderCount = args.length > 1 ? Integer.parseInt(args[1]) : 100;
        int orderCount = args.length > 2 ? Integer.parseInt(args[2]) : 200;
        int seconds = args.length > 3 ? Integer.parseInt(args[3]) : 120;

        // a new spot on every run, so riders of older runs are not mixed in
        double lat = ThreadLocalRandom.current().nextDouble(10, 30);
        double lng = ThreadLocalRandom.current().nextDouble(70, 90);

        String actors = post("/api/eval/actors", null, "{\"riders\":" + riderCount
                + ",\"restaurants\":10,\"customers\":20,\"near\":{\"lat\":" + lat + ",\"lng\":" + lng
                + "},\"rider_capacity\":" + CAPACITY + "}").body();
        List<Actor> riders = actors(actors, "riders");
        List<Actor> restaurants = actors(actors, "restaurants");
        List<Actor> customers = actors(actors, "customers");
        System.out.println("Created " + riders.size() + " riders, " + restaurants.size() + " restaurants");

        Instant start = Instant.now();
        Instant deadline = start.plusSeconds(seconds + 180L);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Actor rider : riders) {
                pool.submit(() -> drive(rider, lat, lng, orderCount, deadline));
            }
            Thread.sleep(2000); // first location pings
            for (int i = 0; i < orderCount; i++) {
                Actor customer = customers.get(i % customers.size());
                Actor restaurant = restaurants.get(i % restaurants.size());
                pool.submit(() -> placeOrder(customer, restaurant));
                Thread.sleep(seconds * 1000L / orderCount);
            }
            while (delivered.get() < orderCount && Instant.now().isBefore(deadline)) {
                System.out.println("delivered " + delivered.get() + "/" + orderCount);
                Thread.sleep(5000);
            }
        }

        System.out.println();
        System.out.println("Time taken          : " + Duration.between(start, Instant.now()).toSeconds() + " s");
        System.out.println("Delivered           : " + delivered.get() + "/" + orderCount);
        System.out.println("Double assignments  : " + doubleAssigned.get());
        System.out.println("Over capacity       : " + overCapacity.get());
        System.out.println("Failed requests     : " + errors.get());
        boolean ok = delivered.get() == orderCount && doubleAssigned.get() == 0 && overCapacity.get() == 0;
        System.out.println(ok ? "PASS" : "FAIL");
        System.exit(ok ? 0 : 1);
    }

    static void placeOrder(Actor customer, Actor restaurant) {
        try {
            var created = send("POST", "/api/orders", customer.token(),
                    "{\"restaurant_id\":" + restaurant.id()
                            + ",\"items\":[{\"name\":\"Thali\",\"quantity\":1,\"price\":150}]}",
                    Map.of("Idempotency-Key", UUID.randomUUID().toString()));
            long orderId = number(expect(created).body(), "id");
            pay(orderId);
            status(orderId, restaurant, "ACCEPTED");
            status(orderId, restaurant, "READY");
        } catch (Exception e) {
            fail("order", e);
        }
    }

    /** One rider: moves, looks for offers, accepts them and delivers. */
    static void drive(Actor rider, double lat, double lng, int orderCount, Instant deadline) {
        var random = ThreadLocalRandom.current();
        double myLat = lat + random.nextDouble(-0.01, 0.01);
        double myLng = lng + random.nextDouble(-0.01, 0.01);
        Instant nextPing = Instant.now();
        record Trip(long orderId, Instant pickUpAt, Instant deliverAt, boolean[] picked) {
        }
        List<Trip> trips = new ArrayList<>();

        while (delivered.get() < orderCount && Instant.now().isBefore(deadline)) {
            try {
                if (!Instant.now().isBefore(nextPing)) {
                    myLat += random.nextDouble(-0.0005, 0.0005);
                    myLng += random.nextDouble(-0.0005, 0.0005);
                    expect(post("/api/riders/" + rider.id() + "/location", rider.token(),
                            "{\"lat\":" + myLat + ",\"lng\":" + myLng + "}"));
                    nextPing = Instant.now().plusSeconds(5);
                }
                String offers = expect(send("GET", "/api/riders/" + rider.id() + "/offers", rider.token(),
                        null, Map.of())).body();
                Matcher m = Pattern.compile("\"offer_id\":(\\d+),\"order_id\":(\\d+)").matcher(offers);
                while (m.find()) {
                    long orderId = Long.parseLong(m.group(2));
                    var result = post("/api/riders/" + rider.id() + "/offers/" + m.group(1) + "/accept",
                            rider.token(), "");
                    if (result.statusCode() == 200) {
                        Long other = riderOfOrder.put(orderId, rider.id());
                        if (other != null && other != rider.id()) doubleAssigned.incrementAndGet();
                        if (load.computeIfAbsent(rider.id(), id -> new AtomicInteger()).incrementAndGet() > CAPACITY) {
                            overCapacity.incrementAndGet();
                        }
                        Instant pickUp = Instant.now().plusSeconds(2);
                        trips.add(new Trip(orderId, pickUp, pickUp.plusSeconds(random.nextInt(3, 8)),
                                new boolean[1]));
                    } else if (result.statusCode() != 409) {
                        expect(result);
                    }
                }
                for (var it = trips.iterator(); it.hasNext(); ) {
                    Trip trip = it.next();
                    if (!trip.picked()[0] && Instant.now().isAfter(trip.pickUpAt())) {
                        status(trip.orderId(), rider, "PICKED_UP");
                        trip.picked()[0] = true;
                    }
                    if (trip.picked()[0] && Instant.now().isAfter(trip.deliverAt())) {
                        load.get(rider.id()).decrementAndGet(); // before the server frees the slot
                        status(trip.orderId(), rider, "DELIVERED");
                        delivered.incrementAndGet();
                        it.remove();
                    }
                }
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                fail("rider " + rider.id(), e);
            }
        }
    }

    static void status(long orderId, Actor actor, String status) throws Exception {
        expect(post("/api/orders/" + orderId + "/status", actor.token(), "{\"status\":\"" + status + "\"}"));
    }

    static void pay(long orderId) throws Exception {
        String body = "{\"id\":\"evt_" + UUID.randomUUID() + "\",\"type\":\"payment.succeeded\",\"data\":{\"order_id\":"
                + orderId + ",\"amount\":150}}";
        long t = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(), "HmacSHA256"));
        String v1 = HexFormat.of().formatHex(mac.doFinal((t + "." + body).getBytes()));
        expect(send("POST", "/api/payments/webhook", null, body, Map.of("X-Signature", "t=" + t + ",v1=" + v1)));
    }

    static HttpResponse<String> post(String path, String token, String body) throws Exception {
        return send("POST", path, token, body, Map.of());
    }

    static HttpResponse<String> send(String method, String path, String token, String body,
            Map<String, String> headers) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        headers.forEach(request::header);
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    static HttpResponse<String> expect(HttpResponse<String> response) {
        if (response.statusCode() >= 300) {
            throw new IllegalStateException(response.statusCode() + " " + response.body());
        }
        return response;
    }

    static void fail(String who, Exception e) {
        if (errors.incrementAndGet() <= 5) System.out.println("error (" + who + "): " + e.getMessage());
    }

    static long number(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":(\\d+)").matcher(json);
        if (!m.find()) throw new IllegalStateException("no " + field + " in " + json);
        return Long.parseLong(m.group(1));
    }

    /** Reads the {"id","token"} objects of one array from the eval response. */
    static List<Actor> actors(String json, String name) {
        int start = json.indexOf("\"" + name + "\":[");
        String array = json.substring(start, json.indexOf(']', start));
        List<Actor> list = new ArrayList<>();
        Matcher m = Pattern.compile("\"id\":(\\d+),\"token\":\"([^\"]+)\"").matcher(array);
        while (m.find()) list.add(new Actor(Long.parseLong(m.group(1)), m.group(2)));
        return list;
    }
}
