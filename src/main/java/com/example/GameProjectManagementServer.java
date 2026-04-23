package com.example;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class GameProjectManagementServer {
    private static final int PORT = 8080;
    private static final Map<Integer, GameProject> PROJECTS = new ConcurrentHashMap<>();
    private static final AtomicInteger ID_GENERATOR = new AtomicInteger(1000);

    public static void main(String[] args) throws IOException {
        seedData();

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/projects", new ProjectApiHandler());
        server.createContext("/", new StaticFileHandler());
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println("Game Project Management System started at http://localhost:" + PORT);
    }

    private static void seedData() {
        save(new GameProject(nextId(), "星海远征", "RPG", "开发中", "PC / Steam", "2026-09-15", "战斗系统和地图脚本并行推进"));
        save(new GameProject(nextId(), "像素农场物语", "模拟经营", "测试中", "Switch / PC", "2026-06-30", "当前重点是数值平衡和新手流程"));
        save(new GameProject(nextId(), "都市竞速计划", "竞速", "立项中", "Mobile", "2026-12-20", "等待美术风格确定后进入原型阶段"));
    }

    private static int nextId() {
        return ID_GENERATOR.incrementAndGet();
    }

    private static void save(GameProject project) {
        PROJECTS.put(project.id(), project);
    }

    private record GameProject(
            int id,
            String name,
            String type,
            String status,
            String platform,
            String releaseDate,
            String description
    ) {
    }

    private static final class ProjectApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            String suffix = path.length() > "/api/projects".length() ? path.substring("/api/projects".length()) : "";

            try {
                if (suffix.isEmpty() || "/".equals(suffix)) {
                    handleCollection(exchange, method);
                    return;
                }

                int id = Integer.parseInt(suffix.replace("/", ""));
                handleItem(exchange, method, id);
            } catch (NumberFormatException ex) {
                sendJson(exchange, 400, "{\"message\":\"无效的项目ID\"}");
            } catch (IllegalArgumentException ex) {
                sendJson(exchange, 400, "{\"message\":\"" + escapeJson(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                sendJson(exchange, 500, "{\"message\":\"服务器内部错误\"}");
            }
        }

        private void handleCollection(HttpExchange exchange, String method) throws IOException {
            if ("GET".equalsIgnoreCase(method)) {
                List<GameProject> projects = new ArrayList<>(PROJECTS.values());
                projects.sort(Comparator.comparingInt(GameProject::id));
                sendJson(exchange, 200, toJsonArray(projects));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                GameProject project = new GameProject(
                        nextId(),
                        required(body, "name"),
                        required(body, "type"),
                        required(body, "status"),
                        required(body, "platform"),
                        defaultIfBlank(body.get("releaseDate"), LocalDate.now().plusMonths(3).toString()),
                        defaultIfBlank(body.get("description"), "暂无说明")
                );
                save(project);
                sendJson(exchange, 201, toJson(project));
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }

        private void handleItem(HttpExchange exchange, String method, int id) throws IOException {
            GameProject existing = PROJECTS.get(id);
            if (existing == null) {
                sendJson(exchange, 404, "{\"message\":\"项目不存在\"}");
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                GameProject updated = new GameProject(
                        id,
                        required(body, "name"),
                        required(body, "type"),
                        required(body, "status"),
                        required(body, "platform"),
                        defaultIfBlank(body.get("releaseDate"), existing.releaseDate()),
                        defaultIfBlank(body.get("description"), existing.description())
                );
                save(updated);
                sendJson(exchange, 200, toJson(updated));
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                PROJECTS.remove(id);
                sendJson(exchange, 200, "{\"message\":\"删除成功\"}");
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }
    }

    private static final class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String requestPath = exchange.getRequestURI().getPath();
            String resourcePath = requestPath.equals("/") ? "/static/index.html" : "/static" + requestPath;

            try (InputStream inputStream = GameProjectManagementServer.class.getResourceAsStream(resourcePath)) {
                if (inputStream == null) {
                    byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(404, notFound.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(notFound);
                    }
                    return;
                }

                byte[] bytes = inputStream.readAllBytes();
                Headers headers = exchange.getResponseHeaders();
                headers.set("Content-Type", guessContentType(resourcePath));
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
        }
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void addCorsHeaders(HttpExchange exchange) {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");
        headers.set("Content-Type", "application/json; charset=UTF-8");
    }

    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String guessContentType(String resourcePath) {
        if (resourcePath.endsWith(".css")) {
            return "text/css; charset=UTF-8";
        }
        if (resourcePath.endsWith(".js")) {
            return "application/javascript; charset=UTF-8";
        }
        String guessed = URLConnection.guessContentTypeFromName(resourcePath);
        return guessed != null ? guessed : "text/plain; charset=UTF-8";
    }

    private static String required(Map<String, String> data, String key) {
        String value = data.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("字段 " + key + " 不能为空");
        }
        return value.trim();
    }

    private static String defaultIfBlank(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private static Map<String, String> parseSimpleJson(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        String content = json == null ? "" : json.trim();
        if (content.isEmpty() || "{}".equals(content)) {
            return result;
        }
        if (content.startsWith("{")) {
            content = content.substring(1);
        }
        if (content.endsWith("}")) {
            content = content.substring(0, content.length() - 1);
        }
        if (content.isBlank()) {
            return result;
        }

        List<String> pairs = splitJsonPairs(content);
        for (String pair : pairs) {
            String[] parts = pair.split(":", 2);
            if (parts.length != 2) {
                continue;
            }
            String key = unquote(parts[0].trim());
            String value = unquote(parts[1].trim());
            result.put(key, value);
        }
        return result;
    }

    private static List<String> splitJsonPairs(String content) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '"' && (i == 0 || content.charAt(i - 1) != '\\')) {
                inQuotes = !inQuotes;
            }
            if (c == ',' && !inQuotes) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (!current.isEmpty()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private static String unquote(String value) {
        String text = value;
        if (text.startsWith("\"") && text.endsWith("\"") && text.length() >= 2) {
            text = text.substring(1, text.length() - 1);
        }
        return text
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\\\", "\\");
    }

    private static String toJsonArray(List<GameProject> projects) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < projects.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(toJson(projects.get(i)));
        }
        return builder.append(']').toString();
    }

    private static String toJson(GameProject project) {
        return "{"
                + "\"id\":" + project.id() + ","
                + "\"name\":\"" + escapeJson(project.name()) + "\","
                + "\"type\":\"" + escapeJson(project.type()) + "\","
                + "\"status\":\"" + escapeJson(project.status()) + "\","
                + "\"platform\":\"" + escapeJson(project.platform()) + "\","
                + "\"releaseDate\":\"" + escapeJson(project.releaseDate()) + "\","
                + "\"description\":\"" + escapeJson(project.description()) + "\""
                + "}";
    }

    private static String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }
}
