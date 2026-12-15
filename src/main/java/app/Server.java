package app;

import com.google.gson.Gson;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Server {
    private final History history;
    private final Gson gson = new Gson();

    Server(String path) throws Exception {
        history = new History(path);
    }

    public static void main(String[] args) throws Exception {
        new Server(System.getProperty("db", "history.db")).start(Integer.getInteger("port",8080));
    }

    HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",port),0);
        server.createContext("/", this::handle);
        server.start();
        System.out.println("http://127.0.0.1:" + server.getAddress().getPort());
        return server;
    }

    private void handle(HttpExchange x) throws IOException {
        try {
            route(x);
        } catch (IllegalArgumentException e) {
            json(x,400,e.getMessage());
        } catch (NoSuchElementException e) {
            json(x,404,"未找到该记录");
        } catch (Exception e) {
            e.printStackTrace();
            json(x,500,"处理失败，请检查数据库和服务日志");
        } finally {
            x.close();
        }
    }

    private void route(HttpExchange x) throws Exception {
        String path = x.getRequestURI().getPath();
        boolean get = x.getRequestMethod().equals("GET");
        if (get && path.equals("/")) {
            try (InputStream page = Server.class.getResourceAsStream("/index.html")) {
                send(x,200,"text/html",read(page));
            }
        } else if (path.equals("/api/uploads") && x.getRequestMethod().equals("POST")) {
            String name = x.getRequestHeaders().getFirst("X-Filename");
            name = name == null ? "upload.csv" : URLDecoder.decode(name,"UTF-8");
            if (!name.toLowerCase(Locale.ROOT).endsWith(".csv")) throw new IllegalArgumentException("请选择 CSV 文件");
            Report report = Report.parse(name,read(x.getRequestBody()));
            history.save(report);
            json(x,201,report);
        } else if (get && path.equals("/api/uploads")) {
            json(x,200,history.list());
        } else if (get && path.matches("/api/uploads/\\d+(/(in)?valid\\.csv)?")) {
            String[] parts = path.split("/");
            Report report = history.get(Long.parseLong(parts[3]));
            if (parts.length == 4) json(x,200,report);
            else {
                x.getResponseHeaders().set("Content-Disposition","attachment; filename="+parts[4]);
                send(x,200,"text/csv",report.export(parts[4].equals("valid.csv")).getBytes(UTF_8));
            }
        } else throw new NoSuchElementException();
    }

    private byte[] read(InputStream input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = input.read(buffer)) != -1) {
            if (out.size()+n > 10485760) throw new IllegalArgumentException("文件超过 10 MB");
            out.write(buffer,0,n);
        }
        return out.toByteArray();
    }

    private void json(HttpExchange x,int code,Object data) throws IOException {
        send(x,code,"application/json",gson.toJson(data).getBytes(UTF_8));
    }

    private void send(HttpExchange x,int code,String type,byte[] data) throws IOException {
        x.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");
        x.getResponseHeaders().set("Cache-Control","no-store");
        x.sendResponseHeaders(code,data.length);
        x.getResponseBody().write(data);
    }
}
