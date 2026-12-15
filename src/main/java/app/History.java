package app;

import com.google.gson.Gson;
import java.sql.*;
import java.util.*;

class History {
    private final String url;
    private final Gson gson = new Gson();

    History(String path) throws SQLException {
        url = "jdbc:sqlite:" + path;
        try (Connection db = DriverManager.getConnection(url); Statement sql = db.createStatement()) {
            sql.execute("CREATE TABLE IF NOT EXISTS uploads(id INTEGER PRIMARY KEY, summary TEXT, detail TEXT)");
        }
    }

    void save(Report report) throws SQLException {
        try (Connection db = DriverManager.getConnection(url);
             PreparedStatement sql = db.prepareStatement("INSERT INTO uploads(summary,detail) VALUES (?,?)")) {
            Report summary = gson.fromJson(gson.toJson(report), Report.class);
            summary.records = null;
            sql.setString(1, gson.toJson(summary));
            sql.setString(2, gson.toJson(report));
            sql.executeUpdate();
            try (Statement query = db.createStatement(); ResultSet rs = query.executeQuery("SELECT last_insert_rowid()")) {
                rs.next();
                report.id = rs.getLong(1);
            }
        }
    }

    List<Report> list() throws SQLException {
        List<Report> items = new ArrayList<>();
        try (Connection db = DriverManager.getConnection(url); Statement query = db.createStatement();
             ResultSet rs = query.executeQuery("SELECT id,summary FROM uploads ORDER BY id DESC")) {
            while (rs.next()) {
                Report r = gson.fromJson(rs.getString(2), Report.class);
                r.id = rs.getLong(1);
                r.records = null;
                items.add(r);
            }
        }
        return items;
    }

    Report get(long id) throws SQLException {
        try (Connection db = DriverManager.getConnection(url);
             PreparedStatement sql = db.prepareStatement("SELECT detail FROM uploads WHERE id=?")) {
            sql.setLong(1, id);
            try (ResultSet rs = sql.executeQuery()) {
                if (!rs.next()) throw new NoSuchElementException();
                Report r = gson.fromJson(rs.getString(1), Report.class);
                r.id = id;
                return r;
            }
        }
    }
}
