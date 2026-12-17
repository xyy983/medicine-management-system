package com.medicine.common;

/**
 * 模块名称：自定义业务异常类
 * 模块功能：用于抛出可预期的业务校验异常（如库存不足、药品已过期等）
 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
