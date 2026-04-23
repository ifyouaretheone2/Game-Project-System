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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class GameProjectManagementServer {
    private static final int PORT = 8080;
    private static final Map<Integer, GameProject> PROJECTS = new ConcurrentHashMap<>();
    private static final Map<Integer, User> USERS = new ConcurrentHashMap<>();
    private static final Map<Integer, Task> TASKS = new ConcurrentHashMap<>();
    private static final Map<Integer, Milestone> MILESTONES = new ConcurrentHashMap<>();
    private static final Map<String, Session> SESSIONS = new ConcurrentHashMap<>();
    
    private static final AtomicInteger PROJECT_ID_GENERATOR = new AtomicInteger(1000);
    private static final AtomicInteger USER_ID_GENERATOR = new AtomicInteger(2000);
    private static final AtomicInteger TASK_ID_GENERATOR = new AtomicInteger(3000);
    private static final AtomicInteger MILESTONE_ID_GENERATOR = new AtomicInteger(4000);

    public enum Role {
        PLANNER("策划"),
        PROGRAMMER("程序"),
        TESTER("测试"),
        ADMIN("管理员");
        
        private final String displayName;
        
        Role(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }

    public enum TaskCategory {
        REQUIREMENT("需求"),
        DEVELOPMENT("开发"),
        TESTING("测试"),
        RELEASE("发行");
        
        private final String displayName;
        
        TaskCategory(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }

    public enum TaskStatus {
        TODO("待办"),
        IN_PROGRESS("进行中"),
        DONE("已完成");
        
        private final String displayName;
        
        TaskStatus(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }

    public enum Priority {
        LOW("低"),
        MEDIUM("中"),
        HIGH("高"),
        URGENT("紧急");
        
        private final String displayName;
        
        Priority(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }

    private record Session(
            String token,
            int userId,
            LocalDateTime createdAt
    ) {}

    private record User(
            int id,
            String username,
            String password,
            String name,
            Role role,
            String email
    ) {}

    private record GameProject(
            int id,
            String name,
            String type,
            String status,
            String platform,
            String releaseDate,
            String description,
            LocalDateTime createdAt
    ) {}

    private record Task(
            int id,
            int projectId,
            String title,
            String description,
            TaskCategory category,
            Integer assigneeId,
            String deadline,
            Priority priority,
            TaskStatus status,
            LocalDateTime createdAt,
            LocalDateTime completedAt
    ) {}

    private record Milestone(
            int id,
            int projectId,
            String name,
            String date,
            String description,
            boolean completed
    ) {}

    public static void main(String[] args) throws IOException {
        seedData();

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/auth", new AuthApiHandler());
        server.createContext("/api/users", new UserApiHandler());
        server.createContext("/api/projects", new ProjectApiHandler());
        server.createContext("/api/tasks", new TaskApiHandler());
        server.createContext("/api/milestones", new MilestoneApiHandler());
        server.createContext("/", new StaticFileHandler());
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println("Game Project Management System started at http://localhost:" + PORT);
        System.out.println("Default admin: admin / 123456");
        System.out.println("Default users: planner/123456, programmer/123456, tester/123456");
    }

    private static void seedData() {
        User admin = new User(nextUserId(), "admin", "123456", "系统管理员", Role.ADMIN, "admin@example.com");
        User planner = new User(nextUserId(), "planner", "123456", "张策划", Role.PLANNER, "planner@example.com");
        User programmer = new User(nextUserId(), "programmer", "123456", "李程序", Role.PROGRAMMER, "programmer@example.com");
        User tester = new User(nextUserId(), "tester", "123456", "王测试", Role.TESTER, "tester@example.com");
        
        saveUser(admin);
        saveUser(planner);
        saveUser(programmer);
        saveUser(tester);

        LocalDateTime now = LocalDateTime.now();
        saveProject(new GameProject(nextProjectId(), "星海远征", "RPG", "开发中", "PC / Steam", "2026-09-15", "战斗系统和地图脚本并行推进", now));
        saveProject(new GameProject(nextProjectId(), "像素农场物语", "模拟经营", "测试中", "Switch / PC", "2026-06-30", "当前重点是数值平衡和新手流程", now));
        saveProject(new GameProject(nextProjectId(), "都市竞速计划", "竞速", "立项中", "Mobile", "2026-12-20", "等待美术风格确定后进入原型阶段", now));

        List<Integer> projectIds = new ArrayList<>(PROJECTS.keySet());
        if (projectIds.size() >= 1) {
            int projectId = projectIds.get(0);
            saveTask(new Task(nextTaskId(), projectId, "设计战斗系统", "设计完整的战斗系统，包括技能、装备、敌人AI", TaskCategory.REQUIREMENT, planner.id(), "2026-05-15", Priority.HIGH, TaskStatus.IN_PROGRESS, now, null));
            saveTask(new Task(nextTaskId(), projectId, "实现角色移动", "实现玩家角色在地图上的移动和碰撞检测", TaskCategory.DEVELOPMENT, programmer.id(), "2026-05-20", Priority.HIGH, TaskStatus.TODO, now, null));
            saveTask(new Task(nextTaskId(), projectId, "测试战斗系统", "编写战斗系统的单元测试和集成测试", TaskCategory.TESTING, tester.id(), "2026-05-30", Priority.MEDIUM, TaskStatus.TODO, now, null));
            saveTask(new Task(nextTaskId(), projectId, "准备Steam商店页面", "准备Steam商店页面的素材和描述", TaskCategory.RELEASE, null, "2026-08-01", Priority.LOW, TaskStatus.TODO, now, null));
            
            saveMilestone(new Milestone(nextMilestoneId(), projectId, "Alpha版本", "2026-06-01", "完成核心玩法，可进行内部测试", false));
            saveMilestone(new Milestone(nextMilestoneId(), projectId, "Beta版本", "2026-08-01", "完成所有功能，可进行外部测试", false));
            saveMilestone(new Milestone(nextMilestoneId(), projectId, "正式上线", "2026-09-15", "游戏正式在Steam上线", false));
        }
    }

    private static int nextProjectId() {
        return PROJECT_ID_GENERATOR.incrementAndGet();
    }

    private static int nextUserId() {
        return USER_ID_GENERATOR.incrementAndGet();
    }

    private static int nextTaskId() {
        return TASK_ID_GENERATOR.incrementAndGet();
    }

    private static int nextMilestoneId() {
        return MILESTONE_ID_GENERATOR.incrementAndGet();
    }

    private static void saveProject(GameProject project) {
        PROJECTS.put(project.id(), project);
    }

    private static void saveUser(User user) {
        USERS.put(user.id(), user);
    }

    private static void saveTask(Task task) {
        TASKS.put(task.id(), task);
    }

    private static void saveMilestone(Milestone milestone) {
        MILESTONES.put(milestone.id(), milestone);
    }

    private static Session createSession(int userId) {
        String token = UUID.randomUUID().toString();
        Session session = new Session(token, userId, LocalDateTime.now());
        SESSIONS.put(token, session);
        return session;
    }

    private static User getCurrentUser(HttpExchange exchange) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authHeader.substring(7);
        Session session = SESSIONS.get(token);
        if (session == null) {
            return null;
        }
        return USERS.get(session.userId());
    }

    private static boolean hasPermission(User user, Role... requiredRoles) {
        if (user == null) {
            return false;
        }
        if (user.role() == Role.ADMIN) {
            return true;
        }
        for (Role role : requiredRoles) {
            if (user.role() == role) {
                return true;
            }
        }
        return false;
    }

    static final class AuthApiHandler implements HttpHandler {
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
            String suffix = path.length() > "/api/auth".length() ? path.substring("/api/auth".length()) : "";

            try {
                if ("/login".equals(suffix)) {
                    handleLogin(exchange, method);
                    return;
                }
                if ("/logout".equals(suffix)) {
                    handleLogout(exchange, method);
                    return;
                }
                if ("/me".equals(suffix)) {
                    handleMe(exchange, method);
                    return;
                }

                sendJson(exchange, 404, "{\"message\":\"接口不存在\"}");
            } catch (IllegalArgumentException ex) {
                sendJson(exchange, 400, "{\"message\":\"" + escapeJson(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                ex.printStackTrace();
                sendJson(exchange, 500, "{\"message\":\"服务器内部错误\"}");
            }
        }

        private void handleLogin(HttpExchange exchange, String method) throws IOException {
            if (!"POST".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            Map<String, String> body = parseSimpleJson(readBody(exchange));
            String username = required(body, "username");
            String password = required(body, "password");

            User user = USERS.values().stream()
                    .filter(u -> u.username().equals(username) && u.password().equals(password))
                    .findFirst()
                    .orElse(null);

            if (user == null) {
                sendJson(exchange, 401, "{\"message\":\"用户名或密码错误\"}");
                return;
            }

            Session session = createSession(user.id());
            String response = "{"
                    + "\"token\":\"" + session.token() + "\","
                    + "\"user\":" + toJson(user)
                    + "}";
            sendJson(exchange, 200, response);
        }

        private void handleLogout(HttpExchange exchange, String method) throws IOException {
            if (!"POST".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            User user = getCurrentUser(exchange);
            if (user != null) {
                SESSIONS.entrySet().removeIf(e -> e.getValue().userId() == user.id());
            }

            sendJson(exchange, 200, "{\"message\":\"登出成功\"}");
        }

        private void handleMe(HttpExchange exchange, String method) throws IOException {
            if (!"GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            User user = getCurrentUser(exchange);
            if (user == null) {
                sendJson(exchange, 401, "{\"message\":\"未登录或会话已过期\"}");
                return;
            }

            sendJson(exchange, 200, toJson(user));
        }
    }

    static final class UserApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            User currentUser = getCurrentUser(exchange);
            if (currentUser == null) {
                sendJson(exchange, 401, "{\"message\":\"未登录或会话已过期\"}");
                return;
            }

            if (!hasPermission(currentUser, Role.ADMIN)) {
                sendJson(exchange, 403, "{\"message\":\"无权限执行此操作\"}");
                return;
            }

            String method = exchange.getRequestMethod();
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            String suffix = path.length() > "/api/users".length() ? path.substring("/api/users".length()) : "";

            try {
                if (suffix.isEmpty() || "/".equals(suffix)) {
                    handleCollection(exchange, method);
                    return;
                }

                int id = Integer.parseInt(suffix.replace("/", ""));
                handleItem(exchange, method, id);
            } catch (NumberFormatException ex) {
                sendJson(exchange, 400, "{\"message\":\"无效的用户ID\"}");
            } catch (IllegalArgumentException ex) {
                sendJson(exchange, 400, "{\"message\":\"" + escapeJson(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                sendJson(exchange, 500, "{\"message\":\"服务器内部错误\"}");
            }
        }

        private void handleCollection(HttpExchange exchange, String method) throws IOException {
            if ("GET".equalsIgnoreCase(method)) {
                List<User> users = new ArrayList<>(USERS.values());
                users.sort(Comparator.comparingInt(User::id));
                sendJson(exchange, 200, toJsonArray(users));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                String roleStr = required(body, "role");
                Role role = Role.valueOf(roleStr.toUpperCase());
                
                User user = new User(
                        nextUserId(),
                        required(body, "username"),
                        defaultIfBlank(body.get("password"), "123456"),
                        required(body, "name"),
                        role,
                        defaultIfBlank(body.get("email"), "")
                );
                saveUser(user);
                sendJson(exchange, 201, toJson(user));
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }

        private void handleItem(HttpExchange exchange, String method, int id) throws IOException {
            User existing = USERS.get(id);
            if (existing == null) {
                sendJson(exchange, 404, "{\"message\":\"用户不存在\"}");
                return;
            }

            if ("GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 200, toJson(existing));
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                String roleStr = defaultIfBlank(body.get("role"), existing.role().name());
                Role role = Role.valueOf(roleStr.toUpperCase());
                
                User updated = new User(
                        id,
                        required(body, "username"),
                        defaultIfBlank(body.get("password"), existing.password()),
                        required(body, "name"),
                        role,
                        defaultIfBlank(body.get("email"), existing.email())
                );
                saveUser(updated);
                sendJson(exchange, 200, toJson(updated));
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                if (existing.role() == Role.ADMIN && USERS.values().stream().filter(u -> u.role() == Role.ADMIN).count() <= 1) {
                    sendJson(exchange, 400, "{\"message\":\"不能删除最后一个管理员\"}");
                    return;
                }
                USERS.remove(id);
                SESSIONS.entrySet().removeIf(e -> e.getValue().userId() == id);
                sendJson(exchange, 200, "{\"message\":\"删除成功\"}");
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }
    }

    static final class ProjectApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            User currentUser = getCurrentUser(exchange);
            if (currentUser == null) {
                sendJson(exchange, 401, "{\"message\":\"未登录或会话已过期\"}");
                return;
            }

            String method = exchange.getRequestMethod();
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            String suffix = path.length() > "/api/projects".length() ? path.substring("/api/projects".length()) : "";

            try {
                if (suffix.isEmpty() || "/".equals(suffix)) {
                    handleCollection(exchange, method, currentUser);
                    return;
                }

                if (suffix.contains("/tasks")) {
                    int projectId = Integer.parseInt(suffix.substring(1, suffix.indexOf("/tasks")));
                    handleProjectTasks(exchange, method, projectId, currentUser);
                    return;
                }

                if (suffix.contains("/milestones")) {
                    int projectId = Integer.parseInt(suffix.substring(1, suffix.indexOf("/milestones")));
                    handleProjectMilestones(exchange, method, projectId, currentUser);
                    return;
                }

                if (suffix.contains("/kanban")) {
                    int projectId = Integer.parseInt(suffix.substring(1, suffix.indexOf("/kanban")));
                    handleProjectKanban(exchange, method, projectId, currentUser);
                    return;
                }

                if (suffix.contains("/burndown")) {
                    int projectId = Integer.parseInt(suffix.substring(1, suffix.indexOf("/burndown")));
                    handleProjectBurndown(exchange, method, projectId, currentUser);
                    return;
                }

                int id = Integer.parseInt(suffix.replace("/", ""));
                handleItem(exchange, method, id, currentUser);
            } catch (NumberFormatException ex) {
                sendJson(exchange, 400, "{\"message\":\"无效的项目ID\"}");
            } catch (IllegalArgumentException ex) {
                sendJson(exchange, 400, "{\"message\":\"" + escapeJson(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                ex.printStackTrace();
                sendJson(exchange, 500, "{\"message\":\"服务器内部错误\"}");
            }
        }

        private void handleCollection(HttpExchange exchange, String method, User currentUser) throws IOException {
            if ("GET".equalsIgnoreCase(method)) {
                List<GameProject> projects = new ArrayList<>(PROJECTS.values());
                projects.sort(Comparator.comparingInt(GameProject::id));
                sendJson(exchange, 200, toJsonArray(projects));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限创建项目\"}");
                    return;
                }

                Map<String, String> body = parseSimpleJson(readBody(exchange));
                GameProject project = new GameProject(
                        nextProjectId(),
                        required(body, "name"),
                        required(body, "type"),
                        required(body, "status"),
                        required(body, "platform"),
                        defaultIfBlank(body.get("releaseDate"), LocalDate.now().plusMonths(3).toString()),
                        defaultIfBlank(body.get("description"), "暂无说明"),
                        LocalDateTime.now()
                );
                saveProject(project);
                sendJson(exchange, 201, toJson(project));
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }

        private void handleItem(HttpExchange exchange, String method, int id, User currentUser) throws IOException {
            GameProject existing = PROJECTS.get(id);
            if (existing == null) {
                sendJson(exchange, 404, "{\"message\":\"项目不存在\"}");
                return;
            }

            if ("GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 200, toJson(existing));
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限编辑项目\"}");
                    return;
                }

                Map<String, String> body = parseSimpleJson(readBody(exchange));
                GameProject updated = new GameProject(
                        id,
                        required(body, "name"),
                        required(body, "type"),
                        required(body, "status"),
                        required(body, "platform"),
                        defaultIfBlank(body.get("releaseDate"), existing.releaseDate()),
                        defaultIfBlank(body.get("description"), existing.description()),
                        existing.createdAt()
                );
                saveProject(updated);
                sendJson(exchange, 200, toJson(updated));
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限删除项目\"}");
                    return;
                }

                PROJECTS.remove(id);
                TASKS.entrySet().removeIf(e -> e.getValue().projectId() == id);
                MILESTONES.entrySet().removeIf(e -> e.getValue().projectId() == id);
                sendJson(exchange, 200, "{\"message\":\"删除成功\"}");
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }

        private void handleProjectTasks(HttpExchange exchange, String method, int projectId, User currentUser) throws IOException {
            if (!"GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            if (!PROJECTS.containsKey(projectId)) {
                sendJson(exchange, 404, "{\"message\":\"项目不存在\"}");
                return;
            }

            List<Task> tasks = TASKS.values().stream()
                    .filter(t -> t.projectId() == projectId)
                    .sorted(Comparator.comparingInt(Task::id))
                    .collect(Collectors.toList());
            
            sendJson(exchange, 200, toJsonArray(tasks));
        }

        private void handleProjectMilestones(HttpExchange exchange, String method, int projectId, User currentUser) throws IOException {
            if (!"GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            if (!PROJECTS.containsKey(projectId)) {
                sendJson(exchange, 404, "{\"message\":\"项目不存在\"}");
                return;
            }

            List<Milestone> milestones = MILESTONES.values().stream()
                    .filter(m -> m.projectId() == projectId)
                    .sorted(Comparator.comparing(Milestone::date))
                    .collect(Collectors.toList());
            
            sendJson(exchange, 200, toJsonArray(milestones));
        }

        private void handleProjectKanban(HttpExchange exchange, String method, int projectId, User currentUser) throws IOException {
            if (!"GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            if (!PROJECTS.containsKey(projectId)) {
                sendJson(exchange, 404, "{\"message\":\"项目不存在\"}");
                return;
            }

            List<Task> tasks = TASKS.values().stream()
                    .filter(t -> t.projectId() == projectId)
                    .collect(Collectors.toList());

            Map<TaskStatus, List<Task>> kanban = new LinkedHashMap<>();
            kanban.put(TaskStatus.TODO, new ArrayList<>());
            kanban.put(TaskStatus.IN_PROGRESS, new ArrayList<>());
            kanban.put(TaskStatus.DONE, new ArrayList<>());

            for (Task task : tasks) {
                kanban.get(task.status()).add(task);
            }

            StringBuilder result = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<TaskStatus, List<Task>> entry : kanban.entrySet()) {
                if (!first) {
                    result.append(",");
                }
                first = false;
                result.append("\"")
                      .append(entry.getKey().name())
                      .append("\":")
                      .append(toJsonArray(entry.getValue()));
            }
            result.append("}");

            sendJson(exchange, 200, result.toString());
        }

        private void handleProjectBurndown(HttpExchange exchange, String method, int projectId, User currentUser) throws IOException {
            if (!"GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
                return;
            }

            GameProject project = PROJECTS.get(projectId);
            if (project == null) {
                sendJson(exchange, 404, "{\"message\":\"项目不存在\"}");
                return;
            }

            List<Task> tasks = TASKS.values().stream()
                    .filter(t -> t.projectId() == projectId)
                    .collect(Collectors.toList());

            long totalTasks = tasks.size();
            long completedTasks = tasks.stream().filter(t -> t.status() == TaskStatus.DONE).count();
            long inProgressTasks = tasks.stream().filter(t -> t.status() == TaskStatus.IN_PROGRESS).count();
            long todoTasks = tasks.stream().filter(t -> t.status() == TaskStatus.TODO).count();

            String response = "{"
                    + "\"totalTasks\":" + totalTasks + ","
                    + "\"completedTasks\":" + completedTasks + ","
                    + "\"inProgressTasks\":" + inProgressTasks + ","
                    + "\"todoTasks\":" + todoTasks + ","
                    + "\"completionRate\":" + (totalTasks > 0 ? String.format("%.2f", (double) completedTasks / totalTasks) : "0.00")
                    + "}";

            sendJson(exchange, 200, response);
        }
    }

    static final class TaskApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            User currentUser = getCurrentUser(exchange);
            if (currentUser == null) {
                sendJson(exchange, 401, "{\"message\":\"未登录或会话已过期\"}");
                return;
            }

            String method = exchange.getRequestMethod();
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            String suffix = path.length() > "/api/tasks".length() ? path.substring("/api/tasks".length()) : "";

            try {
                if (suffix.isEmpty() || "/".equals(suffix)) {
                    handleCollection(exchange, method, currentUser);
                    return;
                }

                int id = Integer.parseInt(suffix.replace("/", ""));
                handleItem(exchange, method, id, currentUser);
            } catch (NumberFormatException ex) {
                sendJson(exchange, 400, "{\"message\":\"无效的任务ID\"}");
            } catch (IllegalArgumentException ex) {
                sendJson(exchange, 400, "{\"message\":\"" + escapeJson(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                ex.printStackTrace();
                sendJson(exchange, 500, "{\"message\":\"服务器内部错误\"}");
            }
        }

        private void handleCollection(HttpExchange exchange, String method, User currentUser) throws IOException {
            if ("GET".equalsIgnoreCase(method)) {
                String projectIdParam = exchange.getRequestURI().getQuery();
                List<Task> tasks = new ArrayList<>(TASKS.values());
                
                if (projectIdParam != null && projectIdParam.startsWith("projectId=")) {
                    try {
                        int projectId = Integer.parseInt(projectIdParam.substring(10));
                        tasks = tasks.stream().filter(t -> t.projectId() == projectId).collect(Collectors.toList());
                    } catch (NumberFormatException ignored) {
                    }
                }
                
                tasks.sort(Comparator.comparingInt(Task::id));
                sendJson(exchange, 200, toJsonArray(tasks));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限创建任务\"}");
                    return;
                }

                Map<String, String> body = parseSimpleJson(readBody(exchange));
                int projectId = Integer.parseInt(required(body, "projectId"));
                
                if (!PROJECTS.containsKey(projectId)) {
                    sendJson(exchange, 400, "{\"message\":\"项目不存在\"}");
                    return;
                }

                String categoryStr = defaultIfBlank(body.get("category"), TaskCategory.REQUIREMENT.name());
                TaskCategory category = TaskCategory.valueOf(categoryStr.toUpperCase());
                
                String priorityStr = defaultIfBlank(body.get("priority"), Priority.MEDIUM.name());
                Priority priority = Priority.valueOf(priorityStr.toUpperCase());
                
                String statusStr = defaultIfBlank(body.get("status"), TaskStatus.TODO.name());
                TaskStatus status = TaskStatus.valueOf(statusStr.toUpperCase());

                String assigneeIdStr = body.get("assigneeId");
                Integer assigneeId = (assigneeIdStr != null && !assigneeIdStr.isBlank()) ? Integer.parseInt(assigneeIdStr) : null;

                Task task = new Task(
                        nextTaskId(),
                        projectId,
                        required(body, "title"),
                        defaultIfBlank(body.get("description"), ""),
                        category,
                        assigneeId,
                        defaultIfBlank(body.get("deadline"), ""),
                        priority,
                        status,
                        LocalDateTime.now(),
                        null
                );
                saveTask(task);
                sendJson(exchange, 201, toJson(task));
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }

        private void handleItem(HttpExchange exchange, String method, int id, User currentUser) throws IOException {
            Task existing = TASKS.get(id);
            if (existing == null) {
                sendJson(exchange, 404, "{\"message\":\"任务不存在\"}");
                return;
            }

            if ("GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 200, toJson(existing));
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                
                String statusStr = defaultIfBlank(body.get("status"), existing.status().name());
                TaskStatus newStatus = TaskStatus.valueOf(statusStr.toUpperCase());
                
                boolean canEdit = hasPermission(currentUser, Role.PLANNER, Role.ADMIN);
                boolean canChangeOwnStatus = existing.assigneeId() != null && existing.assigneeId() == currentUser.id();
                
                if (!canEdit && !canChangeOwnStatus) {
                    sendJson(exchange, 403, "{\"message\":\"无权限编辑此任务\"}");
                    return;
                }

                String categoryStr = defaultIfBlank(body.get("category"), existing.category().name());
                TaskCategory category = TaskCategory.valueOf(categoryStr.toUpperCase());
                
                String priorityStr = defaultIfBlank(body.get("priority"), existing.priority().name());
                Priority priority = Priority.valueOf(priorityStr.toUpperCase());

                String assigneeIdStr = body.get("assigneeId");
                Integer assigneeId;
                if (assigneeIdStr != null && assigneeIdStr.isBlank()) {
                    assigneeId = null;
                } else if (assigneeIdStr != null) {
                    assigneeId = Integer.parseInt(assigneeIdStr);
                } else {
                    assigneeId = existing.assigneeId();
                }

                LocalDateTime completedAt = existing.completedAt();
                if (newStatus == TaskStatus.DONE && existing.status() != TaskStatus.DONE) {
                    completedAt = LocalDateTime.now();
                } else if (newStatus != TaskStatus.DONE && existing.status() == TaskStatus.DONE) {
                    completedAt = null;
                }

                Task updated = new Task(
                        id,
                        existing.projectId(),
                        required(body, "title"),
                        defaultIfBlank(body.get("description"), existing.description()),
                        category,
                        assigneeId,
                        defaultIfBlank(body.get("deadline"), existing.deadline()),
                        priority,
                        newStatus,
                        existing.createdAt(),
                        completedAt
                );
                saveTask(updated);
                sendJson(exchange, 200, toJson(updated));
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限删除任务\"}");
                    return;
                }

                TASKS.remove(id);
                sendJson(exchange, 200, "{\"message\":\"删除成功\"}");
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }
    }

    static final class MilestoneApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            User currentUser = getCurrentUser(exchange);
            if (currentUser == null) {
                sendJson(exchange, 401, "{\"message\":\"未登录或会话已过期\"}");
                return;
            }

            String method = exchange.getRequestMethod();
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            String suffix = path.length() > "/api/milestones".length() ? path.substring("/api/milestones".length()) : "";

            try {
                if (suffix.isEmpty() || "/".equals(suffix)) {
                    handleCollection(exchange, method, currentUser);
                    return;
                }

                int id = Integer.parseInt(suffix.replace("/", ""));
                handleItem(exchange, method, id, currentUser);
            } catch (NumberFormatException ex) {
                sendJson(exchange, 400, "{\"message\":\"无效的里程碑ID\"}");
            } catch (IllegalArgumentException ex) {
                sendJson(exchange, 400, "{\"message\":\"" + escapeJson(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                sendJson(exchange, 500, "{\"message\":\"服务器内部错误\"}");
            }
        }

        private void handleCollection(HttpExchange exchange, String method, User currentUser) throws IOException {
            if ("GET".equalsIgnoreCase(method)) {
                List<Milestone> milestones = new ArrayList<>(MILESTONES.values());
                milestones.sort(Comparator.comparing(Milestone::date));
                sendJson(exchange, 200, toJsonArray(milestones));
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限创建里程碑\"}");
                    return;
                }

                Map<String, String> body = parseSimpleJson(readBody(exchange));
                int projectId = Integer.parseInt(required(body, "projectId"));
                
                if (!PROJECTS.containsKey(projectId)) {
                    sendJson(exchange, 400, "{\"message\":\"项目不存在\"}");
                    return;
                }

                Milestone milestone = new Milestone(
                        nextMilestoneId(),
                        projectId,
                        required(body, "name"),
                        required(body, "date"),
                        defaultIfBlank(body.get("description"), ""),
                        false
                );
                saveMilestone(milestone);
                sendJson(exchange, 201, toJson(milestone));
                return;
            }

            sendJson(exchange, 405, "{\"message\":\"不支持的请求方法\"}");
        }

        private void handleItem(HttpExchange exchange, String method, int id, User currentUser) throws IOException {
            Milestone existing = MILESTONES.get(id);
            if (existing == null) {
                sendJson(exchange, 404, "{\"message\":\"里程碑不存在\"}");
                return;
            }

            if ("GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 200, toJson(existing));
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限编辑里程碑\"}");
                    return;
                }

                Map<String, String> body = parseSimpleJson(readBody(exchange));
                
                String completedStr = body.get("completed");
                boolean completed = completedStr != null ? Boolean.parseBoolean(completedStr) : existing.completed();

                Milestone updated = new Milestone(
                        id,
                        existing.projectId(),
                        required(body, "name"),
                        required(body, "date"),
                        defaultIfBlank(body.get("description"), existing.description()),
                        completed
                );
                saveMilestone(updated);
                sendJson(exchange, 200, toJson(updated));
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                if (!hasPermission(currentUser, Role.PLANNER, Role.ADMIN)) {
                    sendJson(exchange, 403, "{\"message\":\"无权限删除里程碑\"}");
                    return;
                }

                MILESTONES.remove(id);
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
        headers.set("Access-Control-Allow-Headers", "Content-Type,Authorization");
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

    private static String toJsonArray(List<?> items) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            Object item = items.get(i);
            if (item instanceof GameProject) {
                builder.append(toJson((GameProject) item));
            } else if (item instanceof User) {
                builder.append(toJson((User) item));
            } else if (item instanceof Task) {
                builder.append(toJson((Task) item));
            } else if (item instanceof Milestone) {
                builder.append(toJson((Milestone) item));
            }
        }
        return builder.append(']').toString();
    }

    private static String toJson(User user) {
        return "{"
                + "\"id\":" + user.id() + ","
                + "\"username\":\"" + escapeJson(user.username()) + "\","
                + "\"name\":\"" + escapeJson(user.name()) + "\","
                + "\"role\":\"" + user.role().name() + "\","
                + "\"roleName\":\"" + escapeJson(user.role().getDisplayName()) + "\","
                + "\"email\":\"" + escapeJson(user.email()) + "\""
                + "}";
    }

    private static String toJson(GameProject project) {
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
        return "{"
                + "\"id\":" + project.id() + ","
                + "\"name\":\"" + escapeJson(project.name()) + "\","
                + "\"type\":\"" + escapeJson(project.type()) + "\","
                + "\"status\":\"" + escapeJson(project.status()) + "\","
                + "\"platform\":\"" + escapeJson(project.platform()) + "\","
                + "\"releaseDate\":\"" + escapeJson(project.releaseDate()) + "\","
                + "\"description\":\"" + escapeJson(project.description()) + "\","
                + "\"createdAt\":\"" + project.createdAt().format(formatter) + "\""
                + "}";
    }

    private static String toJson(Task task) {
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
        StringBuilder builder = new StringBuilder();
        builder.append("{")
               .append("\"id\":").append(task.id()).append(",")
               .append("\"projectId\":").append(task.projectId()).append(",")
               .append("\"title\":\"").append(escapeJson(task.title())).append("\",")
               .append("\"description\":\"").append(escapeJson(task.description())).append("\",")
               .append("\"category\":\"").append(task.category().name()).append("\",")
               .append("\"categoryName\":\"").append(escapeJson(task.category().getDisplayName())).append("\",");
        
        if (task.assigneeId() != null) {
            builder.append("\"assigneeId\":").append(task.assigneeId()).append(",");
            User assignee = USERS.get(task.assigneeId());
            if (assignee != null) {
                builder.append("\"assigneeName\":\"").append(escapeJson(assignee.name())).append("\",");
            } else {
                builder.append("\"assigneeName\":null,");
            }
        } else {
            builder.append("\"assigneeId\":null,");
            builder.append("\"assigneeName\":null,");
        }
        
        builder.append("\"deadline\":\"").append(escapeJson(task.deadline())).append("\",")
               .append("\"priority\":\"").append(task.priority().name()).append("\",")
               .append("\"priorityName\":\"").append(escapeJson(task.priority().getDisplayName())).append("\",")
               .append("\"status\":\"").append(task.status().name()).append("\",")
               .append("\"statusName\":\"").append(escapeJson(task.status().getDisplayName())).append("\",")
               .append("\"createdAt\":\"").append(task.createdAt().format(formatter)).append("\",");
        
        if (task.completedAt() != null) {
            builder.append("\"completedAt\":\"").append(task.completedAt().format(formatter)).append("\"");
        } else {
            builder.append("\"completedAt\":null");
        }
        
        builder.append("}");
        return builder.toString();
    }

    private static String toJson(Milestone milestone) {
        return "{"
                + "\"id\":" + milestone.id() + ","
                + "\"projectId\":" + milestone.projectId() + ","
                + "\"name\":\"" + escapeJson(milestone.name()) + "\","
                + "\"date\":\"" + escapeJson(milestone.date()) + "\","
                + "\"description\":\"" + escapeJson(milestone.description()) + "\","
                + "\"completed\":" + milestone.completed()
                + "}";
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }
}
