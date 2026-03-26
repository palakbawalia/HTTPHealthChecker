import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CopyOnWriteArrayList;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class HealthChecker {

    private static PrintWriter logWriter;
    private static final DateTimeFormatter formatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Thread-safe lists to collect alerts
    private static CopyOnWriteArrayList<String> downAlerts = new CopyOnWriteArrayList<>();
    private static CopyOnWriteArrayList<String> slowAlerts = new CopyOnWriteArrayList<>();

    public static void checkURL(String urlString) {
        try {
            URL url = new URL(urlString);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();

            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setRequestMethod("GET");

            long startTime = System.currentTimeMillis();
            int statusCode = connection.getResponseCode();
            long responseTime = System.currentTimeMillis() - startTime;

            String health;
            if (statusCode == 200 && responseTime < 500) {
                health = "HEALTHY";
            } else if (statusCode == 200 && responseTime >= 500) {
                health = "SLOW";
                slowAlerts.add(urlString + " (" + responseTime + "ms)");
            } else {
                health = "DOWN";
                downAlerts.add(urlString + " (Status: " + statusCode + ")");
            }

            String timestamp = LocalDateTime.now().format(formatter);
            String result = "[" + health + "] " + urlString +
                           " | Status: " + statusCode +
                           " | " + responseTime + "ms" +
                           " | " + timestamp;

            synchronized (HealthChecker.class) {
                System.out.println(result);
                logWriter.println(result);
            }

        } catch (Exception e) {
            String timestamp = LocalDateTime.now().format(formatter);
            String result = "[UNREACHABLE] " + urlString + " | " + timestamp;

            // Unreachable = worst case, treat as DOWN
            downAlerts.add(urlString + " (UNREACHABLE)");

            synchronized (HealthChecker.class) {
                System.out.println(result);
                logWriter.println(result);
            }
        }
    }

    // Print and log the alert summary
    private static void printAlertSummary() {
        System.out.println("\n========== ALERT SUMMARY ==========");
        logWriter.println("\n========== ALERT SUMMARY ==========");

        if (downAlerts.isEmpty() && slowAlerts.isEmpty()) {
            String msg = "✓ All endpoints healthy. No alerts.";
            System.out.println(msg);
            logWriter.println(msg);
        }

        if (!downAlerts.isEmpty()) {
            System.out.println("🔴 DOWN (" + downAlerts.size() + " endpoints):");
            logWriter.println("DOWN (" + downAlerts.size() + " endpoints):");
            for (String alert : downAlerts) {
                System.out.println("   → " + alert);
                logWriter.println("   → " + alert);
            }
        }

        if (!slowAlerts.isEmpty()) {
            System.out.println("🟡 SLOW (" + slowAlerts.size() + " endpoints):");
            logWriter.println("SLOW (" + slowAlerts.size() + " endpoints):");
            for (String alert : slowAlerts) {
                System.out.println("   → " + alert);
                logWriter.println("   → " + alert);
            }
        }

        System.out.println("====================================");
        logWriter.println("====================================");
    }

    public static void main(String[] args) throws Exception {
        String[] urls = {
            "https://www.google.com",
            "https://www.github.com",
            "https://www.amazon.com",
            "https://www.microsoft.com",
            "https://www.cloudflare.com",
            "https://www.akamai.com",
            "https://www.netflix.com",
            "https://www.stackoverflow.com",
            "https://www.wikipedia.org",
            "https://www.invalid-fake-url-123.com"
        };

        logWriter = new PrintWriter(new FileWriter("health_log.txt", true));

        String timestamp = LocalDateTime.now().format(formatter);
        String header = "\n=== Health Check Run: " + timestamp + " ===";
        System.out.println(header);
        logWriter.println(header);

        ExecutorService executor = Executors.newFixedThreadPool(10);

        for (String url : urls) {
            executor.submit(() -> checkURL(url));
        }

        executor.shutdown();
        while (!executor.isTerminated()) {
            Thread.sleep(100);
        }

        // Print alert summary after all checks are done
        printAlertSummary();

        System.out.println("\nResults saved to health_log.txt");
        logWriter.println("Results saved to health_log.txt");
        logWriter.close();
    }
}