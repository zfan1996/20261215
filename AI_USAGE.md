# AI 使用记录（初稿）

本轮使用 OpenAI Codex 在现有 Git 工作区重建 Java 后端，沿用原型页面布局，改为 Spring Boot 静态资源与标准表单上传。以下为真实交互摘录及验证记录。

## 1. 先划分职责

> 用户：严禁在 Controller 中写 CSV 解析、规则校验或 SQL。

> Codex：Controller 只处理 HTTP 参数和响应，校验在开启写入事务前完成。

UploadService 调用 CsvValidationService，再调用独立的 UploadHistoryService.save。校验期间不持有 SQLite 写事务。ValidationEngine 使用每次上传独立的邮箱集合，单测检查首条无效、后续同邮箱有效及大小写重复。

## 2. 验证数据库操作

> Codex：接下来会把批次和明细放进同一个事务，并用测试模拟明细写入失败，确认不会留下半条历史。

集成测试初次编译时，测试数据库路径中的 Spring 占位符多写了反斜杠。修正后运行 Maven 打包，15 项测试全部通过。UploadIntegrationTest.rollbackOnDetailFailure 在临时库创建触发器阻止写入第二条明细，断言 batch 和 record 均为零条。

## 3. 验证重启后的真实下载

> Codex：重启 Java 进程后，两份 CSV 的内容分别与重启前一致。

check.cjs 启动已打包的 JAR，通过 Edge 上传缺列文件和官方样例。核对总数 6、合格 3、不合格 3，检查筛选序号以及引号内的逗号。关闭 Java 进程后复用同一路径启动，从历史详情下载两份 CSV，逐份比较 UTF-8 文本。另在空目录中启动，确认自动生成 data/validator.db。上述检查由 AI 调用工具执行，尚未记录真人手动验收。
