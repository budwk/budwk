package com.budwk.starter.iotdb.service;

import com.budwk.starter.iotdb.IoTDBException;
import com.budwk.starter.iotdb.dto.IoTDBQueryResult;
import org.apache.tsfile.write.record.Tablet;

/**
 * Apache IoTDB Table 模型访问接口。
 */
public interface IoTDBTableService {

    /**
     * 执行 DDL 或 DML 语句。
     *
     * @param sql SQL 语句
     */
    void execute(String sql);

    /**
     * 执行查询并返回结果集。
     *
     * @param sql 查询语句
     * @return 查询结果
     * @throws IoTDBException 查询或结果转换失败
     */
    IoTDBQueryResult query(String sql);

    /**
     * 写入一个 Tablet 批次。
     *
     * @param tablet 列式数据
     * @throws IoTDBException 写入失败
     */
    void insert(Tablet tablet);
}
