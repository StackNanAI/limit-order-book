package com.example;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

public class EventLogger implements Runnable {

    private final BlockingQueue<OrderEvent> queue = new LinkedBlockingQueue<>();
    private volatile boolean running = true;
    private final String filePath;

    public EventLogger(String filePath) {
        this.filePath = filePath;
    }

    // Called by the matching thread - fast, non-blocking in practice
    public void log(OrderEvent event) {
        queue.offer(event); // offer() never blocks, unlike put()
    }

    // Called once, in its own dedicated thread
    @Override
    public void run() {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath, true))) {
            while (running || !queue.isEmpty()) {
                OrderEvent event = queue.poll(); // non-blocking check
                if (event != null) {
                    writer.println(event);
                    writer.flush();
                } else {
                    try {
                        Thread.sleep(10); // avoid busy-waiting when queue is empty
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("EventLogger failed to write: " + e.getMessage());
        }
    }

    public void shutdown() {
        running = false;
    }
}