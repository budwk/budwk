package com.budwk.starter.iotdb.testapp;

import com.budwk.starter.iotdb.service.IoTDBTableService;
import com.budwk.starter.iotdb.service.IoTDBTreeService;
import org.nutz.ioc.loader.annotation.Inject;
import org.nutz.ioc.loader.annotation.IocBean;

/**
 * 仅用于验证 NutzBoot 自动发现 Starter 后的按名称注入。
 */
@IocBean
public class IoTDBStarterConsumer {
    @Inject("refer:iotdbTreeService")
    private IoTDBTreeService treeService;

    @Inject("refer:iotdbTableService")
    private IoTDBTableService tableService;

    public IoTDBTreeService getTreeService() {
        return treeService;
    }

    public IoTDBTableService getTableService() {
        return tableService;
    }
}
