package io.iacloud.lb.factory;

import io.iacloud.lb.controller.*;
import io.iacloud.lb.loadbalancing.PolicySupplier;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Factory and registry for IA-Cloud VM selection policies.
 */
public final class LoadBalancerFactory {

    private static final Map<String, PolicySupplier> POLICIES =
            new HashMap<>();

    static {
        registerBuiltInPolicies();
    }

    private LoadBalancerFactory() {
        throw new UnsupportedOperationException(
                "LoadBalancerFactory cannot be instantiated."
        );
    }

    /**
     * Registers all built-in IA-Cloud policies.
     */
    private static void registerBuiltInPolicies() {

        register(
                LoadBalancingPolicy.ROUND_ROBIN,
                options -> new RoundRobinBroker()
        );

        register(
                LoadBalancingPolicy.JIQ,
                options -> new JoinIdleQueueBroker()
        );

        register(
                LoadBalancingPolicy.MAX_MIN,
                options -> new MaxMinBroker()
        );

        register(
                LoadBalancingPolicy.MIN_MIN,
                options -> new MinMinBroker()
        );

        register(
                LoadBalancingPolicy.WEIGHTED_ROUND_ROBIN,
                options -> new WeightedRoundRobinBroker(
                        options.getIntArray("weights", new int[]{1, 1, 1})
                )
        );

        register(
                LoadBalancingPolicy.HONEY_BEE,
                options -> new HoneyBeeBroker(
                        options.getInt("initialValue", 0)
                )
        );

        register(
                LoadBalancingPolicy.ANT_COLONY,
                options -> new AntColonyBroker(
                        options.getInt("initialValue", 0)
                )
        );

        register(
                LoadBalancingPolicy.PALB,
                options -> new PALBBroker(
                        options.getInt("initialValue", 0)
                )
        );
    }

    /**
     * Registers a new policy.
     *
     * @param name policy name
     * @param supplier policy supplier
     */
    public static void register(
            String name,
            PolicySupplier supplier
    ) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Policy name cannot be null or empty."
            );
        }

        if (supplier == null) {
            throw new IllegalArgumentException(
                    "Policy supplier cannot be null."
            );
        }

        POLICIES.put(
                normalize(name),
                supplier
        );
    }

    /**
     * Creates a policy without arguments.
     *
     * @param name policy name
     * @return VM selection policy
     */
    public static VmSelectionPolicy create(String name) {
        return create(name, new PolicyOptions());
    }

    /**
     * Creates a policy with runtime arguments.
     *
     * @param name policy name
     * @param options policy options
     * @return VM selection policy
     */
    public static VmSelectionPolicy create(
            String name,
            PolicyOptions options
    ) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Policy name cannot be null or empty."
            );
        }

        if (options == null) {
            options = new PolicyOptions();
        }

        PolicySupplier supplier =
                POLICIES.get(normalize(name));

        if (supplier == null) {
            throw new IllegalArgumentException(
                    "Unknown load balancing policy: " + name
                            + ". Registered policies: "
                            + getRegisteredPolicyNames()
            );
        }

        return supplier.create(options);
    }

    /**
     * Checks whether a policy exists.
     *
     * @param name policy name
     * @return true if registered
     */
    public static boolean exists(String name) {

        if (name == null || name.isBlank()) {
            return false;
        }

        return POLICIES.containsKey(normalize(name));
    }

    /**
     * Returns registered policy names.
     *
     * @return registered policy names
     */
    public static Set<String> getRegisteredPolicyNames() {
        return Collections.unmodifiableSet(POLICIES.keySet());
    }

    /**
     * Normalizes policy names.
     *
     * @param name policy name
     * @return normalized name
     */
    private static String normalize(String name) {
        return name.trim().toLowerCase();
    }
}