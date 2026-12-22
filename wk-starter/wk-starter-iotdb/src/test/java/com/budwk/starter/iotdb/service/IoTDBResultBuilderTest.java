package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import com.budwk.starter.iotdb.dto.IoTDBRow;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.read.common.Field;
import org.apache.tsfile.read.common.RowRecord;
import org.apache.tsfile.utils.Binary;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IoTDBResultBuilderTest {

    @Test
    void convertsSupportedFieldTypes() {
        assertEquals(Boolean.TRUE, IoTDBResultBuilder.toJavaValue(field(TSDataType.BOOLEAN, true)));
        assertEquals(42, IoTDBResultBuilder.toJavaValue(field(TSDataType.INT32, 42)));
        assertEquals(4_000_000_000L,
                IoTDBResultBuilder.toJavaValue(field(TSDataType.INT64, 4_000_000_000L)));
        assertEquals(1_700_000_000_000L,
                IoTDBResultBuilder.toJavaValue(field(TSDataType.TIMESTAMP, 1_700_000_000_000L)));
        assertEquals(1.5F, IoTDBResultBuilder.toJavaValue(field(TSDataType.FLOAT, 1.5F)));
        assertEquals(2.25D, IoTDBResultBuilder.toJavaValue(field(TSDataType.DOUBLE, 2.25D)));
        assertEquals("text", IoTDBResultBuilder.toJavaValue(field(TSDataType.TEXT, "text")));
        assertEquals("string", IoTDBResultBuilder.toJavaValue(field(TSDataType.STRING, "string")));
        assertArrayEquals(new byte[]{1, 2, 3},
                (byte[]) IoTDBResultBuilder.toJavaValue(field(TSDataType.BLOB, new byte[]{1, 2, 3})));
    }

    @Test
    void convertsDateFields() {
        Field date = mock(Field.class);
        when(date.getDataType()).thenReturn(TSDataType.DATE);
        when(date.getDateV()).thenReturn(LocalDate.of(2024, 3, 1));

        assertEquals(LocalDate.of(2024, 3, 1), IoTDBResultBuilder.toJavaValue(date));
    }

    @Test
    void mapsMissingAndNullTypedFieldsToNull() {
        assertNull(IoTDBResultBuilder.toJavaValue(null));
        Field untyped = mock(Field.class);
        when(untyped.getDataType()).thenReturn(null);
        assertNull(IoTDBResultBuilder.toJavaValue(untyped));
    }

    @Test
    void injectsRowTimestampWhenTreeResultOmitsTimeFromFields() {
        List<Field> fields = Collections.singletonList(field(TSDataType.INT32, 7));
        RowRecord row = new RowRecord(1234L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("Time", "root.s1"), Arrays.asList("INT64", "INT32"));

        builder.addRow(row);
        IoTDBQueryResult result = builder.build();

        assertEquals(Arrays.asList("Time", "root.s1"), result.getColumnNames());
        assertEquals(Arrays.asList("INT64", "INT32"), result.getColumnTypes());
        assertEquals(1, result.getRows().size());
        IoTDBRow resultRow = result.getRows().get(0);
        assertEquals(1234L, resultRow.getTimestamp());
        assertEquals(Arrays.asList(1234L, 7), resultRow.getValues());
    }

    @Test
    void insertsMissingTimeAtItsDeclaredPosition() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.INT32, 7), field(TSDataType.DOUBLE, 1.5D));
        RowRecord row = new RowRecord(1234L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("root.s1", "Time", "root.s2"),
                Arrays.asList("INT32", "INT64", "DOUBLE"));

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(Arrays.asList(7, 1234L, 1.5D), resultRow.getValues());
    }

    @Test
    void keepsTimeColumnWhenResultFieldsAlreadyContainIt() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.TIMESTAMP, 1234L),
                field(TSDataType.STRING, "north"),
                field(TSDataType.DOUBLE, 21.5D));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("time", "site", "temperature"),
                Arrays.asList("TIMESTAMP", "STRING", "DOUBLE"));

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(Arrays.asList(1234L, "north", 21.5D), resultRow.getValues());
        assertEquals(1234L, resultRow.getTimestamp());
    }

    @Test
    void derivesRowTimestampWhenTimeIsNotTheFirstColumn() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.STRING, "north"),
                field(TSDataType.TIMESTAMP, 4321L),
                field(TSDataType.DOUBLE, 21.5D));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("site", "time", "temperature"),
                Arrays.asList("STRING", "TIMESTAMP", "DOUBLE"));

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(4321L, resultRow.getTimestamp());
        assertEquals(Arrays.asList("north", 4321L, 21.5D), resultRow.getValues());
    }

    @Test
    void resolvesAliasedTableTimeColumnFromTheOnlyTimestampColumn() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.STRING, "north"),
                field(TSDataType.TIMESTAMP, 4321L),
                field(TSDataType.DOUBLE, 21.5D));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("site", "ts", "temperature"),
                Arrays.asList("STRING", "TIMESTAMP", "DOUBLE"), true);

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(4321L, resultRow.getTimestamp());
        assertEquals(Arrays.asList("north", 4321L, 21.5D), resultRow.getValues());
    }

    @Test
    void tableModelPrefersNamedTimeWhenSeveralTimestampColumnsExist() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.TIMESTAMP, 111L),
                field(TSDataType.TIMESTAMP, 222L));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("ts", "time"),
                Arrays.asList("TIMESTAMP", "TIMESTAMP"), true);

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(222L, resultRow.getTimestamp());
    }

    @Test
    void tableModelLeavesTimestampUnresolvedWhenTimestampColumnsAreAmbiguous() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.TIMESTAMP, 111L),
                field(TSDataType.TIMESTAMP, 222L));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("ts_a", "ts_b"),
                Arrays.asList("TIMESTAMP", "TIMESTAMP"), true);

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(0L, resultRow.getTimestamp());
        assertEquals(Arrays.asList(111L, 222L), resultRow.getValues());
    }

    @Test
    void tableModelIgnoresNonTimestampColumnNamedTime() {
        List<Field> fields = Collections.singletonList(field(TSDataType.DOUBLE, 21.5D));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Collections.singletonList("time"),
                Collections.singletonList("DOUBLE"), true);

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(0L, resultRow.getTimestamp());
        assertEquals(Collections.singletonList(21.5D), resultRow.getValues());
    }

    @Test
    void doesNotInventTimeForMetadataRows() {
        List<Field> fields = Arrays.asList(
                field(TSDataType.STRING, "database-a"), field(TSDataType.INT32, 1));
        RowRecord row = new RowRecord(0L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("Database", "SchemaReplicationFactor"),
                Arrays.asList("TEXT", "INT32"));

        builder.addRow(row);
        IoTDBQueryResult result = builder.build();

        assertEquals(Arrays.asList("database-a", 1), result.getRows().get(0).getValues());
        assertEquals(2, result.getColumnNames().size());
        assertTrue(result.getRows().get(0).getValues().size() == result.getColumnNames().size());
    }

    @Test
    void preservesNullFieldsInResultRows() {
        List<Field> fields = new ArrayList<Field>();
        fields.add(field(TSDataType.INT32, 7));
        fields.add(null);
        RowRecord row = new RowRecord(1234L, fields);
        IoTDBResultBuilder builder = new IoTDBResultBuilder(
                Arrays.asList("s1", "s2"), Arrays.asList("INT32", "STRING"));

        builder.addRow(row);
        IoTDBRow resultRow = builder.build().getRows().get(0);

        assertEquals(7, resultRow.getValues().get(0));
        assertNull(resultRow.getValues().get(1));
    }

    private static Field field(TSDataType type, Object value) {
        Field field = new Field(type);
        if (value instanceof Boolean) {
            field.setBoolV((Boolean) value);
        } else if (value instanceof Integer) {
            field.setIntV((Integer) value);
        } else if (value instanceof Long) {
            field.setLongV((Long) value);
        } else if (value instanceof Float) {
            field.setFloatV((Float) value);
        } else if (value instanceof Double) {
            field.setDoubleV((Double) value);
        } else if (value instanceof byte[]) {
            field.setBinaryV(new Binary((byte[]) value));
        } else if (value instanceof String) {
            field.setBinaryV(new Binary(((String) value).getBytes(StandardCharsets.UTF_8)));
        }
        return field;
    }
}
