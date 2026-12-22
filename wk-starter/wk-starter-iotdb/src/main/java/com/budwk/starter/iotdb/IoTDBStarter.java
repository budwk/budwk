package com.budwk.starter.iotdb;

import com.budwk.starter.iotdb.service.IoTDBTableServiceImpl;
import com.budwk.starter.iotdb.service.IoTDBTreeServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.apache.iotdb.isession.pool.ISessionPool;
import org.apache.iotdb.isession.pool.ITableSessionPool;
import org.apache.iotdb.session.pool.SessionPool;
import org.apache.iotdb.session.pool.TableSessionPoolBuilder;
import org.nutz.boot.annotation.PropDoc;
import org.nutz.ioc.Ioc;
import org.nutz.ioc.impl.PropertiesProxy;
import org.nutz.ioc.loader.annotation.Inject;
import org.nutz.ioc.loader.annotation.IocBean;

/**
 * Apache IoTDB 连接 Starter，可独立启用 Tree 和 Table 两个模型。
 */
@IocBean(create = "init", depose = "close")
@Slf4j
public class IoTDBStarter {
    protected static final String PRE = "iotdb.";

    @PropDoc(value = "是否启用 Apache IoTDB", defaultValue = "false", type = "boolean")
    public static final String PROP_ENABLE = PRE + "enable";

    @PropDoc(value = "IoTDB 节点地址，多个节点用逗号或分号分隔", defaultValue = "")
    public static final String PROP_NODE_URLS = PRE + "node-urls";

    @PropDoc(value = "IoTDB 用户名", defaultValue = "root")
    public static final String PROP_USERNAME = PRE + "username";

    @PropDoc(value = "IoTDB 密码", defaultValue = "root")
    public static final String PROP_PASSWORD = PRE + "password";

    @PropDoc(value = "连接池大小，Tree 和 Table 各自使用此大小", defaultValue = "5", type = "integer")
    public static final String PROP_POOL_MAX_SIZE = PRE + "pool.max-size";

    @PropDoc(value = "查询超时，单位毫秒", defaultValue = "60000", type = "long")
    public static final String PROP_QUERY_TIMEOUT_MS = PRE + "query-timeout-ms";

    @PropDoc(value = "是否启用 Tree 模型", defaultValue = "false", type = "boolean")
    public static final String PROP_TREE_ENABLE = PRE + "tree.enable";

    @PropDoc(value = "是否启用 Table 模型", defaultValue = "false", type = "boolean")
    public static final String PROP_TABLE_ENABLE = PRE + "table.enable";

    @PropDoc(value = "Table 模型使用的 database，启用 Table 模型时必填", defaultValue = "")
    public static final String PROP_TABLE_DATABASE = PRE + "table.database";

    public static final String BEAN_TREE_SESSION_POOL = "iotdbTreeSessionPool";
    public static final String BEAN_TABLE_SESSION_POOL = "iotdbTableSessionPool";
    public static final String BEAN_TREE_SERVICE = "iotdbTreeService";
    public static final String BEAN_TABLE_SERVICE = "iotdbTableService";

    @Inject
    protected PropertiesProxy conf;

    @Inject("refer:$ioc")
    protected Ioc ioc;

    protected ISessionPool treeSessionPool;
    protected ITableSessionPool tableSessionPool;

    public void init() {
        if (!conf.getBoolean(PROP_ENABLE, false)) {
            return;
        }
        IoTDBConfig config = IoTDBConfig.from(conf);
        ISessionPool newTreePool = null;
        ITableSessionPool newTablePool = null;
        try {
            if (config.isTreeEnabled()) {
                newTreePool = buildTreePool(config);
            }
            if (config.isTableEnabled()) {
                newTablePool = buildTablePool(config);
            }
        } catch (RuntimeException e) {
            closePool(newTreePool, "tree");
            closePool(newTablePool, "table");
            throw e;
        }

        treeSessionPool = newTreePool;
        tableSessionPool = newTablePool;
        try {
            if (newTreePool != null) {
                ioc.addBean(BEAN_TREE_SESSION_POOL, newTreePool);
                ioc.addBean(BEAN_TREE_SERVICE, new IoTDBTreeServiceImpl(newTreePool));
            }
            if (newTablePool != null) {
                ioc.addBean(BEAN_TABLE_SESSION_POOL, newTablePool);
                ioc.addBean(BEAN_TABLE_SERVICE, new IoTDBTableServiceImpl(newTablePool));
            }
        } catch (RuntimeException e) {
            close();
            throw e;
        }
        log.info("IoTDB starter loaded: tree={}, table={}", newTreePool != null, newTablePool != null);
    }

    private ISessionPool buildTreePool(IoTDBConfig config) {
        return new SessionPool.Builder()
                .nodeUrls(config.getNodeUrls())
                .user(config.getUsername())
                .password(config.getPassword())
                .maxSize(config.getMaxSize())
                .queryTimeoutInMs(config.getQueryTimeoutInMs())
                .build();
    }

    private ITableSessionPool buildTablePool(IoTDBConfig config) {
        return new TableSessionPoolBuilder()
                .nodeUrls(config.getNodeUrls())
                .user(config.getUsername())
                .password(config.getPassword())
                .maxSize(config.getMaxSize())
                .queryTimeoutInMs(config.getQueryTimeoutInMs())
                .database(config.getTableDatabase())
                .build();
    }

    public void close() {
        ISessionPool tree = treeSessionPool;
        ITableSessionPool table = tableSessionPool;
        treeSessionPool = null;
        tableSessionPool = null;
        closePool(tree, "tree");
        closePool(table, "table");
    }

    private void closePool(ISessionPool pool, String model) {
        if (pool == null) {
            return;
        }
        try {
            pool.close();
        } catch (RuntimeException e) {
            log.warn("Failed to close IoTDB {} session pool", model, e);
        }
    }

    private void closePool(ITableSessionPool pool, String model) {
        if (pool == null) {
            return;
        }
        try {
            pool.close();
        } catch (RuntimeException e) {
            log.warn("Failed to close IoTDB {} session pool", model, e);
        }
    }
}
