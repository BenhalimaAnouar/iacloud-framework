# IA-Cloud Adaptive Load Balancing Framework

![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)
![Java](https://img.shields.io/badge/Java-21+-orange)
![CloudSim Plus](https://img.shields.io/badge/CloudSim%20Plus-9.x-green)
![Version](https://img.shields.io/badge/Version-1.0.0-blue)
![Academic API](https://img.shields.io/badge/Hosted%20API-Free%20for%20Academic%20Use-success)
# Adaptive Load Balancing Strategies in CloudSim Plus

![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)
![Java](https://img.shields.io/badge/Java-21%2B-orange)
![CloudSim Plus](https://img.shields.io/badge/CloudSim%20Plus-9.x-green)
![Version](https://img.shields.io/badge/Version-1.0.x-blue)
![API](https://img.shields.io/badge/API-Key%20Authentication-blue)

**Intelligent, QoS-aware load-balancing policy selection for CloudSim Plus simulations.**

IA-Cloud is a Java-based research framework that integrates [CloudSim Plus](https://cloudsimplus.org/) with an external IA-Cloud prediction service. It selects a load-balancing policy from QoS requirements and, when supported by the prediction endpoint, a user-defined list of eligible algorithms. The `AdaptiveBroker` can monitor simulation metrics and change its active VM-selection policy during simulation execution.

> **Scope:** A change of VM-selection policy affects subsequent VM mappings. It does **not** automatically migrate Cloudlets that are already queued or executing on a VM. Queue migration and progress-preserving migration require separate scheduler-level implementations.

**Repository:** https://github.com/BenhalimaAnouar/iacloud-framework  
**Hosted prediction platform:** https://iacloudac.ma

## Objectives

- Explore intelligent selection of cloud load-balancing algorithms using QoS requirements.
- Allow administrators to constrain which algorithms are eligible for selection.
- Integrate multiple load-balancing policies through a common Java interface.
- Monitor simulation performance and investigate policy adaptation under changing conditions.
- Support reproducible CloudSim Plus experiments and extensible policy registration.

## Features

- CloudSim Plus integration using a custom `AdaptiveBroker`.
- REST API communication with the IA-Cloud prediction service.
- API-key authentication using the `X-API-Key` request header.
- Nine configurable QoS criteria, sent as named `yes`/`no` JSON fields.
- Optional `allowed_algorithms` list for backend endpoints that support constrained prediction.
- Policy implementations registered through `LoadBalancerFactory`.
- Monitoring of response time, throughput, CPU utilization and tolerance-related metrics.
- `CustomCloudlet` policy attribution and `CustomCloudletsTableBuilder` results reporting.
- Manual selection mode for controlled experiments, without automatic API-driven selection.

**Limitations:** Real Cloudlet migration, guaranteed optimization, and global batch-level Min-Min/Max-Min scheduling should not be inferred from per-Cloudlet VM mapping alone. Report the exact policy implementation and workload in research experiments.

## Architecture

```text
Developer / Researcher
        |
        v
config.properties (QoS, optional candidates, thresholds, API key)
        |
        v
IA-Cloud Java framework
  +--------------------+
  | IaCloudApi          | --- HTTPS POST / JSON / X-API-Key ---> Laravel API
  |                    |                                  (authentication)
  +--------------------+                                         |
        |                                                        v
        |                                               Prediction service
        |                                                        |
        | <----------------------------- selected algorithm -----+
        v
  +--------------------+
  | AdaptiveBroker     | -- selects a registered VmSelectionPolicy
  | QoS monitoring     | -- updates active policy when appropriate
  +--------------------+
        |
        v
CloudSim Plus: Datacenters -> Hosts -> VMs -> Cloudlets
        |
        v
CustomCloudletsTableBuilder / simulation metrics
```

## Requirements

- **JDK 21 or later**, subject to the Java release configured in the project's `pom.xml`.
- **Apache Maven**.
- **CloudSim Plus 9.x**, using the exact dependency version pinned in `pom.xml`.
- An IA-Cloud prediction API endpoint and a valid API key for automatic prediction mode.

> Check the checked-in `pom.xml` before building. The Maven compiler release, installed JDK, and CloudSim Plus artifact version must be compatible; snapshot dependencies may require additional repository configuration.

## Installation

```bash
git clone https://github.com/BenhalimaAnouar/iacloud-framework.git
cd iacloud-framework
mvn clean verify
```

The project source currently uses the Java package root `io.iacloud.lb`. In NetBeans, open the Maven project and run `io.iacloud.lb.Test`. Alternatively, if the Maven Exec plugin is configured for your project, run:

```bash
mvn exec:java -Dexec.mainClass=io.iacloud.lb.Test
```

## Configuration

The Java client reads **`config.properties`** from the working directory. Create it locally, for example by copying a safe `config.properties.example` file. **Do not commit `config.properties` when it contains credentials.**

```properties
# Standard prediction endpoint
api=https://iacloudac.ma/api/predict

# Use a separate endpoint only if the backend provides one
customized_api=

# Authentication: the value recognized by Laravel's X-API-Key middleware
api_key=REPLACE_WITH_YOUR_API_KEY

# Optional constrained prediction
use_allowed_algorithms=no
allowed_algorithms=RR,DynamicRR,Min-Min

# QoS criteria (configuration names retained for compatibility)
Performance=yes
Throughtput=yes
Overhead=yes
Tolerant=no
MigrationTime=yes
ResponseTime=no
RessourceUtilization=yes
Scalability=yes
PowerSaving=no

# Adaptive monitoring thresholds
throughputMax=0.00002
responseTimeMAX=0.4
ressourceCpuMax=80
toleranceMax=2
deadline=1000
tolerance=100
timeMax=10000
```

**Compatibility note:** `Throughtput` and `RessourceUtilization` are spelled this way in the current Java configuration parser. Changing their spelling requires updating that parser. The Java client converts them to correctly named backend JSON fields (`throughput`, `resource_utilization`).

### Configuration options

| Property | Meaning |
| --- | --- |
| `api` | Default prediction endpoint. |
| `customized_api` | Optional endpoint for constrained prediction, if implemented by the backend. |
| `api_key` | Confidential API bearer key sent in `X-API-Key`. |
| `use_allowed_algorithms` | Enables candidate-algorithm filtering (`yes`/`no`). |
| `allowed_algorithms` | Comma-separated registered algorithm identifiers. |
| `Performance` | Performance preference. |
| `Throughtput` | Throughput preference. |
| `Overhead` | Overhead preference. |
| `Tolerant` | Fault-tolerance preference. |
| `MigrationTime` | Migration-time preference. |
| `ResponseTime` | Response-time preference. |
| `RessourceUtilization` | Resource-utilization preference. |
| `Scalability` | Scalability preference. |
| `PowerSaving` | Energy-saving preference. |
| `throughputMax`, `responseTimeMAX`, `ressourceCpuMax`, `toleranceMax` | Thresholds used by the current broker implementation. |
| `deadline`, `tolerance`, `timeMax` | Deadline/tolerance and additional time-related settings; verify active usage in source. |

All nine QoS preferences accept `yes` or `no`. Their meaning is a requested algorithm characteristic, **not** a guarantee that a selected algorithm will achieve a given runtime metric.

### Standard prediction request

The Java client translates its nine internal binary metrics into the JSON format accepted by the current Laravel prediction endpoint:

```http
POST /api/predict HTTP/1.1
Host: iacloudac.ma
Content-Type: application/json
Accept: application/json
X-API-Key: YOUR_API_KEY
```

```json
{
  "performance": "yes",
  "throughput": "yes",
  "overhead": "yes",
  "tolerant": "no",
  "migration_time": "yes",
  "response_time": "no",
  "resource_utilization": "yes",
  "scalability": "yes",
  "power_saving": "no"
}
```

The broker expects an API response containing a successful prediction and a registered algorithm identifier (for example, a JSON object with `success` and `result`). Confirm that the deployed Laravel controller returns the expected fields.

### Customized prediction mode

Set `use_allowed_algorithms=yes` only when the selected backend route accepts an `allowed_algorithms` array. The request then includes the nine QoS fields plus, for example:

```json
"allowed_algorithms": ["RR", "DynamicRR", "Min-Min"]
```

The list is used to constrain candidate algorithms; it does not install or register policy classes automatically. Available algorithms must be registered in `LoadBalancerFactory`. The current client may exclude previously predicted algorithms during an adaptive run; ensure enough candidates remain for the backend's classification requirements.

**Do not assume** the standard `/api/predict` route supports `allowed_algorithms` until the Laravel controller confirms that behavior.

## API authentication and security

The Java client sends the configured API key as:

```java
.header("X-API-Key", LoadBalancingPolicy.API_KEY)
```

The Laravel middleware previously used with this project queries the `public_key` database column. **If that value grants access by itself, treat it as a secret bearer token even though the column is named `public_key`.** Do not publish it, display it in logs, or commit it to Git.

Recommended controls:

1. Require HTTPS in production.
2. Revoke and replace any API key that was committed or shared publicly.
3. Keep `config.properties` out of Git; publish only a placeholder example.
4. Avoid `config.printAll()` and any request-header logging that prints credentials.
5. Have Laravel reject missing, invalid, revoked or expired keys and enforce usage limits.
6. If the domain is protected by Cloudflare, arrange machine-to-machine API access with the hosting administrator. Java-side authentication alone does not bypass an interactive Cloudflare challenge.

Example `.gitignore` entries:

```gitignore
/config.properties
.env
.env.*
!.env.example
target/
nbproject/private/
*.log
```

## Adaptive broker usage

### Automatic API-driven policy selection

```java
import io.iacloud.lb.controller.AdaptiveBroker;
import org.cloudsimplus.core.CloudSimPlus;

CloudSimPlus simulation = new CloudSimPlus();
AdaptiveBroker broker = new AdaptiveBroker(simulation, null);
```

Passing `null` instructs the broker to initialize its policy through the IA-Cloud prediction API, using the configured QoS requirements. In the shared implementation, this mode also registers the broker's runtime QoS-monitoring listener.

### Manual policy selection

```java
import io.iacloud.lb.controller.RoundRobinBroker;

AdaptiveBroker broker = new AdaptiveBroker(
    simulation,
    new RoundRobinBroker()
);
```

Passing an explicit policy bypasses the API-driven initialization branch and is useful for fixed-policy baselines or controlled experiments.

### Minimal simulation example

This example reuses the current project classes. A Host is added to only one Datacenter, and `List<Pe>` is used for the `HostSimple` constructor.

```java
package io.iacloud.lb;

import io.iacloud.lb.controller.AdaptiveBroker;
import io.iacloud.lb.controller.RoundRobinBroker;
import io.iacloud.lb.display.CustomCloudlet;
import io.iacloud.lb.display.CustomCloudletsTableBuilder;
import java.util.ArrayList;
import java.util.List;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.DatacenterSimple;
import org.cloudsimplus.hosts.HostSimple;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.vms.VmSimple;

public class Test {
    public static void main(String[] args) throws Exception {
        var simulation = new CloudSimPlus();
        List<Pe> pes = new ArrayList<>();
        pes.add(new PeSimple(10000));
        pes.add(new PeSimple(10000));

        var host = new HostSimple(16384, 10000, 100000, pes);
        new DatacenterSimple(simulation, List.of(host));

        var broker = new AdaptiveBroker(simulation, new RoundRobinBroker());
        var vm0 = new VmSimple(1000, 1);
        var vm1 = new VmSimple(1000, 1);
        vm0.setRam(1024).setBw(1000).setSize(1000);
        vm1.setRam(1024).setBw(1000).setSize(1000);

        broker.submitVmList(List.of(vm0, vm1));
        broker.submitCloudletList(List.of(
            new CustomCloudlet(10000, 1),
            new CustomCloudlet(20000, 1),
            new CustomCloudlet(30000, 1)
        ));

        simulation.start();
        new CustomCloudletsTableBuilder(
            broker.getCloudletFinishedList()
        ).build();
    }
}
```

For automatic prediction, change the broker constructor's second argument to `null`, provide a valid API key, and confirm that the endpoint returns an algorithm registered in the framework.

## Cloudlet states and policy switching

The broker can inspect Cloudlet states such as `INSTANTIATED`, `READY`, `QUEUED`, `INEXEC`, `PAUSED`, and `SUCCESS`. The current policy-switching interface changes which policy is used for **future VM mappings**.

| State | Safe behavior currently described |
| --- | --- |
| New/unmapped Cloudlets | Map using the currently active policy. |
| Already queued Cloudlets | Do not resubmit; moving tasks requires scheduler-level queue migration. |
| Running Cloudlets | Continue current execution unless a separate progress-preserving migration is implemented. |
| Finished Cloudlets | Preserve historical result and policy attribution. |

A Cloudlet's policy label should be recorded when it is actually mapped or migrated, not overwritten merely because the active policy changed.

### Experimental scenarios

- **Fixed-policy baseline:** One algorithm for the entire workload.
- **Sequential policy switching:** Different new Cloudlet batches receive different policies during one simulation.
- **QoS-driven future mappings:** A metric threshold triggers another prediction; subsequent mappings use the updated policy.
- **Queued/running migration:** Future extension, not a verified implemented capability in this README.
---
## 🧪 IA-Cloud Configuration

The `iacloud.properties` file controls the behavior of the IA-Cloud Adaptive Load Balancing Framework.

The framework automatically loads this configuration at startup and uses it to:

- Authenticate with the IA-Cloud Prediction API.
- Configure the initial QoS requirements.
- Define adaptive load balancing thresholds.
- Monitor the cloud environment during simulation.

---

### Example Configuration

```properties
############################################################
# IA-Cloud Prediction API
############################################################

api=https://iacloudac.ma/api/predictLb
api_key=YOUR-API-KEY

############################################################
# Initial QoS Requirements
############################################################

Performance=yes
Throughtput=no
Overhead=yes
Tolerant=yes
MigrationTime=yes
ResponseTime=yes
RessourceUtilization=no
Scalability=yes
PowerSaving=no

############################################################
# Adaptive Monitoring Parameters
############################################################

toleranceMax=2
deadline=1000
tolerance=100
timeMax=10000
throughputMax=0.00002
responseTimeMAX=0.4
ressourceCpuMax=80
```

---

### Configuration Parameters

### Prediction API

| Property | Description |
|-----------|-------------|
| `api` | IA-Cloud Prediction API endpoint. |
| `api_key` | API Key generated from the IA-Cloud Developer Dashboard. |

---

#### QoS Requirements

These parameters represent the user's desired Quality of Service (QoS). The framework sends them to the IA-Cloud Prediction API before starting the simulation.

Possible values:

- `yes`
- `no`

| Property | Description |
|-----------|-------------|
| `Performance` | High overall system performance. |
| `Throughtput` | Maximize throughput. |
| `Overhead` | Minimize load balancing overhead. |
| `Tolerant` | Increase fault tolerance. |
| `MigrationTime` | Reduce virtual machine migration time. |
| `ResponseTime` | Minimize response time. |
| `RessourceUtilization` | Improve resource utilization. |
| `Scalability` | Support scalable cloud infrastructures. |
| `PowerSaving` | Optimize energy consumption. |

Example:

```properties
Performance=yes
Throughtput=no
Overhead=yes
Tolerant=yes
MigrationTime=yes
ResponseTime=yes
RessourceUtilization=no
Scalability=yes
PowerSaving=no
```

## Adaptive Monitoring

After the initial prediction, the framework continuously monitors the cloud environment.

If one or more thresholds are exceeded, IA-Cloud automatically requests a new prediction and dynamically changes the load balancing algorithm.

| Property | Description |
|-----------|-------------|
| `toleranceMax` | Maximum number of tolerated violations before adaptation. |
| `deadline` | Maximum acceptable task deadline (milliseconds). |
| `tolerance` | Allowed execution tolerance. |
| `timeMax` | Maximum execution time. |
| `throughputMax` | Throughput threshold used for adaptation. |
| `responseTimeMAX` | Maximum acceptable response time (seconds). |
| `ressourceCpuMax` | Maximum CPU utilization (%) before adaptation. |

---

## Adaptive Workflow

```text
Load Configuration
        │
        ▼
Read QoS Requirements
        │
        ▼
Authenticate using API Key
        │
        ▼
Call IA-Cloud Prediction API
        │
        ▼
Receive Best Load Balancing Algorithm
        │
        ▼
Initialize AdaptiveBroker
        │
        ▼
Start Cloud Simulation
        │
        ▼
Monitor QoS Metrics
        │
        ▼
Threshold Exceeded?
        │
     Yes ▼ No
        │
        ▼
Request New Prediction
        │
        ▼
Switch Load Balancing Algorithm
```

---

# Security

> **Important**

The API Key uniquely identifies your application.

Never expose your production API Key in public repositories.

For production deployments, it is recommended to store sensitive credentials using environment variables or a secure secrets manager instead of committing them to version control.

## Metrics and reproducibility


## 🔬 Research Contributions

For research experiments, report:

- Exact framework commit and CloudSim Plus version.
- Number and configuration of Datacenters, Hosts and VMs.
- Cloudlet counts, lengths, PE requirements and arrival/submission patterns.
- The full candidate policy set and how each policy is implemented.
- QoS inputs, monitoring thresholds and policy-change trigger events.
- Random seeds, repetitions, workloads and statistical summaries.
- Whether Cloudlets were **newly mapped** or actually **migrated**.

Run a small correctness test before stress tests (for example, 10 Cloudlets, then 1,000, then 3,000). Ensure that all tasks complete once, policy labels remain accurate, and simulation metrics are based on valid timestamps.

## Project structure

The principal packages and classes referenced in the current framework are:

```text
src/main/java/io/iacloud/lb/
  Test.java
  connection/
    IaCloudApi.java
  controller/
    AdaptiveBroker.java
    VmSelectionPolicy.java
    RoundRobinBroker.java
    MinMinBroker.java
  display/
    CustomCloudlet.java
    CustomCloudletsTableBuilder.java
  factory/
    ConfigManager.java
    LoadBalancerFactory.java
    LoadBalancingPolicy.java
```

This is a **conceptual subset**, not an exhaustive file listing. Additional policies and support classes may be present in the repository.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| HTTP 401 | `X-API-Key` missing or unrecognized by Laravel middleware. |
| HTTP 403 | API key disabled/expired, application access denied, or upstream security challenge. |
| HTML instead of JSON | Check whether Cloudflare or another proxy intercepted the request. |
| Unexpected JSON response | Confirm field names and backend response contract (`success`, `result`). |
| Unsupported algorithm | Ensure the returned algorithm is registered in `LoadBalancerFactory`. |
| No suitable VM | Check PE, RAM, storage, bandwidth, and Host allocations. |
| Duplicated Cloudlets | Do not resubmit already running or submitted Cloudlets. |
| Incorrect policy labels | Set the label when VM mapping succeeds; do not relabel prior work. |

## Contributing

Contributions are welcome for new policies, improved metrics, automated tests, documentation, realistic workloads, policy registry integration and verified task-migration support. Please include reproducible experiments and describe whether a policy is a full published algorithm or a simplified VM-selection variant.

## License and hosted service

The original README identifies the **Java framework** as released under the **Apache License 2.0**. Check that the repository includes the matching `LICENSE` file and that the statement reflects the intended distribution terms. Apache 2.0 allows commercial use of the licensed framework.

The **hosted IA-Cloud prediction service** at https://iacloudac.ma is a separate service and is **not** part of this repository. Access requires an API key, and the platform may impose its own academic/non-commercial access and commercial subscription terms. Such hosted-service terms do not override the Apache 2.0 permissions granted for the Java code.

For hosted-service access or commercial-service inquiries, consult https://iacloudac.ma or contact **benhalimaanouar@gmail.com**.

## Author

**Anouar Ben Halima**  
IA-Cloud Adaptive Load Balancing Framework

## Future work

- Ontology-supported enrichment of algorithm/QoS profiles.
- Graphical interface for selecting eligible algorithms and configuring QoS requirements.
- Verified batch-level scheduling and queue/running Cloudlet migration.
- Additional workload evaluation and real-infrastructure integration.
