package com.laisi.bridge.common;

/**
 * 表示违反领域业务规则时抛出的运行时异常，不承担基础设施故障的包装职责。
 */
public class BusinessException extends RuntimeException {

    /**
     * 使用业务提示消息创建异常。
     *
     * @param message 业务提示消息
     */
    public BusinessException(String message) {
        super(message);
    }
}
