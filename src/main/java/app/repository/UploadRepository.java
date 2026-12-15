package app.repository;

import app.model.*;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class UploadRepository {
    private final JdbcTemplate jdbc;
    private static final RowMapper<Batch> BATCH = (rs, index) -> new Batch(
            rs.getLong("id"), rs.getString("filename"), rs.getLong("uploaded_at"),
            rs.getInt("total"), rs.getInt("valid_count"));

    public UploadRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Batch insertBatch(String filename, long time, int total, int valid) {
        return jdbc.queryForObject("INSERT INTO batch(filename, uploaded_at, total, valid_count, invalid_count) " +
                "VALUES (?, ?, ?, ?, ?) RETURNING *", BATCH, filename, time, total, valid, total - valid);
    }

    public void insertRows(long id, List<CheckedRow> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("INSERT INTO record(batch_id, row_number, name, email, department, errors) " +
                "VALUES (?, ?, ?, ?, ?, ?)", rows, 200, (ps, row) -> {
            ps.setLong(1, id);
            ps.setInt(2, row.number);
            ps.setString(3, row.name);
            ps.setString(4, row.email);
            ps.setString(5, row.department);
            ps.setString(6, String.join("\n", row.errors));
        });
    }

    public List<Batch> list() {
        return jdbc.query("SELECT * FROM batch ORDER BY uploaded_at DESC, id DESC", BATCH);
    }

    public Optional<Batch> find(long id) {
        return jdbc.query("SELECT * FROM batch WHERE id = ?", BATCH, id).stream().findFirst();
    }

    public List<CheckedRow> rows(long id) {
        return jdbc.query("SELECT * FROM record WHERE batch_id = ? ORDER BY row_number", (rs, index) -> {
            String errors = rs.getString("errors");
            return new CheckedRow(rs.getInt("row_number"), rs.getString("name"),
                    rs.getString("email"), rs.getString("department"),
                    errors.isEmpty() ? Collections.emptyList() : Arrays.asList(errors.split("\n")));
        }, id);
    }
}
