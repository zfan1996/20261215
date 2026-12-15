package app;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.Pattern;
import org.apache.commons.csv.*;

class Report {
    static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", Pattern.UNICODE_CHARACTER_CLASS);
    static final Pattern EDGES = Pattern.compile("(?U)^\\s+|\\s+$");
    static final List<String> FIELDS = Arrays.asList("name","email","department");

    long id, uploadedAt = System.currentTimeMillis();
    String filename;
    int total, validCount, invalidCount;
    List<Row> records = new ArrayList<>();

    static class Row {
        int number;
        String name, email, department;
        List<String> errors = new ArrayList<>();
    }

    static String clean(String value) {
        return EDGES.matcher(value).replaceAll("");
    }

    static Report parse(String filename, byte[] data) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("请使用 UTF-8 编码保存 CSV");
        }
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        Report report = new Report();
        report.filename = filename;
        List<String> header = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try (CSVParser parser = CSVParser.parse(text, CSVFormat.DEFAULT.withIgnoreSurroundingSpaces())) {
            for (CSVRecord record : parser.getRecords()) {
                if (record.size() == 1 && clean(record.get(0)).isEmpty()) continue;
                if (header.isEmpty()) {
                    for (String field : record) header.add(clean(field));
                    List<String> missing = new ArrayList<>(FIELDS);
                    missing.removeAll(header);
                    if (!missing.isEmpty()) throw new IllegalArgumentException("缺少表头字段 " + String.join(", ", missing));
                    if (header.size() != 3) throw new IllegalArgumentException("表头应包含且仅包含三列");
                    continue;
                }
                if (record.size() != 3) throw new IllegalArgumentException("第 " + (report.total+1) + " 条记录列数错误");
                Row row = new Row();
                row.number = ++report.total;
                row.name = clean(record.get(header.indexOf("name")));
                row.email = clean(record.get(header.indexOf("email")));
                row.department = clean(record.get(header.indexOf("department")));
                validate(row, seen);
                report.records.add(row);
                if (row.errors.isEmpty()) report.validCount++;
                else report.invalidCount++;
            }
        } catch (IOException | UncheckedIOException e) {
            throw new IllegalArgumentException("无法解析 CSV，请检查字段引号和分隔符");
        }
        if (header.isEmpty()) throw new IllegalArgumentException("文件为空，请提供包含表头的 CSV");
        return report;
    }

    static void validate(Row row, Set<String> seen) {
        if (row.name.isEmpty()) row.errors.add("姓名不能为空");
        if (row.email.isEmpty()) row.errors.add("邮箱不能为空");
        else if (!EMAIL.matcher(row.email).matches()) row.errors.add("邮箱格式错误");
        if (row.errors.isEmpty() && !seen.add(row.email.toLowerCase(Locale.ROOT))) {
            row.errors.add("邮箱重复");
        }
    }

    String export(boolean valid) throws IOException {
        StringWriter out = new StringWriter();
        try (CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            if (valid) csv.printRecord(FIELDS);
            else csv.printRecord("record_number","name","email","department","errors");
            for (Row r : records) {
                if (r.errors.isEmpty() != valid) continue;
                if (valid) csv.printRecord(r.name, r.email, r.department);
                else csv.printRecord(r.number, r.name, r.email, r.department, String.join("；", r.errors));
            }
        }
        return out.toString();
    }
}
