# LocalStacker – Local Cloud Infrastructure & RAG Operations Platform

**LocalStacker** is a locally hosted cloud-orchestration and monitoring backend built with **Spring Boot**, **PostgreSQL**, **SSH (JSch)**, and a **Python RAG (Retrieval-Augmented Generation)** pipeline. It mimics core cloud provider capabilities (registering compute nodes, health checks, CPU/RAM telemetry, and remote application deployment) on local Ubuntu virtual machines, and allows operators to query infrastructure logs using natural language.

---

## Architecture Overview

```text
[ Windows Laptop ]
 ├── Spring Boot REST API (Port 8080 + Swagger UI)
 │    ├── model/       -> JPA Entities (ServerNode, MetricLog, DeploymentRecord)
 │    ├── repository/  -> Spring Data JPA Interfaces
 │    ├── service/     -> SshExecutionService (Remote Linux commands via JSch)
 │    └── controller/  -> CloudOpsController (REST APIs + RAG Snapshot Export)
 ├── PostgreSQL (Port 5432) -> Stores VM registry, metrics, and deployment logs
 └── Python RAG Notebook (ChromaDB + Gemini) -> Ingests DB snapshot & answers queries
          │
          ▼ (Local Network / SSH Port 22)
[ Ubuntu VM (VMware Workstation / VirtualBox / WSL2) ]
 └── Executes health checks, telemetry commands, and app deployments (Port 8081)
```

### Architectural Note: Why `POST /api/servers` Registers Instead of Provisioning a VM
`POST /api/servers` saves an existing VM's IP address and SSH credentials into PostgreSQL rather than interacting directly with the VMware hypervisor API (`vmrun`) to clone or boot new virtual machines. Separating **hypervisor provisioning** from **node registration & SSH orchestration** keeps the platform hypervisor-agnostic (working identically across VMware, VirtualBox, WSL2, or AWS EC2).

---

## 1. Prerequisites & Virtual Machine Setup

### A. Host Machine Requirements
* **Java 17+** (Project tested on Java 25 / Spring Boot 4.0)
* **PostgreSQL** running locally on port `5432`
* **Python 3.10+** (or Google Colab) with a **`GOOGLE_API_KEY`** from Google AI Studio

### B. Ubuntu VM Setup (VMware Workstation or Alternatives)
1. Install **VMware Workstation Pro/Player** (or alternatives: **Oracle VirtualBox**, **Hyper-V**, or **WSL2 Ubuntu**).
2. Create an **Ubuntu Server/Desktop VM** (allocate at least **1.5–2 GB RAM** and use **NAT** or **Bridged** networking).
3. Boot the Ubuntu VM, open its terminal, install/start the OpenSSH server, and check its local IP address:
   ```bash
   sudo apt update && sudo apt install -y openssh-server
   sudo service ssh start
   hostname -I
   ```
   *(Note the first IP returned, e.g., `192.168.198.133`, and your Ubuntu username, e.g., `kavinilavu`).*
4. Verify connectivity from Windows PowerShell:
   ```powershell
   ssh <your-ubuntu-username>@<VM-IP>
   ```

---

## 2. Database & Spring Boot Setup

### A. Create PostgreSQL Database
Open `psql` or pgAdmin and run:
```sql
CREATE DATABASE localstacker_db;
```

### B. Configure `src/main/resources/application.properties`
Update your PostgreSQL password (do **not** wrap the password in quotes):
```properties
spring.application.name=localstacker
spring.datasource.url=jdbc:postgresql://localhost:5432/localstacker_db
spring.datasource.username=postgres
spring.datasource.password=YOUR_POSTGRES_PASSWORD
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
```

### C. Project Structure (`src/main/java/com/example/localstacker/`)
* **`model/`**: `ServerNode.java`, `MetricLog.java`, `DeploymentRecord.java` (auto-creates PostgreSQL tables).
* **`repository/`**: `ServerNodeRepository.java`, `MetricLogRepository.java`, `DeploymentRecordRepository.java`.
* **`service/`**: `SshExecutionService.java` (connects via JSch over port 22 and executes remote shell commands).
* **`controller/`**: `CloudOpsController.java` (exposes CRUD, Ping, Monitor, Deploy, and RAG snapshot endpoints).

