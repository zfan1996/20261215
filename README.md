# CSV 数据校验台

本地单用户人员名单校验工具。Spring Boot 同时提供网页和 REST 接口，无需另装数据库或前端运行环境。

## 启动

实测 Windows 10、JDK 8u211、Maven 3.9.9。依赖为 Spring Boot 2.7.18、sqlite-jdbc 3.46.1.0、Apache Commons CSV 1.10.0，首次构建需联网。在包含 `pom.xml` 的项目根目录执行以下命令即可同时启动前后端。

```shell
mvn spring-boot:run
```

启动后访问 [CSV 数据校验台](http://127.0.0.1:8080/)，选择 `samples/sample.csv`。按 Ctrl+C 停止服务。如需运行独立 JAR，请先停止旧进程，再执行以下命令打包并启动。

```shell
mvn clean package
java -jar target/csv-check.jar
```

默认仅监听 127.0.0.1。启动时自动建立工作目录下的 ./data/validator.db 和表，重启请保持工作目录一致。端口或路径可覆盖：

```shell
java -jar target/csv-check.jar --server.port=9090 --validator.database=./data/demo.db
```

## 代码结构

| 位置 | 职责 |
| --- | --- |
| src/main/resources/static/index.html | 文件选择、进度提示、统计、筛选、历史详情和下载 |
| web | UploadController 处理 HTTP，ApiExceptionHandler 统一返回错误 |
| dto / model | 分离上传表单、响应结构与批次、明细领域对象 |
| service/UploadService | 先完成解析和校验，再调用历史服务保存 |
| service/CsvValidationService、ValidationEngine | 解析、清理、编号以及必填、格式、批内去重 |
| service/UploadHistoryService、CsvExportService | 事务保存、查询历史、重建两类 CSV |
| repository/UploadRepository | JdbcTemplate 操作 batch 和 record，按上传时间及 ID 降序查询 |
| config/DatabaseConfig、resources/schema.sql | 创建目录、配置 SQLite 连接、初始化表与索引 |

## API

上传使用 multipart/form-data，文件参数名为 file。可从根目录执行 `curl.exe -F "file=@samples/sample.csv" http://127.0.0.1:8080/api/uploads`。

| 请求 | 结果 |
| --- | --- |
| POST /api/uploads | 201，批次统计和逐行校验结果 |
| GET /api/uploads | 批次摘要列表 |
| GET /api/uploads/{id} | 历史详情及所有错误 |
| GET /api/uploads/{id}/valid.csv | 合格记录，name、email、department |
| GET /api/uploads/{id}/invalid.csv | 不合格记录，增加首列 record_number 和末列 errors |

JSON 统一使用 success、data、message。文件错误返回 400，超限返回 413，批次不存在返回 404。下载成功返回 `Content-Type: text/csv;charset=UTF-8`。

## 实现约定与限制

- **输入**接受带或不带 BOM 的 UTF-8 CSV。表头区分大小写，三列顺序任意。拒绝缺列、重复列、额外列和列数不一致的记录。空白物理行跳过，含分隔符的空字段行参与校验。
- **导出**的两类 CSV 均以 UTF-8 BOM（EF BB BF）开头，便于 Excel 识别中文。即使没有对应记录，也会写入 BOM 和表头。升级并重启后，从历史详情重新下载即可，无需重新上传。旧下载文件不会自动更新。
- 字段去除首尾空白，邮箱保留原大小写。只有通过必填和格式检查的行才参与批内去重。错误以中文分号合并导出。纯表头保存为零条批次，下载保留表头。
- 成功批次与明细在同一事务写入。保存清洗后的数据，不保留原文件。历史明细按原记录序号排序。旧版 history.db 不自动迁移。
- 为本地千条级数据设计，文件上限 10 MiB，整批在内存中处理。数据库含人员信息，已在 Git 中忽略。未做多用户、权限或云部署。
- Spring Boot 版本按本机 JDK 8 选择。若调整 Java 版本，请重新运行下列测试。

## 验证

```shell
mvn test
```

2026-12-15 实测 **17 项 JUnit 5 测试全部通过**，失败 0，错误 0，跳过 0。14 项单元测试覆盖解析、校验和导出，包括两类 CSV 的 BOM 字节及纯表头文件。3 项 MockMvc + SQLite 集成测试覆盖上传、查询、下载响应编码、错误处理和事务回滚。测试数据库位于 target/test-db，与业务数据隔离。

可选浏览器回归使用 Edge、Node.js 26.14.0 和 Playwright Core。先完成打包，再执行：

```shell
npm install --prefix target playwright-core@1.66.0 --no-audit --no-fund
node check.cjs
```

脚本自动分配端口和独立数据库，截图写入 target/view.png。实测缺列提示、上传、三种筛选、下载和重启后重新下载均通过。真人手动验收待完成，可按下面顺序复核：

1. 上传 samples/sample.csv，统计为 6 / 3 / 3。合格序号 1、2、6，第三条邮箱重复，第四条姓名为空，第五条邮箱格式错误，第六条姓名完整保留“孙七,实习”。
2. 切换筛选，下载两份文件。用 Microsoft Excel 直接打开，检查中文姓名、部门和错误原因是否正常显示。重启并从历史详情再次下载，比较文件内容。
3. samples/header.csv 返回全零。samples/missing.csv 报缺少 department 且不新增历史。samples/edges.csv 和 samples/bom.csv 均只有第 2 条合格。

本轮重构及验证约 5 分钟，不含早期需求讨论、原型开发和后续 Excel 编码修复。
