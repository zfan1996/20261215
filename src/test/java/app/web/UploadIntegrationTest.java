package app.web;

import app.service.UploadService;
import java.nio.file.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "validator.database=target/test-db/${random.uuid}/test.db")
@AutoConfigureMockMvc
class UploadIntegrationTest {
    private static final String API = "/api/uploads";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UploadService uploads;

    @BeforeEach
    void clearTestData() {
        jdbc.update("DELETE FROM batch");
    }

    private ResultActions upload(String filename, byte[] bytes) throws Exception {
        return mvc.perform(multipart(API).file(new org.springframework.mock.web.MockMultipartFile(
                "file", filename, "text/csv", bytes)));
    }

    private long latest() {
        return jdbc.queryForObject("SELECT max(id) FROM batch", Long.class);
    }

    @Test
    void sampleAndHistory() throws Exception {
        upload("名单.csv", Files.readAllBytes(Paths.get("samples/sample.csv")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.total").value(6))
                .andExpect(jsonPath("$.data.validCount").value(3))
                .andExpect(jsonPath("$.data.invalidCount").value(3))
                .andExpect(jsonPath("$.data.records[2].valid").value(false));
        String path = API + "/" + latest();
        upload("header.csv", "name,email,department".getBytes(UTF_8))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.validCount").value(0))
                .andExpect(jsonPath("$.data.invalidCount").value(0));
        mvc.perform(get(API)).andExpect(jsonPath("$.data[0].filename").value("header.csv"))
                .andExpect(jsonPath("$.data[1].filename").value("名单.csv"));
        mvc.perform(get(path)).andExpect(jsonPath("$.data.records[5].name").value("孙七,实习"))
                .andExpect(jsonPath("$.data.records[2].errors[0]").value("邮箱重复"));
        mvc.perform(get(path + "/valid.csv")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=valid.csv"))
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("\uFEFFname,email,department\r\n张三,zhangsan@example.com,研发\r\n李四,lisi@example.com,测试\r\n\"孙七,实习\",sunqi@example.com,研发\r\n"));
        mvc.perform(get(path + "/invalid.csv")).andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("\uFEFFrecord_number,name,email,department,errors\r\n3,王五,ZHANGSAN@example.com,运营,邮箱重复\r\n4,,empty@example.com,研发,姓名不能为空\r\n5,赵六,invalid-email,财务,邮箱格式错误\r\n"));
        mvc.perform(get(API + "/" + latest() + "/valid.csv")).andExpect(content().string("\uFEFFname,email,department\r\n"));
        mvc.perform(get(API + "/" + latest() + "/invalid.csv")).andExpect(content().string("\uFEFFrecord_number,name,email,department,errors\r\n"));
    }

    @Test
    void invalidUploadLeavesNoHistory() throws Exception {
        for (String text : new String[]{"", "name,email", "name,email,department\n\"unclosed"}) {
            upload("bad.csv", text.getBytes(UTF_8)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false)).andExpect(jsonPath("$.message").isNotEmpty());
        }
        mvc.perform(get(API)).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(API + "/0")).andExpect(status().isNotFound());
    }

    @Test
    void rollbackOnDetailFailure() {
        jdbc.execute("CREATE TRIGGER fail_second BEFORE INSERT ON record WHEN NEW.row_number=2 " +
                "BEGIN SELECT RAISE(ABORT, 'test rollback'); END");
        try {
            assertThatThrownBy(() -> uploads.upload("test.csv", "name,email,department\nA,a@b.c,\nB,b@b.c,".getBytes(UTF_8)))
                    .isInstanceOf(DataAccessException.class);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM batch", Integer.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM record", Integer.class)).isZero();
        } finally {
            jdbc.execute("DROP TRIGGER fail_second");
        }
    }
}