### D. Run the Application
Navigate to the root folder containing `pom.xml` and run:
```powershell
.\mvnw.cmd spring-boot:run
```
Once you see `Started LocalstackerApplication`, open the interactive API console in your browser:
* **Swagger UI:** `http://localhost:8080/swagger-ui.html`

---

## 3. API Reference & Input Formats

All endpoints can be tested directly in **Swagger UI** (`Try it out` -> `Execute`).

| Method & Endpoint | Description | Input Format / Parameters |
| :--- | :--- | :--- |
| **`POST /api/servers`** | Register an existing VM in PostgreSQL | **JSON Body:**<br>`{"name": "ubuntu-node-01", "ipAddress": "192.168.198.133", "sshPort": 22, "username": "kavinilavu", "password": "your_vm_password"}` |
| **`GET /api/servers`** | List all registered VMs | *None* |
| **`PUT /api/servers/{id}`** | Update VM details | **Path:** `id` (`1`)<br>**JSON Body:** Same schema as `POST /api/servers` |
| **`DELETE /api/servers/{id}`** | Delete VM record from DB | **Path:** `id` (`1`) |
| **`POST /api/servers/{id}/ping`** | Verify SSH reachability (`uptime -p`) | **Path:** `id` (`1`) |
| **`POST /api/servers/{id}/monitor`** | Capture live CPU & RAM into `MetricLog` | **Path:** `id` (`1`) |
| **`GET /api/servers/{id}/metrics`** | View stored CPU/RAM history | **Path:** `id` (`1`) |
| **`POST /api/servers/{id}/deploy`** | Run remote deployment command on VM | **Path:** `id` (`1`)<br>**Query Params:**<br>`appName`: `python-web`<br>`command`: `nohup python3 -m http.server 8081 >/dev/null 2>&1 &` |
| **`GET /api/servers/{id}/deployments`** | View deployment history & logs | **Path:** `id` (`1`) |
| **`GET /api/rag/knowledge-base`** | Download full DB state as `.txt` snapshot | *None* (Downloads `localstacker_snapshot.txt`) |

> **Verify Remote Deployment:** After running `POST /api/servers/1/deploy` with the Python HTTP server command above, visit **`http://<VM-IP>:8081`** in your browser to see the live application running inside the Ubuntu VM.

---

## 4. RAG Pipeline Setup (ChromaDB + Gemini)

The RAG pipeline turns your PostgreSQL infrastructure logs into a searchable knowledge base with structured JSON answers.

1. **Export Snapshot:** Call **`GET /api/rag/knowledge-base`** in Swagger UI (or browser) and save **`localstacker_snapshot.txt`**.
2. **Install Python Dependencies:**
   ```bash
   pip install -q google-genai chromadb pydantic numpy
   ```
3. **Configure API Key:**
   * **Google Colab:** Open the **Secrets** (key icon) in the left sidebar, add `GOOGLE_API_KEY`, and toggle notebook access ON.
   * **Local Jupyter:** Set `os.environ["GOOGLE_API_KEY"] = "your_api_key"`.
4. **Run the Notebook Cells:**
   * **Load & Chunk:** Upload `localstacker_snapshot.txt`, split records into chunks, and embed them using `gemini-embedding-001`.
   * **Vector Store:** Store embeddings in a fresh **ChromaDB** collection (`localstacker`).
   * **Query with Structured Output:** Ask natural language questions (e.g., *"Which VMs are online?"*, *"Why did demo-nginx fail?"*, or *"What apps are deployed?"*). ChromaDB retrieves the top-$k$ matching log lines and `gemini-2.5-flash-lite` returns a Pydantic-validated JSON response (`found`, `answer`, and `sources`).