package io.iacloud.lb.connection;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.iacloud.lb.factory.ConfigManager;
import io.iacloud.lb.factory.LoadBalancingPolicy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * IaCloudApi connects the IA-Cloud framework to the deployed IA-Cloud
 * prediction model using HTTP/HTTPS.
 *
 * <p>The class loads QoS requirements from {@code config.properties},
 * converts them into a binary metrics array, builds a JSON request body,
 * and sends the request to the IA-Cloud Prediction API.</p>
 *
 * <p>It also supports an optional {@code allowed_algorithms} parameter.
 * When activated in the configuration file, the request is limited to a
 * specific list of load balancing algorithms selected by the user.</p>
 *
 * Example configuration:
 *
 * <pre>
 * api=https://iacloudac.ma/api/predictLb
 * api_key=pk_live_xxxxxxxxx
 *
 * use_allowed_algorithms=yes
 * allowed_algorithms=RoundRobin,JIQ,PALB,CARTON
 * </pre>
 *
 * @author Ben Halima Anouar
 * @version 1.0.0
 * @since 1.0
 */
public class IaCloudApi {

    /**
 * Runtime list of allowed algorithms.
 *
 * <p>This list is initialized from config.properties and updated during
 * simulation by removing algorithms already predicted by IA-Cloud.</p>
 */
    private static final List<String> activeAllowedAlgorithms = new ArrayList<>();




    private static final HttpClient client = HttpClient.newHttpClient();

    private static JsonObject optimizedAlgorithm = null;

    private static String formBody = null;

    private static ConfigManager config = null;

    private static int[] metrics;

    private static final int metricCount = 9;

    private static int AUTO = 0;

    /**
     * Returns the current QoS metrics array.
     *
     * @return current metrics array
     */
    public static int[] getMetrics() {
        return metrics;
    }

    public static int getActiveAllowedAlgorithms() {
        return activeAllowedAlgorithms.size();
    }

    /**
     * Updates the current QoS metrics array.
     *
     * @param metrics new metrics array
     */
    public static void setMetrics(int[] metrics) {
        IaCloudApi.metrics = metrics;
    }

    /**
     * Returns the last optimized algorithm response.
     *
     * @return IA-Cloud API response
     */
    public static JsonObject getOptimizedAlgorithm() {
        return optimizedAlgorithm;
    }

    /**
     * Sets the optimized algorithm response.
     *
     * @param optimizedAlgorithm IA-Cloud response
     */
    public static void setOptimizedAlgorithm(JsonObject optimizedAlgorithm) {
        IaCloudApi.optimizedAlgorithm = optimizedAlgorithm;
    }

    /**
     * Toggles a metric value between 0 and 1.
     *
     * <p>This method is used by the adaptive broker when runtime
     * thresholds are violated.</p>
     *
     * @param pos metric position
     */
    public static void adjustMetrics(int pos) {

        if (metrics == null) {
            throw new IllegalStateException("Metrics are not initialized.");
        }

        if (pos < 0 || pos >= metrics.length) {
            throw new IllegalArgumentException("Invalid metric position: " + pos);
        }


        metrics[pos] = metrics[pos] == 0 ? 1 : 0;
    }


        /**
         * Converts a binary metric value to yes/no.
         *
         * @param value metric value, usually 1 or 0
         * @return "yes" if value is 1, otherwise "no"
         */
        private static String metricToYesNo(int value) {
            return value == 1 ? "yes" : "no";
        }



    /**
     * Reads a string value from the configuration file.
     *
     * @param value property name
     * @return normalized property value
     */
    public static String getValue(String value) {
        return config.getString(value).trim().toLowerCase();
    }

    /**
     * Converts QoS properties from config file to binary metrics.
     *
     * <p>Each QoS value is converted as follows:</p>
     *
     * <ul>
     *   <li>{@code yes} becomes {@code 1}</li>
     *   <li>{@code no} becomes {@code 0}</li>
     * </ul>
     *
     * @param metricsMap map of configuration properties
     */
    public static void fromPropretiesToMetrics(Map<String, String> metricsMap) {

        String[] metricsEnum = {
                "Performance",
                "Throughtput",
                "Overhead",
                "Tolerant",
                "MigrationTime",
                "ResponseTime",
                "RessourceUtilization",
                "Scalability",
                "PowerSaving"
        };

        for (int i = 0; i < metricsEnum.length; i++) {

            String valueMetric = getValue(metricsEnum[i]);

            if (i < metricCount) {
                metrics[i] = valueMetric.equals("yes") ? 1 : 0;
            }
        }
    }

