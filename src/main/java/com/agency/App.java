package com.agency;

import com.agency.db.DB;
import com.agency.web.ApiServer;

public class App {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(env("PORT", "5004"));
        System.out.println("=== Translation Services Agency (JDBC + MySQL) ===");
        DB.init();
        new ApiServer(port).start();
        System.out.println("[APP] Press Ctrl+C to stop.");
        Thread.currentThread().join();
    }
    private static String env(String key, String def) { String v = System.getenv(key); return (v == null || v.isBlank()) ? def : v; }
}
