package com.example.localstacker.controller;

import com.example.localstacker.model.DeploymentRecord;
import com.example.localstacker.model.MetricLog;
import com.example.localstacker.model.ServerNode;
import com.example.localstacker.repository.DeploymentRecordRepository;
import com.example.localstacker.repository.MetricLogRepository;
import com.example.localstacker.repository.ServerNodeRepository;
import com.example.localstacker.service.SshExecutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CloudOpsController {

    private final ServerNodeRepository serverRepo;
    private final MetricLogRepository metricRepo;
    private final DeploymentRecordRepository deployRepo;
    private final SshExecutionService sshService;

    // --- 1. VM CRUD OPERATIONS ---

    @PostMapping("/servers")
    public ServerNode registerServer(@RequestBody ServerNode node) {
        return serverRepo.save(node);
    }

    @GetMapping("/servers")
    public List<ServerNode> getAllServers() {
        return serverRepo.findAll();
    }

    @PutMapping("/servers/{id}")
    public ServerNode updateServer(@PathVariable Long id, @RequestBody ServerNode updated) {
        ServerNode existing = serverRepo.findById(id).orElseThrow();
        existing.setName(updated.getName());
        existing.setIpAddress(updated.getIpAddress());
        existing.setSshPort(updated.getSshPort());
        existing.setUsername(updated.getUsername());
        existing.setPassword(updated.getPassword());
        return serverRepo.save(existing);
    }

    @DeleteMapping("/servers/{id}")
    public String deleteServer(@PathVariable Long id) {
        serverRepo.deleteById(id);
        return "Server record deleted from DB: " + id;
    }

    // --- 2. CLOUDOPS: PING, MONITOR & DEPLOY ---

    @PostMapping("/servers/{id}/ping")
    public ServerNode pingServer(@PathVariable Long id) {
        ServerNode node = serverRepo.findById(id).orElseThrow();
        try {
            sshService.runCommand(node, "uptime -p");
            node.setStatus("ONLINE");
        } catch (Exception e) {
            node.setStatus("OFFLINE");
        }
        return serverRepo.save(node);
    }

    @PostMapping("/servers/{id}/monitor")
    public MetricLog monitorServer(@PathVariable Long id) throws Exception {
        ServerNode node = serverRepo.findById(id).orElseThrow();
        String cpu = sshService.runCommand(node, "top -bn1 | grep 'Cpu(s)' | awk '{print $2 + $4 \"%\"}'");
        String ram = sshService.runCommand(node, "free -h | awk '/Mem:/ {print $3 \" / \" $2}'");

        MetricLog log = new MetricLog();
        log.setServerId(id);
        log.setCpuUsage(cpu);
        log.setMemoryUsage(ram);
        return metricRepo.save(log);
    }

    @GetMapping("/servers/{id}/metrics")
    public List<MetricLog> getMetricsHistory(@PathVariable Long id) {
        return metricRepo.findByServerId(id);
    }

    @PostMapping("/servers/{id}/deploy")
    public DeploymentRecord deployApp(
            @PathVariable Long id,
            @RequestParam(defaultValue = "demo-nginx") String appName,
            @RequestParam(defaultValue = "docker rm -f demo-nginx 2>/dev/null; docker run -d --name demo-nginx -p 8081:80 nginx:alpine") String command) {

        ServerNode node = serverRepo.findById(id).orElseThrow();
        DeploymentRecord record = new DeploymentRecord();
        record.setServerId(id);
        record.setAppName(appName);
        record.setImageOrCommand(command);

        try {
            String output = sshService.runCommand(node, command);
            record.setStatus("SUCCESS");
            record.setLogs(output);
        } catch (Exception e) {
            record.setStatus("FAILED");
            record.setLogs(e.getMessage());
        }
        return deployRepo.save(record);
    }

    @GetMapping("/servers/{id}/deployments")
    public List<DeploymentRecord> getDeploymentHistory(@PathVariable Long id) {
        return deployRepo.findByServerId(id);
    }

    // --- 3. RAG KNOWLEDGE BASE FEED ---

    @GetMapping(value = "/rag/knowledge-base", produces = "text/plain")
public org.springframework.http.ResponseEntity<String> getRagContext() {
    StringBuilder sb = new StringBuilder("=== LOCALSTACKER INFRASTRUCTURE STATE ===\n\n");
    for (ServerNode s : serverRepo.findAll()) {
        sb.append(String.format("VM [ID=%d, Name=%s, IP=%s, Status=%s]\n",
                s.getId(), s.getName(), s.getIpAddress(), s.getStatus()));
    }
    sb.append("\n=== RECENT METRICS ===\n");
    for (MetricLog m : metricRepo.findAll()) {
        sb.append(String.format("VM ID %d at %s -> CPU: %s, RAM: %s\n",
                m.getServerId(), m.getRecordedAt(), m.getCpuUsage(), m.getMemoryUsage()));
    }
    sb.append("\n=== DEPLOYMENT HISTORY ===\n");
    for (DeploymentRecord d : deployRepo.findAll()) {
        sb.append(String.format("VM ID %d | App: %s | Status: %s | Time: %s | Logs: %s\n",
                d.getServerId(), d.getAppName(), d.getStatus(), d.getDeployedAt(), d.getLogs()));
    }
    return org.springframework.http.ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"localstacker_snapshot.txt\"")
            .body(sb.toString());
}
}