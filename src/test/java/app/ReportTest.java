package app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.nio.file.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class ReportTest {
    private Report parse(String s) { return Report.parse("test.csv",s.getBytes(UTF_8)); }
    @Test public void sample() throws Exception {
        Report r = Report.parse("sample.csv",Files.readAllBytes(Paths.get("samples/sample.csv")));
        assertEquals(6,r.total);
        assertEquals(3,r.validCount);
        assertEquals(3,r.invalidCount);
        assertEquals("孙七,实习",r.records.get(5).name);
        assertEquals("ZHANGSAN@example.com",r.records.get(2).email);
        assertEquals("[邮箱重复]",r.records.get(2).errors.toString());
        assertEquals("[姓名不能为空]",r.records.get(3).errors.toString());
        assertEquals("[邮箱格式错误]",r.records.get(4).errors.toString());
        assertTrue(r.export(true).contains("\"孙七,实习\""));
    }
    @Test public void onlyValidRowsReserveEmail() {
        Report r = parse("\uFEFFdepartment,email,name\n,a@b.c,\n \n, A@b.c , 张三 \n,a@b.c,王五\n,, ");
        assertEquals(4,r.total);
        assertEquals(1,r.validCount);
        assertEquals("张三",r.records.get(1).name);
        assertTrue(r.records.get(1).errors.isEmpty());
        assertEquals(3,r.records.get(2).number);
        assertEquals("[邮箱重复]",r.records.get(2).errors.toString());
        assertEquals(Arrays.asList("姓名不能为空","邮箱不能为空"),r.records.get(3).errors);
    }
    @Test public void errors() throws Exception {
        Report r = parse("name,email,department\n,wrong,\n张三,,");
        assertTrue(r.export(false).contains("姓名不能为空；邮箱格式错误"));
        assertEquals("[邮箱不能为空]",r.records.get(1).errors.toString());
    }
    @Test public void invalidFiles() {
        for (String s : Arrays.asList("", "name,email","Name,email,department","name,email,department\n\"abc")) {
            assertThrows(IllegalArgumentException.class,()->parse(s));
        }
    }
    @Test public void headerOnly() throws Exception {
        Report r = parse("name,email,department");
        assertEquals(0,r.total);
        assertEquals("name,email,department\r\n",r.export(true));
        assertEquals("record_number,name,email,department,errors\r\n",r.export(false));
    }
}
