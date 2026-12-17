package com.medicine.common;

/**
 * 模块名称：统一接口响应封装类
 * 模块功能：规范所有后端 REST 接口的返回结构（状态码、提示消息、业务数据）
 *
 * @param <T> 返回数据类型
 */
public class Result<T> {

    /** 业务状态码：200 表示成功，其他表示失败 */
    private int code;

    /** 提示信息 */
    private String message;

    /** 返回数据主体 */
    private T data;

    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(200, "操作成功", data);
    }

    public static <T> Result<T> success(String message, T data) {
        return new Result<>(200, message, data);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> error(String message) {
        return new Result<>(400, message, null);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
