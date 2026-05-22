package com.example.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.client.CanalConnectors;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Canal 客户端后台消费线程。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "canal", name = "enabled", havingValue = "true")
@org.springframework.context.annotation.Profile("!test")
public class CanalClientRunner {
    private final CanalProperties canalProperties;
    private final List<CanalBinlogRelay> relays;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "canal-client-runner");
        thread.setDaemon(true);
        return thread;
    });

    public CanalClientRunner(CanalProperties canalProperties, List<CanalBinlogRelay> relays) {
        this.canalProperties = canalProperties;
        this.relays = relays;
    }

    @PostConstruct
    public void start() {
        if (canalProperties.isEnabled()) {
            running.set(true);
            executor.submit(this::runLoop);
        }
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        executor.shutdownNow();
    }

    private void runLoop() {
        while (running.get()) {
            CanalConnector connector = null;
            try {
                connector = CanalConnectors.newSingleConnector(
                        new InetSocketAddress(canalProperties.getHost(), canalProperties.getPort()),
                        canalProperties.getDestination(),
                        canalProperties.getUsername(),
                        canalProperties.getPassword());
                connector.connect();
                connector.subscribe(canalProperties.getFilter());
                connector.rollback();

                while (running.get()) {
                    Message message = connector.getWithoutAck(canalProperties.getBatchSize());
                    long batchId = message.getId();
                    if (batchId == -1 || message.getEntries().isEmpty()) {
                        sleepQuietly(canalProperties.getIdleSleepMs());
                        continue;
                    }
                    for (CanalEntry.Entry entry : message.getEntries()) {
                        for (CanalBinlogRelay relay : relays) {
                            relay.process(entry);
                        }
                    }
                    connector.ack(batchId);
                }
            } catch (Exception e) {
                log.error("Canal 客户端消费异常，准备重连", e);
                sleepQuietly(canalProperties.getReconnectSleepMs());
            } finally {
                if (connector != null) {
                    try {
                        connector.disconnect();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(Math.max(100L, millis));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
