package com.budwk.starter.iotdb;

import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import com.budwk.starter.iotdb.dto.IoTDBRow;
import com.budwk.starter.iotdb.service.IoTDBTableService;
import com.budwk.starter.iotdb.service.IoTDBTreeService;
import org.apache.iotdb.isession.ITableSession;
import org.apache.iotdb.session.TableSessionBuilder;
import org.apache.tsfile.enums.ColumnCategory;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.file.metadata.PlainDeviceID;
import org.apache.tsfile.write.record.Tablet;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.nutz.ioc.Ioc;
import org.nutz.ioc.impl.PropertiesProxy;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Testcontainers(disabledWithoutDocker = true)
class IoTDBStarterIntegrationTest {
    private static final String IMAGE = System.getProperty(
            "iotdb.test.image", "apache/iotdb:2.0.10-standalone");
    private static final int THRIFT_PORT = 6667;
    private static final String TREE_DATABASE = "root.budwk_it";
    private static final String TABLE_DATABASE = "budwk_it";
    private static final String TABLE_NAME = "readings";
    private static final String DEVICE = TREE_DATABASE + ".device";
    private static final long BASE_MILLIS = 1_700_000_000_000L;

    @Container
    private static final GenericContainer<?> IOTDB = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withExposedPorts(THRIFT_PORT)
            .withCommand("bash", "-c", startupCommand())
            .waitingFor(new WaitAllStrategy()
                    .withStrategy(Wait.forLogMessage(
                            ".*Congratulations, IoTDB DataNode is set up successfully.*", 1))
                    .withStrategy(Wait.forListeningPort())
                    .withStartupTimeout(Duration.ofMinutes(3)));

    private static IoTDBStarter starter;
    private static IoTDBTreeService treeService;
    private static IoTDBTableService tableService;
    private static Map<String, Object> beans;

