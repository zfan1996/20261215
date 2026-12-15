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

上述 Maven 和 Java 命令在 Windows、macOS 和 Linux 下通用。在 macOS 或 Linux 终端测试接口时，将下文示例中的 `curl.exe` 换成 `curl` 即可，无需 `.exe` 后缀。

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

## 测试与验证

### 1. 自动化测试

在项目根目录执行以下命令。

```shell
mvn test
```

2026-12-15 实测 **17 项 JUnit 5 测试全部通过**，失败 0，错误 0，跳过 0。

| 测试类型 | 数量 | 覆盖范围 |
| --- | ---: | --- |
| 核心业务单元测试 | 14 | 官方样例、必填与格式、批内去重、空行、引号、非法输入、纯表头及两类 CSV 的 BOM 字节 |
| MockMvc + SQLite 集成测试 | 3 | 上传、历史查询、下载内容与响应编码、异常上传不留历史、明细写入失败时整批回滚 |

测试数据库位于 `target/test-db`，与正常运行使用的数据库隔离。

### 2. 浏览器端到端自动化测试

此项为可选测试，正常启动应用无需 Node.js。实测环境使用 Microsoft Edge、Node.js 26.14.0 和 Playwright Core。

```shell
mvn package
npm install --prefix target playwright-core@1.66.0 --no-audit --no-fund
node check.cjs
```

脚本自动分配端口和独立数据库，截图保存至 `target/view.png`。已验证缺列提示、上传、统计、三种筛选和两类下载。重启 Java 进程后，从历史详情重新下载的两份 CSV 文本分别与重启前一致。另在浏览器刷新后复核了历史列表、详情与下载，结果均正常。

### 3. 手工验收结果

#### 3.1 官方样例

使用 `samples/sample.csv` 核对校验结果。

| 验收项目 | 实际结果 | 结论 |
| --- | --- | --- |
| 记录统计 | 共 6 条，合格 3 条，不合格 3 条 | 通过 |
| 合格记录序号 | 1、2、6 | 通过 |
| 第 3 条 | 邮箱去除首尾空格后，忽略大小写判定重复 | 通过 |
| 第 4、5 条 | 分别报告姓名为空、邮箱格式错误 | 通过 |
| 第 6 条 | 姓名完整保留“孙七,实习” | 通过 |

#### 3.2 Excel 中文兼容性

最初两类 CSV 在 WPS 中显示正常，使用 Microsoft Excel 直接打开时中文乱码。导出逻辑补充 UTF-8 BOM 后，重启服务并重新下载文件进行复核。

| 验收项目 | 手工验收结果 |
| --- | --- |
| Excel 直接打开 `valid.csv` | 中文显示正常 |
| Excel 直接打开 `invalid.csv` | 中文显示正常 |

下载时从历史明细重新生成文件，无需重新上传。BOM 字节、HTTP 响应编码和原有上传解析逻辑另由自动化测试验证。

#### 3.3 单文件 1000 条记录与重启持久化

手工构造包含 1000 条人员数据记录的 CSV 文件，上传并下载结果。随后关闭 Java 服务进程，在相同工作目录下重新启动应用，复核同一批次。

| 验收环节 | 手工验收结果 |
| --- | --- |
| 上传与校验 | 1000 条记录正常处理，页面展示校验结果 |
| 首次下载 | `valid.csv` 和 `invalid.csv` 均可生成并下载 |
| 重启后查询 | 历史列表保留该批次，详情完整可查 |
| 重启后下载 | 两类 CSV 均可从历史详情重新下载 |

此次验证覆盖单文件 1000 条记录的功能流程，未测量吞吐量、峰值内存或多用户并发性能。

### 4. 补充测试样例

| 文件 | 用途与预期 |
| --- | --- |
| `samples/sample.csv` | 官方统一验收样例，6 条中 3 条合格 |
| `samples/edges.csv` | 必填错误、重复邮箱和无效记录不占用邮箱，仅第 2 条合格 |
| `samples/header.csv` | 仅有表头，三项统计均为零 |
| `samples/missing.csv` | 缺少 department，提示失败且不新增历史 |
| `samples/bom.csv` | UTF-8 BOM、空白行及去重，仅第 2 条合格 |

### 5. 已知限制与复测注意事项

- 本地单用户场景，单文件上限 10 MiB。当前整批在内存中处理，历史列表与明细未分页，未验证超过 1000 条的处理表现。
- 默认数据库为工作目录下的 `./data/validator.db`。复测重启持久化时，请保持工作目录一致或明确指定同一个数据库文件。
- Windows 下重新打包前请先停止正在运行的 JAR，避免文件占用导致 Maven 清理失败。

本轮重构及验证约 5 分钟，不含早期需求讨论、原型开发、后续 Excel 编码修复及手工验收。
