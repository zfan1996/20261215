package app.service;

import app.model.CheckedRow;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Service;

@Service
public class CsvExportService {
    public byte[] export(List<CheckedRow> rows, boolean valid) {
        StringWriter out = new StringWriter();
        out.write('\uFEFF'); // 帮助 Excel 在直接打开 CSV 时识别 UTF-8
        try (CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            if (valid) csv.printRecord("name", "email", "department");
            else csv.printRecord("record_number", "name", "email", "department", "errors");
            for (CheckedRow row : rows) {
                if (row.valid() != valid) continue;
                if (valid) csv.printRecord(row.name, row.email, row.department);
                else csv.printRecord(row.number, row.name, row.email, row.department, String.join("；", row.errors));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
}
