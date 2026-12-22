package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.IoTDBException;
import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import com.budwk.starter.iotdb.dto.IoTDBRow;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.read.common.Field;
import org.apache.tsfile.read.common.RowRecord;
import org.apache.tsfile.utils.Binary;

import java.util.ArrayList;
import java.util.List;

/**
 * 将 IoTDB 的 RowRecord 转换为稳定的查询结果对象。
 */
final class IoTDBResultBuilder {
    private final List<String> columnNames;
    private final List<String> columnTypes;
    private final List<IoTDBRow> rows = new ArrayList<IoTDBRow>();

    IoTDBResultBuilder(List<String> columnNames, List<String> columnTypes) {
        this.columnNames = columnNames;
        this.columnTypes = columnTypes;
    }

    void addRow(RowRecord row) {
        List<Field> fields = row.getFields();
        int fieldCount = fields == null ? 0 : fields.size();
        List<Object> values = new ArrayList<Object>(Math.max(fieldCount, columnNames == null ? 0 : columnNames.size()));
        if (fields != null) {
            for (Field field : fields) {
                values.add(toJavaValue(field));
            }
        }
        int timeIndex = timeColumnIndex(columnNames);
        if (timeIndex >= 0 && fieldCount + 1 == columnNames.size()) {
            values.add(timeIndex, row.getTimestamp());
        }
        // Table 查询的时间在字段里，Tree 查询通常在 RowRecord.timestamp 里；统一到同一行对象。
        long timestamp = row.getTimestamp();
        if (timeIndex >= 0 && timeIndex < values.size() && values.get(timeIndex) instanceof Number) {
            timestamp = ((Number) values.get(timeIndex)).longValue();
        }
        rows.add(new IoTDBRow(timestamp, values));
    }

    IoTDBQueryResult build() {
        return new IoTDBQueryResult(columnNames, columnTypes, rows);
    }

    static Object toJavaValue(Field field) {
        if (field == null) {
            return null;
        }
        TSDataType type = field.getDataType();
        if (type == null) {
            return null;
        }
        switch (type) {
            case BOOLEAN:
                return field.getBoolV();
            case INT32:
                return field.getIntV();
            case INT64:
            case TIMESTAMP:
                return field.getLongV();
            case FLOAT:
                return field.getFloatV();
            case DOUBLE:
                return field.getDoubleV();
            case TEXT:
            case STRING:
                return field.getStringValue();
            case DATE:
                return field.getDateV();
            case BLOB:
                Binary binary = field.getBinaryV();
                return binary == null ? null : binary.getValues();
            default:
                try {
                    return field.getObjectValue(type);
                } catch (RuntimeException e) {
                    throw new IoTDBException("Unsupported IoTDB result type: " + type, e);
                }
        }
    }

    private static int timeColumnIndex(List<String> columnNames) {
        if (columnNames == null) {
            return -1;
        }
        for (int i = 0; i < columnNames.size(); i++) {
            if ("time".equalsIgnoreCase(columnNames.get(i))) {
                return i;
            }
        }
        return -1;
    }
}
