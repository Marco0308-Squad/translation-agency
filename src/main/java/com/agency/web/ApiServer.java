package com.agency.web;

import com.agency.dao.ClientDao;
import com.agency.dao.JobDao;
import com.agency.dao.TranslatorDao;
import com.agency.model.Client;
import com.agency.model.Job;
import com.agency.model.Translator;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

public class ApiServer {
    private final int port;
    private final ClientDao clientDao = new ClientDao();
    private final TranslatorDao translatorDao = new TranslatorDao();
    private final JobDao jobDao = new JobDao();
    private final Gson gson = new GsonBuilder().serializeNulls().create();
    private static final Set<String> VALID_STATUS = Set.of("PENDING","IN_PROGRESS","COMPLETED","DELIVERED");

    public ApiServer(int port) { this.port = port; }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/stats", this::handleStats);
        server.createContext("/api/clients", this::handleClients);
        server.createContext("/api/translators", this::handleTranslators);
        server.createContext("/api/jobs", this::handleJobs);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("[WEB] Translation Agency running at http://127.0.0.1:" + port);
    }

    private void handleStats(HttpExchange ex) throws IOException {
        try {
            if (!"GET".equals(ex.getRequestMethod())) { send(ex, 405, error("Method not allowed")); return; }
            sendJson(ex, 200, jobDao.stats());
        } catch (Exception e) { sendError(ex, e); }
    }

    private void handleClients(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String[] parts = pathParts(ex);
            if (parts.length == 3 && "GET".equals(method)) { sendJson(ex, 200, clientDao.findAll()); return; }
            if (parts.length == 3 && "POST".equals(method)) {
                JsonObject b = bodyObj(ex);
                String name = str(b, "name");
                if (name.isEmpty()) { send(ex, 400, error("Client name is required")); return; }
                Client c = new Client(); c.name = name; c.company = str(b, "company"); c.email = str(b, "email"); c.phone = str(b, "phone");
                sendJson(ex, 201, clientDao.insert(c)); return;
            }
            if (parts.length == 4 && "DELETE".equals(method)) {
                int id = parseInt(parts[3]);
                boolean ok;
                try { ok = clientDao.delete(id); }
                catch (Exception e) { send(ex, 400, error(e.getMessage())); return; }
                if (!ok) { send(ex, 404, error("Client not found")); return; }
                sendJson(ex, 200, Map.of("ok", true)); return;
            }
            send(ex, 404, error("Not found"));
        } catch (Exception e) { sendError(ex, e); }
    }

    private void handleTranslators(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String[] parts = pathParts(ex);
            if (parts.length == 3 && "GET".equals(method)) { sendJson(ex, 200, translatorDao.findAll()); return; }
            if (parts.length == 3 && "POST".equals(method)) {
                JsonObject b = bodyObj(ex);
                String name = str(b, "name"); String languages = str(b, "languages");
                if (name.isEmpty()) { send(ex, 400, error("Translator name is required")); return; }
                if (languages.isEmpty()) { send(ex, 400, error("Languages are required (e.g. English -> Tamil)")); return; }
                double rate = num(b, "rate_per_word"); if (rate < 0) { send(ex, 400, error("Rate cannot be negative")); return; }
                Translator t = new Translator(); t.name=name; t.languages=languages; t.ratePerWord=rate; t.email=str(b,"email"); t.phone=str(b,"phone");
                sendJson(ex, 201, translatorDao.insert(t)); return;
            }
            if (parts.length == 4 && "DELETE".equals(method)) {
                int id = parseInt(parts[3]);
                boolean ok;
                try { ok = translatorDao.delete(id); }
                catch (Exception e) { send(ex, 400, error(e.getMessage())); return; }
                if (!ok) { send(ex, 404, error("Translator not found")); return; }
                sendJson(ex, 200, Map.of("ok", true)); return;
            }
            send(ex, 404, error("Not found"));
        } catch (Exception e) { sendError(ex, e); }
    }

    private void handleJobs(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String[] parts = pathParts(ex);
            Map<String, String> q = query(ex.getRequestURI());

            if (parts.length == 3 && "GET".equals(method)) {
                String status = q.getOrDefault("status", "").trim().toUpperCase();
                sendJson(ex, 200, jobDao.findAll(status.isEmpty() ? null : status)); return;
            }
            if (parts.length == 3 && "POST".equals(method)) {
                Job j = parseJob(bodyObj(ex));
                sendJson(ex, 201, jobDao.insert(j)); return;
            }
            if (parts.length == 4 && "GET".equals(method)) {
                Job j = jobDao.findById(parseInt(parts[3]));
                if (j == null) { send(ex, 404, error("Job not found")); return; }
                sendJson(ex, 200, j); return;
            }
            if (parts.length == 4 && "PUT".equals(method)) {
                int id = parseInt(parts[3]);
                Job j = parseJob(bodyObj(ex));
                Job updated = jobDao.update(id, j);
                if (updated == null) { send(ex, 404, error("Job not found")); return; }
                sendJson(ex, 200, updated); return;
            }
            if (parts.length == 5 && "status".equals(parts[4]) && "PATCH".equals(method)) {
                int id = parseInt(parts[3]);
                String status = str(bodyObj(ex), "status").toUpperCase();
                if (!VALID_STATUS.contains(status)) { send(ex, 400, error("Invalid status")); return; }
                if (!jobDao.updateStatus(id, status)) { send(ex, 404, error("Job not found")); return; }
                sendJson(ex, 200, jobDao.findById(id)); return;
            }
            if (parts.length == 4 && "DELETE".equals(method)) {
                if (!jobDao.delete(parseInt(parts[3]))) { send(ex, 404, error("Job not found")); return; }
                sendJson(ex, 200, Map.of("ok", true)); return;
            }
            send(ex, 404, error("Not found"));
        } catch (IllegalArgumentException iae) {
            send(ex, 400, error(iae.getMessage()));
        } catch (Exception e) { sendError(ex, e); }
    }

    private Job parseJob(JsonObject b) {
        String title = str(b, "title");
        String source = str(b, "source_lang");
        String target = str(b, "target_lang");
        if (title.isEmpty()) throw new IllegalArgumentException("Job title is required");
        if (source.isEmpty() || target.isEmpty()) throw new IllegalArgumentException("Source and target languages are required");
        int clientId = (int) num(b, "client_id");
        if (clientId <= 0) throw new IllegalArgumentException("Client is required");
        Integer translatorId = null;
        if (b.has("translator_id") && !b.get("translator_id").isJsonNull() && !str(b, "translator_id").isEmpty()) {
            int tid = (int) num(b, "translator_id"); if (tid > 0) translatorId = tid;
        }
        int wordCount = (int) num(b, "word_count"); if (wordCount < 0) throw new IllegalArgumentException("Word count cannot be negative");
        double rate = num(b, "rate_per_word"); if (rate < 0) throw new IllegalArgumentException("Rate cannot be negative");
        String status = str(b, "status").toUpperCase(); if (status.isEmpty()) status = "PENDING";
        if (!VALID_STATUS.contains(status)) throw new IllegalArgumentException("Invalid status");
        String due = str(b, "due_date"); if (due.isEmpty()) due = null;
        String notes = str(b, "notes");
        Job j = new Job();
        j.clientId = clientId; j.translatorId = translatorId; j.title = title; j.sourceLang = source; j.targetLang = target;
        j.wordCount = wordCount; j.ratePerWord = rate; j.amount = Math.round(wordCount * rate * 100.0) / 100.0;
        j.status = status; j.dueDate = due; j.notes = notes;
        return j;
    }

    /* static */
    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path == null || path.equals("/")) path = "/index.html";
        if (path.contains("..")) { send(ex, 400, "bad path"); return; }
        String resource = "static" + path;
        try (InputStream in = ApiServer.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) { send(ex, 404, "Not found: " + path); return; }
            byte[] bytes = in.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", contentType(path));
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        }
    }

    /* helpers */
    private static String[] pathParts(HttpExchange ex) { return ex.getRequestURI().getPath().replaceAll("/+$", "").split("/"); }
    private static Map<String, String> query(URI uri) {
        Map<String, String> map = new HashMap<>(); String q = uri.getRawQuery(); if (q == null || q.isEmpty()) return map;
        for (String pair : q.split("&")) { int i = pair.indexOf('='); String k = i>=0?decode(pair.substring(0,i)):decode(pair); String v=i>=0?decode(pair.substring(i+1)):""; map.put(k,v); }
        return map;
    }
    private static String decode(String s) { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
    private static String body(HttpExchange ex) throws IOException { try (InputStream in = ex.getRequestBody()) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); } }
    private JsonObject bodyObj(HttpExchange ex) throws IOException { String b = body(ex); return (b == null || b.isBlank()) ? new JsonObject() : gson.fromJson(b, JsonObject.class); }
    private static String str(JsonObject o, String key) { if (o==null||!o.has(key)||o.get(key).isJsonNull()) return ""; try { return o.get(key).getAsString().trim(); } catch (Exception e) { return String.valueOf(o.get(key)).trim(); } }
    private static double num(JsonObject o, String key) { if (o==null||!o.has(key)||o.get(key).isJsonNull()) return 0; try { return o.get(key).getAsDouble(); } catch (Exception e) { return 0; } }
    private static int parseInt(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return -1; } }

    private void sendJson(HttpExchange ex, int status, Object data) throws IOException { byte[] bytes = gson.toJson(data).getBytes(StandardCharsets.UTF_8); ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8"); sendBytes(ex, status, bytes); }
    private void send(HttpExchange ex, int status, String text) throws IOException { sendBytes(ex, status, text.getBytes(StandardCharsets.UTF_8)); }
    private void sendBytes(HttpExchange ex, int status, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,PUT,PATCH,DELETE,OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equals(ex.getRequestMethod())) { ex.sendResponseHeaders(204, -1); ex.close(); return; }
        ex.sendResponseHeaders(status, bytes.length); try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }
    private void sendError(HttpExchange ex, Exception e) throws IOException { e.printStackTrace(); String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); send(ex, 500, error(msg)); }
    private static String error(String msg) { return "{\"error\":" + quote(msg) + "}"; }
    private static String quote(String s) { if (s == null) return "null"; return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\""; }
    private static String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8"; if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8"; if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".svg")) return "image/svg+xml"; if (path.endsWith(".json")) return "application/json; charset=utf-8"; return "application/octet-stream";
    }
}
