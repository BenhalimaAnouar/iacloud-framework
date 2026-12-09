
package io.iacloud.lb;

import io.iacloud.lb.controller.AdaptiveBroker;
import io.iacloud.lb.display.CustomCloudlet;
import io.iacloud.lb.display.CustomCloudletsTableBuilder;
import io.iacloud.lb.factory.LoadBalancerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.DatacenterSimple;
import org.cloudsimplus.hosts.HostSimple;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.vms.Vm;
import org.cloudsimplus.vms.VmSimple;

/**
 * IA-Cloud large-scale multi-policy experiment.
 *
 * Batch 1: 1000 Cloudlets with Round Robin
 * Batch 2: 1000 Cloudlets with Min-Min
 * Batch 3: 1000 Cloudlets with Max-Min
 *
 * Each batch starts when the previous batch finishes.
 *
 * @author Ben Halima Anouar
 * @version 1.0.1
 */
public class Test {

    private static final int CLOUDLETS_PER_BATCH = 10;
    private static final int NUMBER_OF_VMS = 8;
    private static final int HOST_PES = 4;

    private static final long RAM = 65536;
    private static final long BW = 100000;
    private static final long STORAGE = 1000000;

    // These keys must exist in LoadBalancerFactory.
    private static final String[] POLICIES = {
        "RR",
        "Min-Min",
        "Max-Min"
    };

    private static AdaptiveBroker broker0;

    public static void main(String[] args) throws IOException {

        // 1. Initialize the simulation.
        CloudSimPlus simulation = new CloudSimPlus();

        // 2. Create two different Hosts.
        HostSimple host0 = createHost();
        HostSimple host1 = createHost();

        // 3. Create two Datacenters.
        new DatacenterSimple(simulation, List.of(host0));
        new DatacenterSimple(simulation, List.of(host1));

        // 4. Create the broker with an explicit initial policy.
        // This isolates the experiment from automatic API switching.
        broker0 = new AdaptiveBroker(
                simulation,
                null
        );

        // 5. Create and submit the VMs.
        List<Vm> vmList = createVms(NUMBER_OF_VMS);
        broker0.submitVmList(vmList);

        // 6. Create three DISTINCT Cloudlet batches.
        List<List<Cloudlet>> batches = new ArrayList<>();

        Random random = new Random(42);

        for (int i = 0; i < POLICIES.length; i++) {

            batches.add(
                    createCloudlets(
                            CLOUDLETS_PER_BATCH,
                            random
                    )
            );
        }

        System.out.println(
                "============================================"
        );
        System.out.println("IA-CLOUD LARGE-SCALE EXPERIMENT");
        System.out.println("Cloudlets: " +
                CLOUDLETS_PER_BATCH * POLICIES.length);
        System.out.println("VMs: " + NUMBER_OF_VMS);
        System.out.println("Policies: " +
                String.join(" -> ", POLICIES));
        System.out.println(
                "============================================"
        );

        // 7. Register completion listeners and start Batch 1.
        submitBatch(simulation, batches, 0);

        // 8. Run the entire experiment.
        simulation.start();

        // 9. Collect finished Cloudlets.
        List<Cloudlet> finished =
                broker0.getCloudletFinishedList();

        // 10. Check for duplicate IDs.
        Set<Long> uniqueIds = new HashSet<>();

        for (Cloudlet c : finished) {
            uniqueIds.add(c.getId());
        }

        System.out.println(
                "\n========== EXPERIMENT SUMMARY =========="
        );

        System.out.println(
                "Total expected Cloudlets: " +
                CLOUDLETS_PER_BATCH * POLICIES.length
        );

        System.out.println(
                "Total finished Cloudlets: " + finished.size()
        );

        System.out.println(
                "Unique finished Cloudlet IDs: " + uniqueIds.size()
        );

        System.out.println(
                "Simulation time: " + simulation.clock()
        );

        System.out.println(
                "\n========== RESULTS PER POLICY =========="
        );

        for (String policyName : POLICIES) {

            long count = finished.stream()
                    .filter(c -> c instanceof CustomCloudlet)
                    .map(c -> (CustomCloudlet) c)
                    .filter(c -> policyMatches(
                            policyName,
                            c.getPolicy()
                    ))
                    .count();

            System.out.printf(
                    "%-15s : %d Cloudlets%n",
                    policyName,
                    count
            );
        }

        // Display only 30 Cloudlets to avoid a huge table.
        System.out.println(
                "\n========== FIRST 30 FINISHED CLOUDLETS =========="
        );

        new CustomCloudletsTableBuilder(
                finished.stream().limit(30).toList()
        ).build();
    }


/**
 * Creates a Host with the required resources and CPU cores.
 *
 * @return configured Host
 */
private static HostSimple createHost() {

    // Important: use List<Pe>, not List<PeSimple>.
    List<Pe> peList = new ArrayList<>();

    for (int i = 0; i < HOST_PES; i++) {
        peList.add(new PeSimple(10000));
    }

    return new HostSimple(
            RAM,
            BW,
            STORAGE,
            peList
    );
}