    @BeforeAll
    static void setUp() throws Exception {
        createTableDatabase();
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_NODE_URLS, nodeUrl());
        conf.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_TABLE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_TABLE_DATABASE, TABLE_DATABASE);
        conf.set(IoTDBStarter.PROP_POOL_MAX_SIZE, "2");

        Ioc ioc = mock(Ioc.class);
        beans = new LinkedHashMap<String, Object>();
        when(ioc.addBean(anyString(), any())).thenAnswer(invocation -> {
            beans.put(invocation.getArgument(0), invocation.getArgument(1));
            return ioc;
        });

        starter = new IoTDBStarter();
        starter.conf = conf;
        starter.ioc = ioc;
        starter.init();
        treeService = (IoTDBTreeService) beans.get(IoTDBStarter.BEAN_TREE_SERVICE);
        tableService = (IoTDBTableService) beans.get(IoTDBStarter.BEAN_TABLE_SERVICE);

        treeService.execute("CREATE DATABASE " + TREE_DATABASE);
        tableService.execute("CREATE TABLE " + TABLE_NAME
                + " (site STRING TAG, sensor STRING ATTRIBUTE, temperature DOUBLE FIELD)");
    }

    @AfterAll
    static void tearDown() {
        if (starter != null) {
            starter.close();
        }
    }

    @Test
    void registersTreeAndTableViewBeans() {
        assertEquals(4, beans.size());
        assertTrue(beans.containsKey(IoTDBStarter.BEAN_TREE_SESSION_POOL));
        assertTrue(beans.containsKey(IoTDBStarter.BEAN_TABLE_SESSION_POOL));
        assertTrue(beans.get(IoTDBStarter.BEAN_TREE_SERVICE) instanceof IoTDBTreeService);
        assertTrue(beans.get(IoTDBStarter.BEAN_TABLE_SERVICE) instanceof IoTDBTableService);
    }

    @Test
    void treeModelWritesAndQueriesColumnarBatch() {
        Tablet tablet = new Tablet(new PlainDeviceID(DEVICE),
                Arrays.asList("temperature", "status"),
                Arrays.asList(TSDataType.DOUBLE, TSDataType.STRING), 2);
        tablet.addTimestamp(0, BASE_MILLIS);
        tablet.addValue("temperature", 0, 21.5D);
        tablet.addValue("status", 0, "ok");
        tablet.addTimestamp(1, BASE_MILLIS + 1000L);
        tablet.addValue("temperature", 1, 22.5D);
        tablet.addValue("status", 1, (Object) null);
        tablet.setRowSize(2);

        treeService.insert(tablet);
        IoTDBQueryResult result = treeService.query("SELECT * FROM " + DEVICE);

        int timeIndex = exactColumn(result.getColumnNames(), "Time");
        int temperatureIndex = suffixColumn(result.getColumnNames(), ".temperature");
        int statusIndex = suffixColumn(result.getColumnNames(), ".status");
        assertEquals(2, result.getRows().size());
        assertEquals(result.getColumnNames().size(), result.getRows().get(0).getValues().size());
        IoTDBRow first = rowWithValue(result, timeIndex, BASE_MILLIS);
        assertEquals(BASE_MILLIS, first.getTimestamp());
        assertEquals(21.5D, first.getValues().get(temperatureIndex));
        assertEquals("ok", first.getValues().get(statusIndex));
        IoTDBRow second = rowWithValue(result, timeIndex, BASE_MILLIS + 1000L);
        assertEquals(BASE_MILLIS + 1000L, second.getTimestamp());
        assertEquals(22.5D, second.getValues().get(temperatureIndex));
        assertNull(second.getValues().get(statusIndex));
    }

    @Test
    void tableModelWritesAndQueriesColumnarBatch() {
        Tablet tablet = new Tablet(TABLE_NAME,
                Arrays.asList("site", "sensor", "temperature"),
                Arrays.asList(TSDataType.STRING, TSDataType.STRING, TSDataType.DOUBLE),
                Arrays.asList(ColumnCategory.TAG, ColumnCategory.ATTRIBUTE, ColumnCategory.FIELD), 2);
        tablet.addTimestamp(0, BASE_MILLIS + 2000L);
        tablet.addValue("site", 0, "north");
        tablet.addValue("sensor", 0, "main");
        tablet.addValue("temperature", 0, 23.5D);
        tablet.addTimestamp(1, BASE_MILLIS + 3000L);
        tablet.addValue("site", 1, "south");
        tablet.addValue("sensor", 1, "main");
        tablet.addValue("temperature", 1, 24.5D);
        tablet.setRowSize(2);

        tableService.insert(tablet);
        IoTDBQueryResult result = tableService.query(
                "SELECT time, site, sensor, temperature FROM " + TABLE_NAME
                        + " WHERE time >= " + (BASE_MILLIS + 2000L)
                        + " AND time <= " + (BASE_MILLIS + 3000L));

        assertEquals(Arrays.asList("time", "site", "sensor", "temperature"), result.getColumnNames());
        assertEquals(2, result.getRows().size());
        int timeIndex = exactColumn(result.getColumnNames(), "time");
        IoTDBRow first = rowWithValue(result, timeIndex, BASE_MILLIS + 2000L);
        IoTDBRow second = rowWithValue(result, timeIndex, BASE_MILLIS + 3000L);
        assertEquals(Arrays.asList(BASE_MILLIS + 2000L, "north", "main", 23.5D), first.getValues());
        assertEquals(BASE_MILLIS + 2000L, first.getTimestamp());
        assertEquals(Arrays.asList(BASE_MILLIS + 3000L, "south", "main", 24.5D), second.getValues());
        assertEquals(BASE_MILLIS + 3000L, second.getTimestamp());
    }

    @Test
    void tableModelResolvesAnAliasedTimeColumn() {
        Tablet tablet = new Tablet(TABLE_NAME,
                Arrays.asList("site", "sensor", "temperature"),
                Arrays.asList(TSDataType.STRING, TSDataType.STRING, TSDataType.DOUBLE),
                Arrays.asList(ColumnCategory.TAG, ColumnCategory.ATTRIBUTE, ColumnCategory.FIELD), 1);
        tablet.addTimestamp(0, BASE_MILLIS + 4000L);
        tablet.addValue("site", 0, "east");
        tablet.addValue("sensor", 0, "main");
        tablet.addValue("temperature", 0, 25.5D);
        tablet.setRowSize(1);
        tableService.insert(tablet);

        IoTDBQueryResult result = tableService.query(
                "SELECT time AS ts, site, sensor, temperature FROM " + TABLE_NAME);

        assertEquals(Arrays.asList("ts", "site", "sensor", "temperature"), result.getColumnNames());
        int tsIndex = exactColumn(result.getColumnNames(), "ts");
        IoTDBRow row = rowWithValue(result, tsIndex, BASE_MILLIS + 4000L);
        assertEquals(BASE_MILLIS + 4000L, row.getTimestamp());
        assertEquals(Arrays.asList(BASE_MILLIS + 4000L, "east", "main", 25.5D), row.getValues());
    }

    @Test
    void metadataQueryReturnsAlignedRowsWithoutTimeColumn() {
        IoTDBQueryResult result = tableService.query("SHOW TABLES");

        int tableNameIndex = exactColumn(result.getColumnNames(), "TableName");
        assertEquals(1, result.getRows().size());
        assertEquals(TABLE_NAME, result.getRows().get(0).getValues().get(tableNameIndex));
        assertEquals(result.getColumnNames().size(), result.getRows().get(0).getValues().size());
        assertEquals(0L, result.getRows().get(0).getTimestamp());
    }

    private static void createTableDatabase() throws Exception {
        ITableSession session = new TableSessionBuilder()
                .nodeUrls(Collections.singletonList(nodeUrl()))
                .username("root")
                .password("root")
                .build();
        try {
            session.executeNonQueryStatement("CREATE DATABASE " + TABLE_DATABASE);
        } finally {
            session.close();
        }
    }

    private static String nodeUrl() {
        return IOTDB.getHost() + ":" + IOTDB.getMappedPort(THRIFT_PORT);
    }

    private static int exactColumn(List<String> columns, String expected) {
        for (int i = 0; i < columns.size(); i++) {
            if (expected.equalsIgnoreCase(columns.get(i))) {
                return i;
            }
        }
        throw new AssertionError("Column not found: " + expected + " in " + columns);
    }

    private static int suffixColumn(List<String> columns, String suffix) {
        List<String> matches = new ArrayList<String>();
        for (String column : columns) {
            if (column.endsWith(suffix)) {
                matches.add(column);
            }
        }
        if (matches.isEmpty()) {
            throw new AssertionError("Column ending with " + suffix + " not found in " + columns);
        }
        return columns.indexOf(matches.get(0));
    }

    private static IoTDBRow rowWithValue(IoTDBQueryResult result, int valueIndex, Object expected) {
        for (IoTDBRow row : result.getRows()) {
            if (expected.equals(row.getValues().get(valueIndex))) {
                return row;
            }
        }
        throw new AssertionError("Row value not found: " + expected + " in " + result.getRows());
    }

    private static String startupCommand() {
        return "set -e; "
                + "set_property() { key=\"$1\"; value=\"$2\"; file=\"$3\"; "
                + "sed -i \"/^${key}=/d\" \"$file\"; "
                + "printf '%s=%s\\n' \"$key\" \"$value\" >> \"$file\"; }; "
                + "set_property MEMORY_SIZE 768M /iotdb/conf/datanode-env.sh; "
                + "set_property dn_rpc_address 0.0.0.0 /iotdb/conf/iotdb-system.properties; "
                + "exec /iotdb/sbin/entrypoint.sh all";
    }
}