    /**
     * Checks if the metrics array has changed.
     *
     * @param newMetrics previous metrics array
     * @return true if metrics changed
     */
    public static boolean ifMetricsChanged(int[] newMetrics) {

        if (metrics == null || newMetrics == null) {
            return false;
        }

        if (metrics.length != newMetrics.length) {
            return true;
        }

        for (int i = 0; i < metrics.length; i++) {
            if (metrics[i] != newMetrics[i]) {
                return true;
            }
        }

        return false;
    }


/**
 * Returns the correct API endpoint depending on the prediction mode.
 *
 * <p>If allowed algorithms mode is enabled, the customized prediction
 * endpoint is used. Otherwise, the standard prediction endpoint is used.</p>
 *
 * @return selected API endpoint
 */
private static String getSelectedEndpoint() {

    if (isAllowedAlgorithmsEnabled()) {

        if (LoadBalancingPolicy.CUSTOMIZED_API == null
                || LoadBalancingPolicy.CUSTOMIZED_API.isBlank()) {

            throw new IllegalStateException(
                    "customized_api is required when use_allowed_algorithms=yes"
            );
        }

        return LoadBalancingPolicy.CUSTOMIZED_API;
    }

    return LoadBalancingPolicy.API;
}


/**
 * Loads configuration from config.properties.
 *
 * Sensitive values such as API keys are not displayed
 * in the console.
 *
 * @throws IOException if configuration cannot be loaded
 */
private static void loadPropreties() throws IOException {

    config = new ConfigManager("config.properties");

    Map<String, String> metricsMap = new LinkedHashMap<>();

    LoadBalancingPolicy.API =
            config.getString("api").trim();

    LoadBalancingPolicy.CUSTOMIZED_API =
            config.getString("customized_api", "").trim();

    LoadBalancingPolicy.API_KEY =
            config.getString("api_key").trim();

    if (LoadBalancingPolicy.API_KEY.isEmpty()) {
        throw new IllegalStateException(
                "IA-Cloud API key is missing."
        );
    }

    metrics = new int[metricCount];

    System.out.println(
        "================ Load file config ================"
    );

    for (String key : config.getAllKeys()) {

        String value = config.getString(key).trim();

        // Never display sensitive credentials.
        if (key.equalsIgnoreCase("api_key")
                || key.toLowerCase().contains("secret")
                || key.toLowerCase().contains("password")
                || key.toLowerCase().contains("token")) {

            System.out.println(key + " = ********");

            continue;
        }

        // Display non-sensitive properties.
        System.out.println(key + " = " + value);

        metricsMap.put(key, value.toLowerCase());
    }

    System.out.println(
        "=================================================="
    );

    fromPropretiesToMetrics(metricsMap);
}


    /**
     * Initializes IA-Cloud API communication.
     *
     * <p>During the first call, the configuration file is loaded.
     * Then the JSON request body is built and sent to the IA-Cloud API.</p>
     *
     * @throws IOException if configuration or HTTP request fails
     */
    public static void init() throws IOException {

        if (IaCloudApi.AUTO == 0) {
            loadPropreties();
        }

        IaCloudApi.AUTO++;

        formBody = buildRequestBody();


        System.out.println("IA-Cloud endpoint: " + getSelectedEndpoint());
        System.out.println("IA-Cloud request body: " + formBody);

        connect();
    }




/**
 * Builds the JSON body expected by the Laravel API.
 *
 * Converts IA-Cloud binary QoS metrics:
 * 1 -> "yes"
 * 0 -> "no"
 *
 * If customized mode is enabled, the allowed algorithms
 * are also included in the request.
 *
 * @return JSON request body
 */
private static String buildRequestBody() {

    if (metrics == null || metrics.length != 9) {
        throw new IllegalStateException(
                "IA-Cloud requires exactly 9 QoS metrics."
        );
    }

    JsonObject body = new JsonObject();

    // QoS parameters expected by Laravel.
    body.addProperty(
            "performance", metricToYesNo(metrics[0]));

    body.addProperty(
            "throughput", metricToYesNo(metrics[1]));

    body.addProperty(
            "overhead", metricToYesNo(metrics[2]));

    body.addProperty(
            "tolerant", metricToYesNo(metrics[3]));

    body.addProperty(
            "migration_time", metricToYesNo(metrics[4]));

    body.addProperty(
            "response_time", metricToYesNo(metrics[5]));

    body.addProperty(
            "resource_utilization", metricToYesNo(metrics[6]));

    body.addProperty(
            "scalability", metricToYesNo(metrics[7]));

    body.addProperty(
            "power_saving", metricToYesNo(metrics[8]));

    // Customized prediction: optional algorithm filtering.
    if (isAllowedAlgorithmsEnabled()) {

        JsonArray allowedAlgorithms =
                getAllowedAlgorithmsFromConfig();

        if (allowedAlgorithms.isEmpty()) {
            throw new IllegalStateException(
                    "No allowed algorithms are configured."
            );
        }

        body.add(
                "allowed_algorithms",
                allowedAlgorithms
        );
    }

    return body.toString();
}


