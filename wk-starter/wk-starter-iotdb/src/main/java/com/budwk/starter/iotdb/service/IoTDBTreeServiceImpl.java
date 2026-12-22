package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.IoTDBException;
import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import org.apache.iotdb.isession.pool.ISessionPool;
import org.apache.iotdb.isession.pool.SessionDataSetWrapper;
import org.apache.iotdb.rpc.IoTDBConnectionException;
import org.apache.iotdb.rpc.StatementExecutionException;
import org.apache.tsfile.write.record.Tablet;

/**
 * Tree 模型服务实现，依赖 IoTDB 原生 SessionPool。
 */
public class IoTDBTreeServiceImpl implements IoTDBTreeService {
    private final ISessionPool sessionPool;

    public IoTDBTreeServiceImpl(ISessionPool sessionPool) {
        if (sessionPool == null) {
            throw new IllegalArgumentException("sessionPool must not be null");
        }
        this.sessionPool = sessionPool;
    }

    @Override
    public void execute(String sql) {
        requireSql(sql);
        try {
            sessionPool.executeNonQueryStatement(sql);
        } catch (IoTDBConnectionException | StatementExecutionException e) {
            throw new IoTDBException("IoTDB statement execution failed", e);
        }
    }

    @Override
    public IoTDBQueryResult query(String sql) {
        requireSql(sql);
        try (SessionDataSetWrapper dataSet = sessionPool.executeQueryStatement(sql)) {
            IoTDBResultBuilder builder = new IoTDBResultBuilder(
                    dataSet.getColumnNames(), dataSet.getColumnTypes());
            while (dataSet.hasNext()) {
                builder.addRow(dataSet.next());
            }
            return builder.build();
        } catch (IoTDBConnectionException | StatementExecutionException e) {
            throw new IoTDBException("IoTDB query failed", e);
        }
    }

    @Override
    public void insert(Tablet tablet) {
        requireTablet(tablet);
        try {
            sessionPool.insertTablet(tablet);
        } catch (IoTDBConnectionException | StatementExecutionException e) {
            throw new IoTDBException("IoTDB tablet insert failed", e);
        }
    }

    private static void requireSql(String sql) {
        if (sql == null || sql.trim().isEmpty()) {
            throw new IllegalArgumentException("sql must not be blank");
        }
    }

    private static void requireTablet(Tablet tablet) {
        if (tablet == null) {
            throw new IllegalArgumentException("tablet must not be null");
        }
    }
}
