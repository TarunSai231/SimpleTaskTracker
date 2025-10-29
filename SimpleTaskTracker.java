import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

class Task {
    private static final AtomicLong idCounter = new AtomicLong(1);
    
    private long id;
    private String title;
    private boolean completed;
    
    public Task(String title) {
        this.id = idCounter.getAndIncrement();
        this.title = title;
        this.completed = false;
    }
    
    // Getters and setters
    public long getId() { return id; }
    public String getTitle() { return title; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public void setTitle(String title) { this.title = title; }
}

public class SimpleTaskTracker {
    private static final ConcurrentHashMap<Long, Task> tasks = new ConcurrentHashMap<>();
    
    public static void main(String[] args) throws IOException {
        // Initialize with some sample tasks
        addSampleTasks();
        
        // Create HTTP server
        HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
        
        // API endpoints
        server.createContext("/api/tasks", new TasksHandler());
        
        // Serve static files
        server.createContext("/", new StaticFileHandler("src/main/resources/static"));
        
        server.setExecutor(null); // creates a default executor
        server.start();
        System.out.println("Server started on port 8000. Open http://localhost:8000 in your browser.");
    }
    
    private static void addSampleTasks() {
        tasks.put(1L, new Task("Complete the project"));
        tasks.put(2L, new Task("Learn Java"));
        tasks.put(3L, new Task("Build something awesome"));
    }
    
    static class TasksHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            
            try {
                switch (method) {
                    case "GET":
                        handleGetAllTasks(exchange);
                        break;
                    case "POST":
                        handleCreateTask(exchange);
                        break;
                    case "PUT":
                        handleUpdateTask(exchange);
                        break;
                    case "DELETE":
                        handleDeleteTask(exchange);
                        break;
                    default:
                        sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                }
            } catch (Exception e) {
                sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
            }
        }
        
        private void handleGetAllTasks(HttpExchange exchange) throws IOException {
            List<Task> taskList = new ArrayList<>(tasks.values());
            String response = toJson(taskList);
            sendResponse(exchange, 200, response);
        }
        
        private void handleCreateTask(HttpExchange exchange) throws IOException {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String title = requestBody.replaceAll(".*\"title\"\s*:\s*\"([^\"]+)\".*", "$1");
            
            if (title == null || title.isEmpty()) {
                sendResponse(exchange, 400, "{\"error\":\"Title is required\"}");
                return;
            }
            
            Task task = new Task(title);
            tasks.put(task.getId(), task);
            sendResponse(exchange, 201, toJson(task));
        }
        
        private void handleUpdateTask(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            long id = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
            
            if (!tasks.containsKey(id)) {
                sendResponse(exchange, 404, "{\"error\":\"Task not found\"}");
                return;
            }
            
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Task task = tasks.get(id);
            
            if (requestBody.contains("completed")) {
                boolean completed = requestBody.matches(".*\"completed\"\s*:\s*true.*");
                task.setCompleted(completed);
            }
            
            if (requestBody.contains("title")) {
                String title = requestBody.replaceAll(".*\"title\"\s*:\s*\"([^\"]+)\".*", "$1");
                task.setTitle(title);
            }
            
            sendResponse(exchange, 200, toJson(task));
        }
        
        private void handleDeleteTask(HttpExchange exchange) {
            String path = exchange.getRequestURI().getPath();
            long id = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
            
            if (tasks.remove(id) != null) {
                sendResponse(exchange, 204, "");
            } else {
                sendResponse(exchange, 404, "{\"error\":\"Task not found\"}");
            }
        }
        
        private String toJson(List<Task> tasks) {
            StringBuilder json = new StringBuilder("[");
            for (Task task : tasks) {
                json.append(toJson(task)).append(",");
            }
            if (!tasks.isEmpty()) {
                json.deleteCharAt(json.length() - 1);
            }
            return json.append("]").toString();
        }
        
        private String toJson(Task task) {
            return String.format(
                "{\"id\":%d,\"title\":\"%s\",\"completed\":%b}",
                task.getId(),
                escapeJson(task.getTitle()),
                task.isCompleted()
            );
        }
        
        private String escapeJson(String input) {
            return input.replace("\\", "\\\\")
                       .replace("\"", "\\\"")
                       .replace("\b", "\\b")
                       .replace("\f", "\\f")
                       .replace("\n", "\\n")
                       .replace("\r", "\\r")
                       .replace("\t", "\\t");
        }
        
        private void sendResponse(HttpExchange exchange, int statusCode, String response) {
            try {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
                exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
                exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
                
                if (statusCode == 204) {
                    exchange.sendResponseHeaders(statusCode, -1);
                } else {
                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(statusCode, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            } finally {
                exchange.close();
            }
        }
    }
    
    static class StaticFileHandler implements HttpHandler {
        private final String rootDir;
        
        public StaticFileHandler(String rootDir) {
            this.rootDir = rootDir;
        }
        
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/")) {
                path = "/index.html";
            }
            
            File file = new File(rootDir + path).getCanonicalFile();
            
            if (!file.exists() || file.isDirectory()) {
                String response = "404 (Not Found)\n" + path;
                exchange.sendResponseHeaders(404, response.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes());
                }
                return;
            }
            
            String mimeType = "text/plain";
            if (path.endsWith(".html")) mimeType = "text/html";
            else if (path.endsWith(".css")) mimeType = "text/css";
            else if (path.endsWith(".js")) mimeType = "application/javascript";
            
            exchange.getResponseHeaders().set("Content-Type", mimeType);
            exchange.sendResponseHeaders(200, file.length());
            
            try (FileInputStream fis = new FileInputStream(file);
                 OutputStream os = exchange.getResponseBody()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = fis.read(buffer)) > 0) {
                    os.write(buffer, 0, count);
                }
            }
        }
    }
}
