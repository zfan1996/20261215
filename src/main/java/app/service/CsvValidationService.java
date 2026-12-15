package app.service;

import app.model.CheckedRow;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.Pattern;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Service;

@Service
public class CsvValidationService {
    private static final List<String> REQUIRED = Arrays.asList("name", "email", "department");
    private static final Pattern SPACE = Pattern.compile("(?U)^\\s+|\\s+$");
    private static final CSVFormat INPUT = CSVFormat.DEFAULT.builder()
            .setIgnoreEmptyLines(false).setIgnoreSurroundingSpaces(true).build();
    private final ValidationEngine engine;

    public CsvValidationService(ValidationEngine engine) {
        this.engine = engine;
    }

    public List<CheckedRow> validate(byte[] bytes) {
        String text = decode(bytes);
        List<CheckedRow> rows = new ArrayList<>();
        Set<String> accepted = new HashSet<>();
        List<String> header = null;
        try (CSVParser parser = CSVParser.parse(text, INPUT)) {
            for (CSVRecord record : parser) {
                if (record.size() == 1 && clean(record.get(0)).isEmpty()
                        && blankLine(text, (int) record.getCharacterPosition())) continue;
                if (header == null) {
                    header = readHeader(record);
                    continue;
                }
                int number = rows.size() + 1;
                if (record.size() != header.size()) {
                    throw new InvalidCsvException("第 " + number + " 条记录列数与表头不一致");
                }
                rows.add(engine.check(number, clean(record.get(header.indexOf("name"))),
                        clean(record.get(header.indexOf("email"))),
                        clean(record.get(header.indexOf("department"))), accepted));
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("无法解析 CSV，请检查引号和分隔符");
        }
        if (header == null) throw new InvalidCsvException("文件为空，请提供包含表头的 CSV");
        return rows;
    }

    // 按解析器标出的记录起点判断，避免把引号中的换行或空字符串当成空白物理行。
    private boolean blankLine(String text, int start) {
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' || c == '\n') return true;
            if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)) return false;
        }
        return true;
    }

    private List<String> readHeader(CSVRecord record) {
        List<String> header = new ArrayList<>();
        for (String column : record) header.add(clean(column));
        List<String> missing = new ArrayList<>(REQUIRED);
        missing.removeAll(header);
        if (!missing.isEmpty()) throw new InvalidCsvException("缺少表头字段 " + String.join(", ", missing));
        if (header.size() != REQUIRED.size()) throw new InvalidCsvException("表头应仅包含三列，不能重复");
        return header;
    }

    private String decode(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException("请使用 UTF-8 编码保存 CSV");
        }
    }

    private String clean(String field) {
        return SPACE.matcher(field).replaceAll("");
    }
}
