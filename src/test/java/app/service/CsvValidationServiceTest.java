package app.service;

import app.model.CheckedRow;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.*;

class CsvValidationServiceTest {
    private final CsvValidationService validator = new CsvValidationService(new ValidationEngine());
    private final CsvExportService exporter = new CsvExportService();
    private static final String HEADER = "name,email,department\r\n";

    private List<CheckedRow> parse(String csv) {
        return validator.validate(csv.getBytes(UTF_8));
    }

    @Test
    void officialSample() throws Exception {
        List<CheckedRow> rows = validator.validate(Files.readAllBytes(Paths.get("samples/sample.csv")));
        assertThat(rows).hasSize(6);
        assertThat(rows).filteredOn(CheckedRow::valid).extracting(r -> r.number).containsExactly(1, 2, 6);
        assertThat(rows.get(2).email).isEqualTo("ZHANGSAN@example.com");
        assertThat(rows.get(2).errors).containsExactly("邮箱重复");
        assertThat(rows.get(3).errors).containsExactly("姓名不能为空");
        assertThat(rows.get(4).errors).containsExactly("邮箱格式错误");
        assertThat(rows.get(5).name).isEqualTo("孙七,实习");
        assertThat(new String(exporter.export(rows, true), UTF_8)).contains("\"孙七,实习\",sunqi@example.com,研发");
    }

    @Test
    void blankLinesAndRequiredFields() {
        List<CheckedRow> rows = parse("\uFEFF\r\n  \t\r\n" + HEADER + "\n　\n,, \n \t\n,wrong,\r\n李四, ,");
        assertThat(rows).extracting(r -> r.number).containsExactly(1, 2, 3);
        assertThat(rows.get(0).errors).containsExactly("姓名不能为空", "邮箱不能为空");
        assertThat(rows.get(1).errors).containsExactly("姓名不能为空", "邮箱格式错误");
        assertThat(rows.get(2).errors).containsExactly("邮箱不能为空");
        assertThat(new String(exporter.export(rows, false), UTF_8)).contains("1,,,,姓名不能为空；邮箱不能为空");
    }

    @Test
    void invalidRowsDoNotReserveEmail() {
        String csv = "\uFEFFdepartment,email,name\n,a@b.c,\n 研发 , A@b.c , 张三 \n,a@b.c,王五\n,a@b.c,";
        List<CheckedRow> rows = parse(csv);
        assertThat(rows.get(0).errors).containsExactly("姓名不能为空");
        assertThat(rows.get(1).valid()).isTrue();
        assertThat(rows.get(1).email).isEqualTo("A@b.c");
        assertThat(rows.get(1).name).isEqualTo("张三");
        assertThat(rows.get(1).department).isEqualTo("研发");
        assertThat(rows.get(2).errors).containsExactly("邮箱重复");
        assertThat(rows.get(3).errors).containsExactly("姓名不能为空");
        assertThat(parse(csv).get(1).valid()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void exportStartsWithUtf8BomImmediatelyBeforeHeader(boolean valid) {
        byte[] bytes = exporter.export(parse(HEADER + "张三,a@b.cn,研发\n李四,,测试"), valid);
        assertThat(bytes).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        assertThat(new String(bytes, 3, bytes.length - 3, UTF_8))
                .startsWith(valid ? HEADER : "record_number,name,email,department,errors\r\n")
                .contains(valid ? "张三" : "李四");
    }

    @Test
    void headerOnly() {
        List<CheckedRow> rows = parse(HEADER);
        assertThat(rows).isEmpty();
        assertThat(new String(exporter.export(rows, true), UTF_8)).isEqualTo("\uFEFF" + HEADER);
        assertThat(new String(exporter.export(rows, false), UTF_8)).isEqualTo("\uFEFFrecord_number,name,email,department,errors\r\n");
    }

    @Test
    void preservesQuotedNewlines() {
        assertThat(parse(HEADER + "\"孙七\n\n实习\",x@y.z,").get(0).name).isEqualTo("孙七\n\n实习");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n  ", "name,email", "Name,email,department", HEADER + "\"abc", HEADER + "x,y"})
    void rejectsInvalidInput(String csv) {
        assertThatThrownBy(() -> parse(csv)).isInstanceOf(InvalidCsvException.class);
    }

    @Test
    void invalidUtf8() {
        assertThatThrownBy(() -> validator.validate(new byte[]{(byte) 0xff}))
                .isInstanceOf(InvalidCsvException.class).hasMessageContaining("UTF-8");
    }
}
