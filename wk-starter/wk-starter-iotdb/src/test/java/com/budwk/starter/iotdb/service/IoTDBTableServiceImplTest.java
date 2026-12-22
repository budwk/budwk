package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.IoTDBException;
import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import org.apache.iotdb.isession.ITableSession;
import org.apache.iotdb.isession.SessionDataSet;
import org.apache.iotdb.isession.pool.ITableSessionPool;
import org.apache.iotdb.rpc.IoTDBConnectionException;
import org.apache.iotdb.rpc.StatementExecutionException;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.read.common.Field;
import org.apache.tsfile.read.common.RowRecord;
import org.apache.tsfile.write.record.Tablet;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IoTDBTableServiceImplTest {

    @Test
    void executeClosesTheSession() throws Exception {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        ITableSession session = mock(ITableSession.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);
        when(pool.getSession()).thenReturn(session);

        service.execute("CREATE TABLE readings (site STRING TAG, v DOUBLE FIELD)");

        verify(session).executeNonQueryStatement("CREATE TABLE readings (site STRING TAG, v DOUBLE FIELD)");
        verify(session).close();
    }

    @Test
    void insertClosesTheSession() throws Exception {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        ITableSession session = mock(ITableSession.class);
        Tablet tablet = mock(Tablet.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);
        when(pool.getSession()).thenReturn(session);

        service.insert(tablet);

        verify(session).insert(tablet);
        verify(session).close();
    }

    @Test
    void queryMapsRowsAndClosesBothDataSetAndSession() throws Exception {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        ITableSession session = mock(ITableSession.class);
        SessionDataSet dataSet = mock(SessionDataSet.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);
        String sql = "SELECT time, site, v FROM readings";
        when(pool.getSession()).thenReturn(session);
        when(session.executeQueryStatement(sql)).thenReturn(dataSet);
        when(dataSet.getColumnNames()).thenReturn(Arrays.asList("time", "site", "v"));
        when(dataSet.getColumnTypes()).thenReturn(Arrays.asList("TIMESTAMP", "STRING", "DOUBLE"));
        when(dataSet.hasNext()).thenReturn(true, false);
        RowRecord row = new RowRecord(0L, Arrays.asList(
                timestampField(1234L), stringField("north"), doubleField(21.5D)));
        when(dataSet.next()).thenReturn(row);

        IoTDBQueryResult result = service.query(sql);

        assertEquals(Arrays.asList("time", "site", "v"), result.getColumnNames());
        assertEquals(1, result.getRows().size());
        assertEquals(Arrays.asList(1234L, "north", 21.5D), result.getRows().get(0).getValues());
        verify(dataSet).close();
        verify(session).close();
    }

    @Test
    void queryClosesTheSessionWhenTheQueryFails() throws Exception {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        ITableSession session = mock(ITableSession.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);
        String sql = "SELECT * FROM readings";
        StatementExecutionException failure = new StatementExecutionException("query failed");
        when(pool.getSession()).thenReturn(session);
        when(session.executeQueryStatement(sql)).thenThrow(failure);

        IoTDBException error = assertThrows(IoTDBException.class, () -> service.query(sql));

        assertSame(failure, error.getCause());
        verify(session).close();
    }

    @Test
    void wrapsSessionAcquisitionFailure() throws Exception {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);
        IoTDBConnectionException failure = new IoTDBConnectionException("connection lost");
        when(pool.getSession()).thenThrow(failure);

        IoTDBException error = assertThrows(IoTDBException.class,
                () -> service.execute("CREATE TABLE readings (site STRING TAG, v DOUBLE FIELD)"));

        assertSame(failure, error.getCause());
    }

    @Test
    void wrapsInsertFailure() throws Exception {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        ITableSession session = mock(ITableSession.class);
        Tablet tablet = mock(Tablet.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);
        StatementExecutionException failure = new StatementExecutionException("write failed");
        when(pool.getSession()).thenReturn(session);
        doThrow(failure).when(session).insert(tablet);

        IoTDBException error = assertThrows(IoTDBException.class, () -> service.insert(tablet));

        assertSame(failure, error.getCause());
        verify(session).close();
    }

    @Test
    void rejectsBlankSqlAndNullTablet() {
        ITableSessionPool pool = mock(ITableSessionPool.class);
        IoTDBTableServiceImpl service = new IoTDBTableServiceImpl(pool);

        assertThrows(IllegalArgumentException.class, () -> service.execute(""));
        assertThrows(IllegalArgumentException.class, () -> service.query(" "));
        assertThrows(IllegalArgumentException.class, () -> service.insert(null));

        verifyNoInteractions(pool);
    }

    private static Field timestampField(long value) {
        Field field = new Field(TSDataType.TIMESTAMP);
        field.setLongV(value);
        return field;
    }

    private static Field stringField(String value) {
        Field field = new Field(TSDataType.STRING);
        field.setBinaryV(new org.apache.tsfile.utils.Binary(value.getBytes(StandardCharsets.UTF_8)));
        return field;
    }

    private static Field doubleField(double value) {
        Field field = new Field(TSDataType.DOUBLE);
        field.setDoubleV(value);
        return field;
    }
}
