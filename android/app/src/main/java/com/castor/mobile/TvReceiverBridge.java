package com.castor.mobile;

import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local control endpoint consumed by the Castor TV receiver apps. */
public final class TvReceiverBridge {
    private static final int DISCOVERY_PORT = 43821;
    private static final String DISCOVERY_SERVICE = "castor-tv-receiver";
    public interface Listener { void onState(String state, long positionMs, long durationMs); }
    public static final class ConnectionInfo {
        public final String address;
        public final String pin;
        ConnectionInfo(String address, String pin) { this.address = address; this.pin = pin; }
    }

    private final SecureRandom random = new SecureRandom();

    private static final class AuthFailures {
        int failures;
        long blockedUntilMs;
    }
    private final java.util.concurrent.ConcurrentHashMap<String, AuthFailures> authFailures =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final ExecutorService clients = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "castor-tv-receiver-http"); t.setDaemon(true); return t;
    });
    private volatile ServerSocket server;
    private volatile Listener listener;
    private volatile String host = "", pin = "", sessionId = "", title = "", mediaType = "", mediaUrl = "";
    private volatile String playbackState = "IDLE", command = "";
    private volatile long positionMs, durationMs, commandSeq, commandPositionMs;
    private volatile boolean active;

    public void setListener(Listener value) { listener = value; }

    public synchronized ConnectionInfo startSession(String lanHost, String streamUrl,
            String mediaTitle, String type, long startPositionMs) throws IOException {
        if (server == null || server.isClosed()) {
            ServerSocket socket;
            try {
                socket = new ServerSocket(DISCOVERY_PORT, 64);
            } catch (IOException bindError) {
                throw new IOException("Não foi possível abrir a porta de descoberta do Castor ("
                        + DISCOVERY_PORT + "). Feche outro app que possa estar usando essa porta e tente novamente.", bindError);
            }
            server = socket;
            Thread accept = new Thread(() -> acceptLoop(socket), "castor-tv-receiver");
            accept.setDaemon(true); accept.start();
        }
        host = lanHost == null ? "" : lanHost;
        pin = String.format(java.util.Locale.ROOT, "%04d", random.nextInt(10_000));
        sessionId = UUID.randomUUID().toString();
        title = mediaTitle == null || mediaTitle.isEmpty() ? "Castor" : mediaTitle;
        mediaType = type == null ? "" : type;
        mediaUrl = streamUrl == null ? "" : streamUrl;
        playbackState = "CONNECTING";
        positionMs = Math.max(0L, startPositionMs);
        durationMs = 0L;
        commandSeq++;
        command = "load";
        commandPositionMs = positionMs;
        active = true;
        return new ConnectionInfo("http://" + host + ":" + server.getLocalPort(), pin);
    }

    public synchronized void publishCommand(String action, long position) {
        if (sessionId.isEmpty()) return;
        commandSeq++;
        command = action == null ? "" : action;
        commandPositionMs = Math.max(0L, position);
        if ("pause".equals(command)) playbackState = "PAUSED";
        else if ("play".equals(command)) playbackState = "PLAYING";
        else if ("stop".equals(command)) { playbackState = "STOPPED"; active = false; }
    }

    public synchronized void endSession() {
        publishCommand("stop", 0L);
        active = false;
        playbackState = "STOPPED";
    }

    public boolean isRunning() { ServerSocket s = server; return s != null && !s.isClosed(); }
    public boolean isActive() { return active; }
    public synchronized void stopServer() {
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        server = null; active = false;
    }

    private void acceptLoop(ServerSocket socket) {
        while (!socket.isClosed()) {
            try { Socket client = socket.accept(); clients.execute(() -> handle(client)); }
            catch (IOException e) { return; }
        }
    }

    private void handle(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(5000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            String request = readLine(in);
            if (request == null || request.isEmpty()) return;
            String[] parts = request.split(" ");
            if (parts.length < 2) { respond(out, 400, "Bad Request", "{}"); return; }
            String method = parts[0].toUpperCase(java.util.Locale.ROOT);
            String target = parts[1];
            int contentLength = 0;
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0 && "content-length".equalsIgnoreCase(line.substring(0, colon).trim())) {
                    try { contentLength = Math.max(0, Math.min(8192, Integer.parseInt(line.substring(colon + 1).trim()))); }
                    catch (NumberFormatException ignored) { contentLength = 0; }
                }
            }
            if ("OPTIONS".equals(method)) { respond(out, 204, "No Content", ""); return; }
            int queryAt = target.indexOf('?');
            String path = queryAt < 0 ? target : target.substring(0, queryAt);
            String query = queryAt < 0 ? "" : target.substring(queryAt + 1);
            // Discovery reveals only the Castor service marker and fixed port; no PIN, media URL or session data.
            if ("GET".equals(method) && "/discover".equals(path)) {
                if (!active) {
                                        respond(out, 503, "Service Unavailable", "{\"error\":\"Nenhuma sessão Castor ativa\"}");
                } else {
                    respond(out, 200, "OK", buildDiscovery().toString());
                }
                return;
            }
            String remoteAddress = s.getInetAddress() == null ? "unknown" : s.getInetAddress().getHostAddress();
            AuthFailures failures = authFailures.computeIfAbsent(remoteAddress, key -> new AuthFailures());
            synchronized (failures) {
                long now = System.currentTimeMillis();
                if (now < failures.blockedUntilMs) {
                    respond(out, 429, "Too Many Requests", "{\"error\":\"Muitas tentativas. Aguarde um minuto.\"}");
                    return;
                }
                if (!constantTimeEquals(pin, queryValue(query, "pin"))) {
                    failures.failures++;
                    if (failures.failures >= 6) {
                        failures.failures = 0;
                        failures.blockedUntilMs = now + 60_000L;
                    }
                    respond(out, 403, "Forbidden", "{\"error\":\"PIN inválido\"}");
                    return;
                }
                failures.failures = 0;
                failures.blockedUntilMs = 0L;
            }
            if ("GET".equals(method) && "/session".equals(path)) {
                respond(out, 200, "OK", buildSession().toString()); return;
            }
            if ("POST".equals(method) && "/state".equals(path)) {
                if (contentLength > 0) {
                    byte[] body = readBytes(in, contentLength);
                    JSONObject json = new JSONObject(new String(body, StandardCharsets.UTF_8));
                    String incoming = json.optString("state", "UNKNOWN");
                    long pos = Math.max(0L, json.optLong("positionMs", 0L));
                    long dur = Math.max(0L, json.optLong("durationMs", 0L));
                    positionMs = pos; durationMs = dur; playbackState = incoming;
                    Listener callback = listener;
                    if (callback != null) callback.onState(incoming, pos, dur);
                }
                respond(out, 200, "OK", "{\"ok\":true}"); return;
            }
            respond(out, 404, "Not Found", "{\"error\":\"not found\"}");
        } catch (Exception ignored) { }
    }

    private synchronized JSONObject buildDiscovery() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("service", DISCOVERY_SERVICE);
        json.put("version", 1);
        json.put("name", "Castor para Android");
        json.put("port", DISCOVERY_PORT);
        json.put("active", active);
        return json;
    }

    private synchronized JSONObject buildSession() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("active", active); json.put("sessionId", sessionId);
        json.put("title", title); json.put("type", mediaType); json.put("url", mediaUrl);
        json.put("state", playbackState); json.put("positionMs", positionMs); json.put("durationMs", durationMs);
        json.put("commandSeq", commandSeq); json.put("command", command);
        json.put("commandPositionMs", commandPositionMs);
        return json;
    }

    private static void respond(OutputStream out, int code, String reason, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Cache-Control: no-store, no-cache, must-revalidate\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n"
                + "Access-Control-Allow-Headers: Content-Type\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        if (bytes.length > 0) out.write(bytes);
        out.flush();
    }

    private static String queryValue(String query, String key) {
        for (String item : query.split("&")) {
            int equals = item.indexOf('=');
            String k = equals < 0 ? item : item.substring(0, equals);
            if (key.equals(k)) {
                try { return URLDecoder.decode(equals < 0 ? "" : item.substring(equals + 1), "UTF-8"); }
                catch (Exception ignored) { return ""; }
            }
        }
        return "";
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null || expected.isEmpty()) return false;
        return java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int previous = -1, value;
        while ((value = in.read()) != -1) {
            if (previous == '\r' && value == '\n') break;
            if (previous != -1) out.write(previous);
            previous = value;
            if (out.size() > 8192) throw new IOException("HTTP header too large");
        }
        if (value == -1 && out.size() == 0 && previous == -1) return null;
        if (previous != -1 && previous != '\r') out.write(previous);
        return out.toString(StandardCharsets.UTF_8.name());
    }

    private static byte[] readBytes(InputStream in, int length) throws IOException {
        byte[] data = new byte[length];
        int offset = 0;
        while (offset < length) {
            int count = in.read(data, offset, length - offset);
            if (count < 0) throw new IOException("Unexpected end of request body");
            offset += count;
        }
        return data;
    }
}