package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.IoTDBException;
import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import org.apache.iotdb.isession.pool.ISessionPool;
import org.apache.iotdb.isession.pool.SessionDataSetWrapper;
import org.apache.iotdb.rpc.IoTDBConnectionException;
import org.apache.iotdb.rpc.StatementExecutionException;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.read.common.Field;
import org.apache.tsfile.read.common.RowRecord;
import org.apache.tsfile.write.record.Tablet;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IoTDBTreeServiceImplTest {

    @Test
    void executeDelegatesToTheSessionPool() throws Exception {
        ISessionPool pool = mock(ISessionPool.class);
        IoTDBTreeServiceImpl service = new IoTDBTreeServiceImpl(pool);

        service.execute("CREATE DATABASE root.demo");

        verify(pool).executeNonQueryStatement("CREATE DATABASE root.demo");
    }

    @Test
    void insertDelegatesToTheSessionPool() throws Exception {
        ISessionPool pool = mock(ISessionPool.class);
        Tablet tablet = mock(Tablet.class);
        IoTDBTreeServiceImpl service = new IoTDBTreeServiceImpl(pool);

        service.insert(tablet);

        verify(pool).insertTablet(tablet);
    }

    @Test
    void queryMapsRowsAndClosesTheResultSet() throws Exception {
        ISessionPool pool = mock(ISessionPool.class);
        SessionDataSetWrapper dataSet = mock(SessionDataSetWrapper.class);
        IoTDBTreeServiceImpl service = new IoTDBTreeServiceImpl(pool);
        String sql = "SELECT * FROM root.demo.device";
        List<Field> fields = Collections.singletonList(intField(7));
        when(pool.executeQueryStatement(sql)).thenReturn(dataSet);
        when(dataSet.getColumnNames()).thenReturn(Arrays.asList("Time", "root.demo.device.s1"));
        when(dataSet.getColumnTypes()).thenReturn(Arrays.asList("INT64", "INT32"));
        when(dataSet.hasNext()).thenReturn(true, false);
        when(dataSet.next()).thenReturn(new RowRecord(1234L, fields));

        IoTDBQueryResult result = service.query(sql);

        assertEquals(Arrays.asList("Time", "root.demo.device.s1"), result.getColumnNames());
        assertEquals(1, result.getRows().size());
        assertEquals(1234L, result.getRows().get(0).getTimestamp());
        assertEquals(Arrays.asList(1234L, 7), result.getRows().get(0).getValues());
        verify(dataSet).close();
    }

    @Test
    void queryClosesTheResultSetWhenReadingFails() throws Exception {
        ISessionPool pool = mock(ISessionPool.class);
        SessionDataSetWrapper dataSet = mock(SessionDataSetWrapper.class);
        IoTDBTreeServiceImpl service = new IoTDBTreeServiceImpl(pool);
        String sql = "SELECT * FROM root.demo.device";
        StatementExecutionException failure = new StatementExecutionException("read failed");
        when(pool.executeQueryStatement(sql)).thenReturn(dataSet);
        when(dataSet.getColumnNames()).thenReturn(Collections.singletonList("Time"));
        when(dataSet.getColumnTypes()).thenReturn(Collections.singletonList("INT64"));
        when(dataSet.hasNext()).thenReturn(true);
        when(dataSet.next()).thenThrow(failure);

        IoTDBException error = assertThrows(IoTDBException.class, () -> service.query(sql));

        assertSame(failure, error.getCause());
        verify(dataSet).close();
    }

    @Test
    void wrapsConnectionAndStatementFailures() throws Exception {
        ISessionPool pool = mock(ISessionPool.class);
        IoTDBTreeServiceImpl service = new IoTDBTreeServiceImpl(pool);
        IoTDBConnectionException failure = new IoTDBConnectionException("connection lost");
        doThrow(failure).when(pool).executeNonQueryStatement("CREATE DATABASE root.demo");
        when(pool.executeQueryStatement("SELECT * FROM root.demo.device")).thenThrow(failure);

        IoTDBException error = assertThrows(IoTDBException.class,
                () -> service.execute("CREATE DATABASE root.demo"));

        assertSame(failure, error.getCause());
        IoTDBException queryError = assertThrows(IoTDBException.class,
                () -> service.query("SELECT * FROM root.demo.device"));
        assertSame(failure, queryError.getCause());
    }

    @Test
    void rejectsBlankSqlAndNullTablet() {
        ISessionPool pool = mock(ISessionPool.class);
        IoTDBTreeServiceImpl service = new IoTDBTreeServiceImpl(pool);

        assertThrows(IllegalArgumentException.class, () -> service.execute(" "));
        assertThrows(IllegalArgumentException.class, () -> service.query(null));
        assertThrows(IllegalArgumentException.class, () -> service.insert(null));

        verifyNoInteractions(pool);
    }

    private static Field intField(int value) {
        Field field = new Field(TSDataType.INT32);
        field.setIntV(value);
        return field;
    }
}
