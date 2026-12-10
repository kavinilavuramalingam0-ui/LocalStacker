package com.example.localstacker.service;

import com.example.localstacker.model.ServerNode;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Service
public class SshExecutionService {

    public String runCommand(ServerNode node, String command) throws Exception {
        JSch jsch = new JSch();
        Session session = jsch.getSession(node.getUsername(), node.getIpAddress(), node.getSshPort());
        session.setPassword(node.getPassword());
        session.setConfig("StrictHostKeyChecking", "no");
        session.connect(5000);

        ChannelExec channel = (ChannelExec) session.openChannel("exec");
        channel.setCommand(command);
        InputStream in = channel.getInputStream();
        InputStream err = channel.getErrStream();
        channel.connect(5000);

        String output = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        String error = new String(err.readAllBytes(), StandardCharsets.UTF_8).trim();

        channel.disconnect();
        session.disconnect();

        return output.isEmpty() ? error : output;
    }
}