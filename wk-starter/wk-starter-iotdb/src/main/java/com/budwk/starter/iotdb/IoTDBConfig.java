package com.budwk.starter.iotdb;

import org.apache.iotdb.isession.SessionConfig;
import org.nutz.ioc.impl.PropertiesProxy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * IoTDB Starter 的配置校验与模型开关。
 */
final class IoTDBConfig {
    private final List<String> nodeUrls;
    private final String username;
    private final String password;
    private final boolean treeEnabled;
    private final boolean tableEnabled;
    private final String tableDatabase;
    private final int maxSize;
    private final long queryTimeoutInMs;

    private IoTDBConfig(List<String> nodeUrls, String username, String password,
                        boolean treeEnabled, boolean tableEnabled, String tableDatabase,
                        int maxSize, long queryTimeoutInMs) {
        this.nodeUrls = nodeUrls;
        this.username = username;
        this.password = password;
        this.treeEnabled = treeEnabled;
        this.tableEnabled = tableEnabled;
        this.tableDatabase = tableDatabase;
        this.maxSize = maxSize;
        this.queryTimeoutInMs = queryTimeoutInMs;
    }

    static IoTDBConfig from(PropertiesProxy conf) {
        boolean treeEnabled = conf.getBoolean(IoTDBStarter.PROP_TREE_ENABLE, false);
        boolean tableEnabled = conf.getBoolean(IoTDBStarter.PROP_TABLE_ENABLE, false);
        if (!treeEnabled && !tableEnabled) {
            throw new IllegalArgumentException(
                    "iotdb.tree.enable or iotdb.table.enable must be true when iotdb.enable is true");
        }

        List<String> nodeUrls = parseNodeUrls(conf.get(IoTDBStarter.PROP_NODE_URLS, ""));
        String username = conf.get(IoTDBStarter.PROP_USERNAME, SessionConfig.DEFAULT_USER);
        String password = conf.get(IoTDBStarter.PROP_PASSWORD, SessionConfig.DEFAULT_PASSWORD);
        int maxSize = conf.getInt(IoTDBStarter.PROP_POOL_MAX_SIZE,
                SessionConfig.DEFAULT_SESSION_POOL_MAX_SIZE);
        if (maxSize < 1) {
            throw new IllegalArgumentException("iotdb.pool.max-size must be greater than 0");
        }
        long queryTimeoutInMs = conf.getLong(IoTDBStarter.PROP_QUERY_TIMEOUT_MS,
                SessionConfig.DEFAULT_QUERY_TIME_OUT);

        String tableDatabase = null;
        if (tableEnabled) {
            tableDatabase = conf.get(IoTDBStarter.PROP_TABLE_DATABASE, "");
            if (tableDatabase == null || tableDatabase.trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "iotdb.table.database is required when iotdb.table.enable is true");
            }
            tableDatabase = tableDatabase.trim();
        }

        return new IoTDBConfig(Collections.unmodifiableList(nodeUrls), username, password,
                treeEnabled, tableEnabled, tableDatabase, maxSize, queryTimeoutInMs);
    }

    private static List<String> parseNodeUrls(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "iotdb.node-urls must contain at least one host:port endpoint");
        }
        String[] parts = raw.split("[;,]", -1);
        List<String> urls = new ArrayList<String>(parts.length);
        for (String part : parts) {
            String url = part.trim();
            if (url.isEmpty()) {
                throw new IllegalArgumentException("iotdb.node-urls contains an empty endpoint");
            }
            urls.add(url);
        }
        return urls;
    }

    List<String> getNodeUrls() {
        return nodeUrls;
    }

    String getUsername() {
        return username;
    }

    String getPassword() {
        return password;
    }

    boolean isTreeEnabled() {
        return treeEnabled;
    }

    boolean isTableEnabled() {
        return tableEnabled;
    }

    String getTableDatabase() {
        return tableDatabase;
    }

    int getMaxSize() {
        return maxSize;
    }

    long getQueryTimeoutInMs() {
        return queryTimeoutInMs;
    }
}
