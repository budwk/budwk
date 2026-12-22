package com.budwk.starter.iotdb;

import com.budwk.starter.iotdb.testapp.IoTDBStarterConsumer;
import org.junit.jupiter.api.Test;
import org.nutz.boot.NbApp;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IoTDBStarterDiscoveryTest {
    private static final String TEST_APP_PACKAGE = "com.budwk.starter.iotdb.testapp";

    @Test
    void nutzBootDiscoversStarterAndRegistersInjectedServices() throws Exception {
        String[] properties = {
                "nutz.application.name",
                "iotdb.enable",
                "iotdb.node-urls",
                "iotdb.tree.enable",
                "iotdb.table.enable",
                "iotdb.table.database"
        };
        Map<String, String> previous = new HashMap<String, String>();
        for (String property : properties) {
            previous.put(property, System.getProperty(property));
        }
        System.setProperty("nutz.application.name", "iotdb-starter-discovery-test");
        System.setProperty("iotdb.enable", "true");
        System.setProperty("iotdb.node-urls", "127.0.0.1:1");
        System.setProperty("iotdb.tree.enable", "true");
        System.setProperty("iotdb.table.enable", "true");
        System.setProperty("iotdb.table.database", "budwk");

        NbApp app = null;
        try {
            app = new NbApp(IoTDBStarterDiscoveryTest.class);
            app.setArgs(new String[0]);
            app.setMainPackage(TEST_APP_PACKAGE);
            app.prepare();

            assertTrue(app.getStarterClasses().contains(IoTDBStarter.class));
            assertTrue(app.getAppContext().getStarters().stream()
                    .anyMatch(IoTDBStarter.class::isInstance));
            IoTDBStarterConsumer consumer = app.getAppContext().getIoc()
                    .get(IoTDBStarterConsumer.class);
            assertNotNull(consumer);
            assertNotNull(consumer.getTreeService());
            assertNotNull(consumer.getTableService());
        } finally {
            if (app != null && app.getAppContext().getIoc() != null) {
                app.getAppContext().depose();
            }
            for (String property : properties) {
                String oldValue = previous.get(property);
                if (oldValue == null) {
                    System.clearProperty(property);
                } else {
                    System.setProperty(property, oldValue);
                }
            }
        }
    }
}
