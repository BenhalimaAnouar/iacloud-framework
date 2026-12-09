/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package io.iacloud.lb.factory;



import java.util.HashMap;
import java.util.Map;

/**
 * Stores optional parameters used to create load balancing policies.
 *
 * <p>This class allows policies to receive dynamic arguments without
 * forcing all policies to have the same constructor signature.</p>
 *
 * Example:
 *
 * <pre>
 * PolicyOptions options = new PolicyOptions()
 *      .put("weights", new int[]{3, 2, 1});
 *
 * VmSelectionPolicy policy =
 *      LoadBalancerFactory.create("WRR", options);
 * </pre>
 *
 * @author Anouar Benhalima
 * @version 1.0.0
 */
public class PolicyOptions {

    private final Map<String, Object> values = new HashMap<>();

    /**
     * Adds a parameter.
     *
     * @param key parameter name
     * @param value parameter value
     * @return current PolicyOptions object
     */
    public PolicyOptions put(String key, Object value) {

        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Option key cannot be null or empty.");
        }

        values.put(key, value);

        return this;
    }

    /**
     * Gets an object value.
     *
     * @param key parameter name
     * @return value object
     */
    public Object get(String key) {
        return values.get(key);
    }

    /**
     * Gets an int value.
     *
     * @param key parameter name
     * @param defaultValue default value
     * @return int value
     */
    public int getInt(String key, int defaultValue) {

        Object value = values.get(key);

        if (value == null) {
            return defaultValue;
        }

        if (value instanceof Number number) {
            return number.intValue();
        }

        return Integer.parseInt(value.toString());
    }

    /**
     * Gets an int array value.
     *
     * @param key parameter name
     * @param defaultValue default value
     * @return int array
     */
    public int[] getIntArray(String key, int[] defaultValue) {

        Object value = values.get(key);

        if (value == null) {
            return defaultValue;
        }

        if (value instanceof int[] array) {
            return array;
        }

        if (value instanceof Integer[] array) {

            int[] result = new int[array.length];

            for (int i = 0; i < array.length; i++) {
                result[i] = array[i];
            }

            return result;
        }

        if (value instanceof String text) {

            String[] parts = text.split(",");

            int[] result = new int[parts.length];

            for (int i = 0; i < parts.length; i++) {
                result[i] = Integer.parseInt(parts[i].trim());
            }

            return result;
        }

        throw new IllegalArgumentException(
                "Option '" + key + "' must be int[], Integer[], or comma-separated String."
        );
    }

    /**
     * Checks whether the option exists.
     *
     * @param key parameter name
     * @return true if exists
     */
    public boolean has(String key) {
        return values.containsKey(key);
    }
}