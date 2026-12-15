# CSV 数据校验台

本地单用户人员名单校验工具。Java 8 HttpServer 同时提供网页和 API，前端为原生 HTML、CSS、JavaScript。Apache Commons CSV 解析及导出，Gson 序列化，SQLite 持久化。无需单独安装数据库或启动前端。

## 本地启动

实测 Windows、JDK 8u211、Maven 3.9.9。首次构建需要联网下载依赖。

```sh
git clone https://github.com/zfan1996/20261215.git
cd 20261215
mvn package
java -jar target/csv-check.jar
```

访问 http://127.0.0.1:8080/ ，选择 samples/sample.csv。按 Ctrl+C 停止，在同一目录重新启动可保留历史。启动时自动创建 history.db 和 uploads 表，每次成功解析写入一条摘要及完整 JSON 明细，按插入顺序倒排。原文件不落盘，下载时从明细重建。可自定义配置，例如：

```sh
java "-Dport=9090" "-Ddb=demo.db" -jar target/csv-check.jar
```

## 接口与约定

- POST /api/uploads 接收 CSV 原始字节，请求头 X-Filename 传百分号编码的文件名。成功返回 201 和完整报告，文件错误返回 400。
- GET /api/uploads 列出历史摘要，GET /api/uploads/{id} 返回报告。追加 /valid.csv 或 /invalid.csv 下载。
- UTF-8 可带 BOM，三列表头区分大小写、顺序不限。文件上限 10 MiB，多列或缺列按文件错误处理。空白行不编号，只有表头返回零条。邮箱仅在本次上传中按清理后的小写值去重，必填或格式错误的行不占用邮箱。
- 导出 UTF-8，保留清理后大小写。不合格记录增加 record_number 和 errors，多个错误以中文分号连接。

## 验收

运行 `mvn test`。2026-12-15 实测 7 个 JUnit 测试全部通过，包括核心规则、异常上传、历史查询、服务重启及下载。可选浏览器回归需要本机 Edge 和 Node.js，实测 Node 26.14.0。在构建完成后运行：

```sh
npm install --prefix target playwright-core@1.66.0 --no-audit --no-fund
node check.cjs
```

脚本使用临时端口和 target/check.db。Edge 实测筛选行数为 3、3、6，导出两份 CSV，重启 Java 进程后从历史再次下载成功。

手动复核步骤：

1. 上传 samples/sample.csv，检查 6 条中第 1、2、6 条合格，第 3、4、5 条依次为重复、姓名为空、邮箱格式错误。
2. 切换三个筛选项，下载两类结果，检查“孙七,实习”仍是一个字段。
3. 重启服务，打开历史详情并重新下载。上传 samples/header.csv 应得到零条及仅含表头的下载。samples/edges.csv 应仅第 2 条合格。

## 完成情况

本轮从克隆至整理交付约 6 分钟，不含前期需求讨论。已完成上传、校验、筛选、下载、历史和自动化测试。页面流程由 Edge 自动化执行并检查截图，尚未由真人手动走完整流程。仅面向本地单用户与千条级名单，整份文件在内存中解析。启动时 SQLite 驱动可能提示缺少 SLF4J 日志绑定，测试中未影响读写。
