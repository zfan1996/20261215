package app.dto;

import app.model.*;
import java.util.List;
import java.util.stream.Collectors;

public class BatchResponse {
    public final long id, uploadedAt;
    public final String filename;
    public final int total, validCount, invalidCount;

    public BatchResponse(Batch batch) {
        id = batch.id;
        uploadedAt = batch.uploadedAt;
        filename = batch.filename;
        total = batch.total;
        validCount = batch.validCount;
        invalidCount = batch.invalidCount();
    }

    public static final class Detail extends BatchResponse {
        public final List<Row> records;

        public Detail(Report report) {
            super(report.batch);
            records = report.rows.stream().map(Row::new).collect(Collectors.toList());
        }
    }

    public static final class Row {
        public final int number;
        public final String name, email, department;
        public final boolean valid;
        public final List<String> errors;

        Row(CheckedRow row) {
            number = row.number;
            name = row.name;
            email = row.email;
            department = row.department;
            valid = row.valid();
            errors = row.errors;
        }
    }
}
