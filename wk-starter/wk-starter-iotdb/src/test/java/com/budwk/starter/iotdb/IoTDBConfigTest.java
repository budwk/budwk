package com.budwk.starter.iotdb;

import org.junit.jupiter.api.Test;
import org.nutz.ioc.impl.PropertiesProxy;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IoTDBConfigTest {

    @Test
    void parsesBothModelsAndOfficialDefaults() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667, 127.0.0.1:6668");
        conf.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_TABLE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_TABLE_DATABASE, " budwk ");

        IoTDBConfig config = IoTDBConfig.from(conf);

        assertTrue(config.isTreeEnabled());
        assertTrue(config.isTableEnabled());
        assertEquals(Arrays.asList("127.0.0.1:6667", "127.0.0.1:6668"), config.getNodeUrls());
        assertEquals("root", config.getUsername());
        assertEquals("root", config.getPassword());
        assertEquals("budwk", config.getTableDatabase());
        assertEquals(5, config.getMaxSize());
        assertEquals(60000L, config.getQueryTimeoutInMs());
    }

    @Test
    void splitsNodeUrlsOnCommaAndSemicolon() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, " host-a:6667 ; host-b:6667,host-c:6667 ");
        conf.set(IoTDBStarter.PROP_TREE_ENABLE, "true");

        IoTDBConfig config = IoTDBConfig.from(conf);

        assertEquals(Arrays.asList("host-a:6667", "host-b:6667", "host-c:6667"), config.getNodeUrls());
        assertTrue(config.isTreeEnabled());
        assertFalse(config.isTableEnabled());
        assertNull(config.getTableDatabase());
    }

    @Test
    void readsCustomPoolAndQuerySettings() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, "10.0.0.1:6667");
        conf.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_USERNAME, "reader");
        conf.set(IoTDBStarter.PROP_PASSWORD, "secret");
        conf.set(IoTDBStarter.PROP_POOL_MAX_SIZE, "12");
        conf.set(IoTDBStarter.PROP_QUERY_TIMEOUT_MS, "1500");

        IoTDBConfig config = IoTDBConfig.from(conf);

        assertEquals("reader", config.getUsername());
        assertEquals("secret", config.getPassword());
        assertEquals(12, config.getMaxSize());
        assertEquals(1500L, config.getQueryTimeoutInMs());
    }

    @Test
    void rejectsConfigurationWithoutEnabledModel() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> IoTDBConfig.from(conf));

        assertTrue(error.getMessage().contains("iotdb.tree.enable"));
        assertTrue(error.getMessage().contains("iotdb.table.enable"));
    }

    @Test
    void rejectsMissingOrEmptyNodeUrls() {
        PropertiesProxy missing = new PropertiesProxy();
        missing.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        IllegalArgumentException missingError = assertThrows(IllegalArgumentException.class,
                () -> IoTDBConfig.from(missing));
        assertTrue(missingError.getMessage().contains("iotdb.node-urls"));

        PropertiesProxy empty = new PropertiesProxy();
        empty.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        empty.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667,");
        IllegalArgumentException emptyError = assertThrows(IllegalArgumentException.class,
                () -> IoTDBConfig.from(empty));
        assertTrue(emptyError.getMessage().contains("empty endpoint"));
    }

    @Test
    void rejectsTableModelWithoutDatabase() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667");
        conf.set(IoTDBStarter.PROP_TABLE_ENABLE, "true");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> IoTDBConfig.from(conf));

        assertTrue(error.getMessage().contains("iotdb.table.database"));
    }

    @Test
    void rejectsNonPositivePoolSize() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667");
        conf.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_POOL_MAX_SIZE, "0");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> IoTDBConfig.from(conf));

        assertTrue(error.getMessage().contains("iotdb.pool.max-size"));
    }

    @Test
    void keepsOnlyTheDatabasesOfEnabledModels() {
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667");
        conf.set(IoTDBStarter.PROP_TREE_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_TABLE_DATABASE, "must-be-ignored");

        IoTDBConfig config = IoTDBConfig.from(conf);
        List<String> nodeUrls = config.getNodeUrls();

        assertTrue(config.isTreeEnabled());
        assertFalse(config.isTableEnabled());
        assertNull(config.getTableDatabase());
        assertEquals(Arrays.asList("127.0.0.1:6667"), nodeUrls);
    }
}
