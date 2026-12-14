package com.agency.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.stream.Collectors;

public final class DB {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3307/translation_agency_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASS = "root";

    private static String env(String k, String d) { String v = System.getenv(k); return (v == null || v.isBlank()) ? d : v; }
    private static String url() { return env("DB_URL", DEFAULT_URL); }
    private static String user() { return env("DB_USER", DEFAULT_USER); }
    private static String pass() { return env("DB_PASS", DEFAULT_PASS); }
    private DB() {}

    public static Connection get() throws SQLException {
        return DriverManager.getConnection(url(), user(), pass());
    }

    public static void init() {
        waitForMysql();
        try (Connection c = get()) {
            runScript(c, resource("schema.sql"));
            if (isEmpty(c, "clients")) {
                runScript(c, resource("seed.sql"));
                System.out.println("[DB] Seed data inserted.");
            }
            System.out.println("[DB] Connected and ready: " + url());
        } catch (Exception e) {
            throw new RuntimeException("DB init failed: " + e.getMessage(), e);
        }
    }

    private static void waitForMysql() {
        for (int i = 1; i <= 20; i++) {
            try (Connection c = get()) { if (c != null) return; }
            catch (SQLException e) {
                System.out.println("[DB] MySQL not ready yet (" + i + "/20): " + e.getMessage());
                try { Thread.sleep(1500); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
            }
        }
        throw new RuntimeException("Could not connect to MySQL. Is the container running?");
    }

    private static boolean isEmpty(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next(); return rs.getInt(1) == 0;
        }
    }

    private static void runScript(Connection c, String sql) throws SQLException {
        for (String raw : sql.split(";")) {
            String stmt = stripLeadingComments(raw);
            if (stmt.isEmpty()) continue;
            try (Statement st = c.createStatement()) { st.execute(stmt); }
            catch (SQLException e) {
                String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
                if (msg.contains("duplicate key name") || msg.contains("already exists")) continue;
                throw e;
            }
        }
    }

    private static String stripLeadingComments(String s) {
        String out = s;
        while (true) {
            String t = out.stripLeading();
            if (t.startsWith("--")) { int nl = t.indexOf('\n'); if (nl < 0) return ""; out = t.substring(nl + 1); }
            else return t.trim();
        }
    }

    private static String resource(String name) {
        try (InputStream in = DB.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) throw new IOException("Resource not found: " + name);
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return br.lines().collect(Collectors.joining("\n"));
            }
        } catch (IOException e) { throw new RuntimeException("Could not read resource " + name, e); }
    }
}
