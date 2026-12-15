package app;

import com.sun.net.httpserver.HttpServer;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.net.*;
import java.io.*;
import java.util.Scanner;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

public class ServerTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    HttpServer server;
    String db;
    @Before public void start() throws Exception {
        db = folder.newFile().getAbsolutePath();
        server = new Server(db).start(0);
    }
    @After public void stop() { server.stop(0); }

    String request(String suffix,String body,int status) throws Exception {
        URL url = new URL("http://127.0.0.1:"+server.getAddress().getPort()+"/api/uploads"+suffix);
        HttpURLConnection conn = (HttpURLConnection)url.openConnection();
        if (body != null) {
            conn.setDoOutput(true);
            try (OutputStream out = conn.getOutputStream()) { out.write(body.getBytes(UTF_8)); }
        }
        assertEquals(status,conn.getResponseCode());
        try (Scanner scanner = new Scanner(status>=400 ? conn.getErrorStream() : conn.getInputStream(),"UTF-8")) {
            return scanner.useDelimiter("\\A").next();
        }
    }

    @Test public void failureLeavesNoHistory() throws Exception {
        request("","name,email",400);
        request("","",400);
        assertEquals("[]",request("",null,200));
        request("/999",null,404);
    }
    @Test public void restart() throws Exception {
        String result = request("","name,email,department\nA,a@b.c,D\nB,,D",201);
        assertTrue(result.contains("\"validCount\":1"));
        server.stop(0);
        server = new Server(db).start(0);
        assertTrue(request("",null,200).contains("\"total\":2"));
        assertEquals(result,request("/1",null,200));
        assertEquals("name,email,department\r\nA,a@b.c,D\r\n",request("/1/valid.csv",null,200));
        assertTrue(request("/1/invalid.csv",null,200).contains("2,B,,D,邮箱不能为空"));
    }
}