    /**
     * Creates the virtual machines.
     *
     * @param count number of VMs
     * @return VM list
     */
    private static List<Vm> createVms(int count) {

        List<Vm> vmList = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            VmSimple vm = new VmSimple(1000, 1);

            vm.setRam(2048)
              .setBw(1000)
              .setSize(10000);

            vmList.add(vm);
        }

        return vmList;
    }

    /**
     * Creates Cloudlets with different workloads.
     *
     * The random seed is fixed in main() so experiments
     * can be repeated with the same Cloudlet lengths.
     *
     * @param count number of Cloudlets
     * @param random seeded random generator
     * @return Cloudlet list
     */
    private static List<Cloudlet> createCloudlets(
            int count,
            Random random) {

        List<Cloudlet> cloudlets = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            // Variable lengths between 5,000 and 50,000 MI.
            long length = 5000 + random.nextInt(45001);

            CustomCloudlet cloudlet =
                    new CustomCloudlet(length, 1);

            cloudlets.add(cloudlet);
        }

        return cloudlets;
    }

    /**
     * Submits one batch and schedules the next batch
     * after all Cloudlets in the current batch finish.
     *
     * @param simulation current simulation
     * @param batches list of Cloudlet batches
     * @param batchIndex current batch index
     */
    private static void submitBatch(
            CloudSimPlus simulation,
            List<List<Cloudlet>> batches,
            int batchIndex) {

        if (batchIndex >= batches.size()) {
            return;
        }

        List<Cloudlet> currentBatch =
                batches.get(batchIndex);

        String policyName = POLICIES[batchIndex];

        // Change policy for the current batch.
        if (batchIndex > 0) {

            broker0.setPolicy(
                    LoadBalancerFactory.create(policyName)
            );
        }

        System.out.println(
                "\n============================================"
        );

        System.out.printf(
                "[%.2f] STARTING BATCH %d%n",
                simulation.clock(),
                batchIndex + 1
        );

        System.out.println("Active policy: " + policyName);
        System.out.println(
                "Cloudlets: " + currentBatch.size()
        );

        System.out.println(
                "============================================"
        );

        AtomicInteger finishedCount =
                new AtomicInteger(0);

        // Completion listeners for the current batch.
        for (Cloudlet cloudlet : currentBatch) {

            cloudlet.addOnFinishListener(info -> {

                int count =
                        finishedCount.incrementAndGet();

                // Show progress every 100 completions.
                if (count % 100 == 0
                        || count == currentBatch.size()) {

                    System.out.printf(
                            "[%.2f] Batch %d progress: %d/%d%n",
                            simulation.clock(),
                            batchIndex + 1,
                            count,
                            currentBatch.size()
                    );
                }

                // Once all Cloudlets finish, start next batch.
                if (count == currentBatch.size()) {

                    System.out.printf(
                            "\n[%.2f] BATCH %d COMPLETED%n",
                            simulation.clock(),
                            batchIndex + 1
                    );

                    // Submit the next batch while running.
                    submitBatch(
                            simulation,
                            batches,
                            batchIndex + 1
                    );
                }
            });
        }

        // Each Cloudlet batch is submitted exactly once.
        broker0.submitCloudletList(currentBatch);
    }

    /**
     * Compares a registered policy key with a policy
     * display name stored in CustomCloudlet.
     */
    private static boolean policyMatches(
            String policyKey,
            String displayName) {

        if (displayName == null) {
            return false;
        }

        String normalized = displayName
                .replace("-", "")
                .replace(" ", "")
                .toLowerCase();

        String key = policyKey
                .replace("-", "")
                .replace(" ", "")
                .toLowerCase();

        if ("rr".equals(key)) {
            return "roundrobin".equals(normalized)
                    || "rr".equals(normalized);
        }

        return key.equals(normalized);
    }
}
