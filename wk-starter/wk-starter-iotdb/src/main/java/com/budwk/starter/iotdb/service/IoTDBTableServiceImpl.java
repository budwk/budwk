package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.IoTDBException;
import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import org.apache.iotdb.isession.ITableSession;
import org.apache.iotdb.isession.SessionDataSet;
import org.apache.iotdb.isession.pool.ITableSessionPool;
import org.apache.iotdb.rpc.IoTDBConnectionException;
import org.apache.iotdb.rpc.StatementExecutionException;
import org.apache.tsfile.write.record.Tablet;

/**
 * Table 模型服务实现，依赖 IoTDB TableSessionPool。
 */
public class IoTDBTableServiceImpl implements IoTDBTableService {
    private final ITableSessionPool sessionPool;

    public IoTDBTableServiceImpl(ITableSessionPool sessionPool) {
        if (sessionPool == null) {
            throw new IllegalArgumentException("sessionPool must not be null");
        }
        this.sessionPool = sessionPool;
    }

    @Override
    public void execute(String sql) {
        requireSql(sql);
        try (ITableSession session = sessionPool.getSession()) {
            session.executeNonQueryStatement(sql);
        } catch (IoTDBConnectionException | StatementExecutionException e) {
            throw new IoTDBException("IoTDB statement execution failed", e);
        }
    }

    @Override
    public IoTDBQueryResult query(String sql) {
        requireSql(sql);
        try (ITableSession session = sessionPool.getSession();
             SessionDataSet dataSet = session.executeQueryStatement(sql)) {
            IoTDBResultBuilder builder = new IoTDBResultBuilder(
                    dataSet.getColumnNames(), dataSet.getColumnTypes(), true);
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
        try (ITableSession session = sessionPool.getSession()) {
            session.insert(tablet);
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
