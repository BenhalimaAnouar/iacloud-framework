
package io.iacloud.lb.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.vms.Vm;

/**
 * Min-Min-inspired VM selection policy for IA-Cloud.
 *
 * <p>For each Cloudlet received from AdaptiveBroker,
 * the policy selects the VM with the minimum estimated
 * completion time.</p>
 *
 * <p>This implementation is compatible with CloudSim Plus
 * per-Cloudlet VM mapping. It does not reorder the entire
 * waiting Cloudlet batch as the classical global Min-Min
 * scheduling algorithm would.</p>
 *
 * @author Ben Halima Anouar
 * @version 1.0.1
 * @since 1.0
 */
public class MinMinBroker implements VmSelectionPolicy {

    /**
     * Estimated available time for each VM.
     *
     * Values represent predicted workload completion
     * times relative to the current mapping sequence.
     */
    private final Map<Vm, Double> vmAvailableTime =
            new HashMap<>();

    /**
     * Selects a VM for the specified Cloudlet.
     *
     * @param cloudlet Cloudlet to schedule
     * @param vmList list of available VMs
     * @return VM with the lowest estimated completion time
     */
    @Override
    public Vm selectVmForCloudlet(
            Cloudlet cloudlet,
            List<Vm> vmList) {

        // Validate input.
        if (cloudlet == null) {
            throw new IllegalArgumentException(
                    "Cloudlet cannot be null."
            );
        }

        if (vmList == null || vmList.isEmpty()) {
            return Vm.NULL;
        }

        Vm selectedVm = Vm.NULL;

        double minimumCompletionTime =
                Double.MAX_VALUE;

        // Evaluate completion time for the current Cloudlet.
        for (Vm vm : vmList) {

            if (vm == null || vm == Vm.NULL) {
                continue;
            }

            if (vm.getMips() <= 0
                    || vm.getPesNumber() < cloudlet.getPesNumber()) {
                continue;
            }

            double completionTime =
                    estimateCompletionTime(cloudlet, vm);

            if (completionTime < minimumCompletionTime) {

                minimumCompletionTime = completionTime;

                selectedVm = vm;
            }
        }

        if (selectedVm == Vm.NULL) {
            return Vm.NULL;
        }

        // Update the estimated VM workload.
        vmAvailableTime.put(
                selectedVm,
                minimumCompletionTime
        );

        System.out.printf(
                "[Min-Min] Cloudlet %d -> VM %d | "
                + "Estimated completion: %.2f%n",
                cloudlet.getId(),
                selectedVm.getId(),
                minimumCompletionTime
        );

        return selectedVm;
    }

    /**
     * Estimates the completion time of a Cloudlet on a VM.
     *
     * @param cloudlet Cloudlet to evaluate
     * @param vm target VM
     * @return estimated completion time
     */
    private double estimateCompletionTime(
            Cloudlet cloudlet,
            Vm vm) {

        double availableTime =
                vmAvailableTime.getOrDefault(vm, 0.0);

        double executionTime =
                (double) cloudlet.getLength() / vm.getMips();

        return availableTime + executionTime;
    }

    /**
     * Clears internal workload estimates.
     * Useful when starting a new experiment.
     */
    public void reset() {
        vmAvailableTime.clear();
    }

    @Override
    public String toString() {
        return "Min-Min";
    }
}
