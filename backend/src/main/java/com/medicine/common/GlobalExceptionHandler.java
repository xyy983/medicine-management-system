package com.medicine.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 模块名称：全局异常处理器
 * 模块功能：统一捕获业务异常、参数校验异常、数据约束异常及未知系统异常，返回标准 JSON 格式
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException ex) {
        return Result.error(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidationException(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldError() != null
                ? ex.getBindingResult().getFieldError().getDefaultMessage()
                : "请求参数校验失败";
        return Result.error(400, msg);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            NumberFormatException.class,
            IllegalArgumentException.class
    })
    public Result<Void> handleBadRequestException(Exception ex) {
        log.warn("请求参数格式异常: {}", ex.getMessage());
        return Result.error(400, "请求参数格式不正确，请检查输入内容");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("数据库完整性约束冲突: {}", ex.getMessage());
        String detail = ex.getMostSpecificCause() != null ? ex.getMostSpecificCause().getMessage() : "";
        if (detail != null && detail.toLowerCase().contains("duplicate")) {
            return Result.error(400, "数据已存在（唯一字段重复），请检查后重试");
        }
        return Result.error(400, "该记录已被其他业务数据关联，无法直接删除或修改");
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception ex) {
        log.error("系统未捕获异常", ex);
        return Result.error(500, "系统内部异常，请稍后重试或联系管理员");
    }
}
