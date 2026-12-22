# wk-starter-iotdb

Apache IoTDB 2.0.x 客户端组件，支持 Tree 与 Table 两种数据模型，提供连接池、SQL 执行、查询和 Tablet 列式批量写入。

组件基于 `org.apache.iotdb:iotdb-session` 2.0.10，适配 JDK 11 及以上版本。

## 引入依赖

```xml
<dependency>
    <groupId>com.budwk.starter</groupId>
    <artifactId>wk-starter-iotdb</artifactId>
</dependency>
```

## 配置说明

```yaml
iotdb:
  enable: true
  # 多个节点用逗号或分号分隔
  node-urls: 127.0.0.1:6667
  username: root
  password: root
  pool:
    max-size: 5
  query-timeout-ms: 60000
  tree:
    enable: true
  table:
    enable: true
    # 需要提前创建该 database
    database: budwk
```

- `enable` 默认 `false`。
- `tree.enable`、`table.enable` 可以分别启用，至少启用其中一个。
- `username`、`password` 默认均为 `root`，生产环境请修改。
- `node-urls` 为必填项。
- Table 模型需要提前创建 `table.database` 指定的 database。

## 使用说明

### Tree 模型

```java
@Inject("refer:iotdbTreeService")
private IoTDBTreeService treeService;

treeService.execute("CREATE DATABASE root.budwk");

Tablet tablet = new Tablet(new PlainDeviceID("root.budwk.device"),
        Collections.singletonList("temperature"),
        Collections.singletonList(TSDataType.DOUBLE), 1);
tablet.addTimestamp(0, System.currentTimeMillis());
tablet.addValue("temperature", 0, 21.5D);
tablet.setRowSize(1);
treeService.insert(tablet);

IoTDBQueryResult result = treeService.query("SELECT * FROM root.budwk.device");
```

### Table 模型

先用 IoTDB CLI 或其他客户端创建 database，并在配置中指定。然后通过服务执行 DDL、写入 Tablet、查询数据：

```java
@Inject("refer:iotdbTableService")
private IoTDBTableService tableService;

tableService.execute("CREATE TABLE reading (site STRING TAG, temperature DOUBLE FIELD)");

Tablet tablet = new Tablet("reading",
        Arrays.asList("site", "temperature"),
        Arrays.asList(TSDataType.STRING, TSDataType.DOUBLE),
        Arrays.asList(ColumnCategory.TAG, ColumnCategory.FIELD), 2);
tablet.addTimestamp(0, System.currentTimeMillis());
tablet.addValue("site", 0, "north");
tablet.addValue("temperature", 0, 21.5D);
tablet.setRowSize(1);
tableService.insert(tablet);

IoTDBQueryResult result = tableService.query(
        "SELECT time, site, temperature FROM reading");
```

### 查询结果

`IoTDBQueryResult` 包含列名、列类型和行数据。每行同时提供 `getTimestamp()` 与 `getValues()`。

- Tree 查询的行时间取 `RowRecord` 时间戳；如果结果只通过 `RowRecord.timestamp` 返回时间，组件会把时间值补到对应的 `Time` 列中。
- Table 查询优先使用名为 `time` 的 TIMESTAMP 列；如果结果只有一个 TIMESTAMP 列（例如 `SELECT time AS ts`），则使用该列作为行时间。存在多个 TIMESTAMP 列且没有名为 `time` 的列时不做猜测。
- 无法识别时间列时，`getTimestamp()` 保留底层 `RowRecord` 原始时间戳（通常为 0），查询到的列值仍保留在 `getValues()` 中。

时间戳按 IoTDB 服务端配置的 `timestamp_precision` 解释。

### 原始连接池

如需直接使用 IoTDB 原始客户端，可注入以下 Bean：

- `iotdbTreeSessionPool`：`ISessionPool`
- `iotdbTableSessionPool`：`ITableSessionPool`

## 测试

```bash
mvn -f wk-starter/pom.xml -pl wk-starter-iotdb -am test
```

单元测试不依赖外部服务；集成测试会启动 `apache/iotdb:2.0.10-standalone` 容器，没有 Docker 时自动跳过。可通过 `-Diotdb.test.image` 指定其他测试镜像。