    /**
     * Checks whether allowed algorithms mode is enabled.
     *
     * <p>Accepted true values are: {@code yes}, {@code true}, and {@code 1}.</p>
     *
     * @return true if allowed algorithms mode is enabled
     */
    private static boolean isAllowedAlgorithmsEnabled() {

        String value = config.getString(
                "use_allowed_algorithms",
                "no"
        ).trim().toLowerCase();

        return value.equals("yes")
                || value.equals("true")
                || value.equals("1");
    }

    /**
     * Reads allowed algorithms from the configuration file.
     *
     * <p>The expected format is:</p>
     *
     * <pre>
     * allowed_algorithms=RoundRobin,JIQ,PALB,CARTON
     * </pre>
     *
     * @return JSON array of allowed algorithms
     */
    /**
 * Reads allowed algorithms from the configuration file and stores them
 * in the runtime activeAllowedAlgorithms list.
 *
 * <p>This method is called only once when the list is empty.</p>
 *
 * @return JSON array of currently allowed algorithms
 */
private static JsonArray getAllowedAlgorithmsFromConfig() {

    if (activeAllowedAlgorithms.isEmpty()) {

        String value = config.getString(
                "allowed_algorithms",
                ""
        ).trim();

        if (!value.isBlank()) {

            String[] algorithms = value.split(",");

            for (String algorithm : algorithms) {

                String cleanAlgorithm = algorithm.trim();

                if (!cleanAlgorithm.isBlank()) {
                    activeAllowedAlgorithms.add(cleanAlgorithm);
                }
            }
        }
    }

    return getActiveAllowedAlgorithmsAsJsonArray();
}


/**
 * Converts the runtime active allowed algorithms list to JsonArray.
 *
 * @return JSON array of active allowed algorithms
 */
private static JsonArray getActiveAllowedAlgorithmsAsJsonArray() {

    JsonArray allowedAlgorithms = new JsonArray();

    for (String algorithm : activeAllowedAlgorithms) {
        allowedAlgorithms.add(algorithm);
    }

    return allowedAlgorithms;
}

/**
 * Removes the last predicted algorithm from activeAllowedAlgorithms.
 *
 * <p>This prevents IA-Cloud from selecting the same algorithm again
 * during the next customized prediction request.</p>
 *
 * @param predictedAlgorithm algorithm predicted by IA-Cloud
 */
public static void excludePredictedAlgorithm(String predictedAlgorithm) {

    if (predictedAlgorithm == null || predictedAlgorithm.isBlank()) {
        return;
    }

    boolean removed = activeAllowedAlgorithms.removeIf(
            algorithm -> algorithm.equalsIgnoreCase(predictedAlgorithm.trim())
    );

    if (removed) {
        System.out.println(
                "Excluded predicted algorithm from next prediction: "
                        + predictedAlgorithm
        );
    }

    System.out.println(
            "Remaining allowed algorithms: "
                    + activeAllowedAlgorithms
    );
}



    /**
     * Sends the HTTP POST request to the IA-Cloud Prediction API.
     *
     * @return IA-Cloud JSON response
     * @throws IOException if the HTTP request fails
     */
    private static JsonObject connect() throws IOException {

        optimizedAlgorithm = null;

        HttpRequest request =
        HttpRequest.newBuilder()
                .uri(URI.create(getSelectedEndpoint()))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("X-API-Key", LoadBalancingPolicy.API_KEY)
                .POST(HttpRequest.BodyPublishers.ofString(formBody))
                .build();

        try {

            HttpResponse<String> response =
                    client.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            optimizedAlgorithm =
                    JsonParser.parseString(response.body()).getAsJsonObject();

            if (!optimizedAlgorithm.has("success")) {
                System.err.println("Invalid IA-Cloud response: " + optimizedAlgorithm);
                return optimizedAlgorithm;
            }

            if (!optimizedAlgorithm.get("success").getAsBoolean()) {
                System.err.println("IA-Cloud error: " + optimizedAlgorithm);
            }

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            System.err.println("IA-Cloud request interrupted: " + ex.getMessage());
        }

        return optimizedAlgorithm;
    }
}