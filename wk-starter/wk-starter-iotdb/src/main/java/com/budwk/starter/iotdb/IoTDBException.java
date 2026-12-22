package com.budwk.starter.iotdb;

import com.budwk.starter.common.exception.BaseException;

/**
 * IoTDB 访问异常。
 */
public class IoTDBException extends BaseException {
    private static final long serialVersionUID = 1L;

    public IoTDBException(String message) {
        super(message);
    }

    public IoTDBException(String message, Throwable cause) {
        super(message);
        initCause(cause);
    }
}
