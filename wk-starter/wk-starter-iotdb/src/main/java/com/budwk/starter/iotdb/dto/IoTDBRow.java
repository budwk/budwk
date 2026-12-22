package com.budwk.starter.iotdb.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * IoTDB 查询结果中的一行。
 */
public final class IoTDBRow {
    private final long timestamp;
    private final List<Object> values;

    public IoTDBRow(long timestamp, List<Object> values) {
        this.timestamp = timestamp;
        this.values = values == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<Object>(values));
    }

    /**
     * 行时间戳，原始值按 IoTDB 服务端的时间精度解释；结果包含 time 列时取该列的值。
     *
     * @return 行时间戳
     */
    public long getTimestamp() {
        return timestamp;
    }

    /**
     * 查询结果列值，已转换为 Java 基础类型或集合类型。
     *
     * @return 不可变的结果值列表
     */
    public List<Object> getValues() {
        return values;
    }
}
