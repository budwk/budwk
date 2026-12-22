package com.budwk.starter.iotdb;

import org.junit.jupiter.api.Test;
import org.nutz.ioc.Ioc;
import org.nutz.ioc.impl.PropertiesProxy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class IoTDBStarterTest {

    @Test
    void disabledStarterDoesNotTouchTheContainer() {
        Ioc ioc = mock(Ioc.class);
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_ENABLE, "false");
        IoTDBStarter starter = starter(conf, ioc);

        starter.init();

        verifyNoInteractions(ioc);
        assertDoesNotThrow(starter::close);
    }

    @Test
    void invalidConfigurationFailsBeforeRegisteringBeans() {
        Ioc ioc = mock(Ioc.class);
        PropertiesProxy conf = new PropertiesProxy();
        conf.set(IoTDBStarter.PROP_ENABLE, "true");
        conf.set(IoTDBStarter.PROP_NODE_URLS, "127.0.0.1:6667");
        IoTDBStarter starter = starter(conf, ioc);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, starter::init);

        assertTrue(error.getMessage().contains("iotdb.tree.enable"));
        verifyNoInteractions(ioc);
    }

    @Test
    void closingAnUninitializedStarterIsSafe() {
        IoTDBStarter starter = new IoTDBStarter();

        assertDoesNotThrow(starter::close);
        assertDoesNotThrow(starter::close);
    }

    private static IoTDBStarter starter(PropertiesProxy conf, Ioc ioc) {
        IoTDBStarter starter = new IoTDBStarter();
        starter.conf = conf;
        starter.ioc = ioc;
        return starter;
    }
}
