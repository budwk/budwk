package com.budwk.starter.iotdb.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * IoTDB 查询结果。
 */
public final class IoTDBQueryResult {
    private final List<String> columnNames;
    private final List<String> columnTypes;
    private final List<IoTDBRow> rows;

    public IoTDBQueryResult(List<String> columnNames, List<String> columnTypes, List<IoTDBRow> rows) {
        this.columnNames = immutableCopy(columnNames);
        this.columnTypes = immutableCopy(columnTypes);
        this.rows = immutableCopy(rows);
    }

    private static <T> List<T> immutableCopy(List<T> values) {
        if (values == null || values.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<T>(values));
    }

    public List<String> getColumnNames() {
        return columnNames;
    }

    public List<String> getColumnTypes() {
        return columnTypes;
    }

    public List<IoTDBRow> getRows() {
        return rows;
    }
}
