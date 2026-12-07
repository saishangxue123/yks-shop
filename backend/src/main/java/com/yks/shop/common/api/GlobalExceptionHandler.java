package com.yks.shop.common.api;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ApiResult<Void> biz(BizException ex) {
        return ApiResult.fail(400, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResult<Void> valid(MethodArgumentNotValidException ex) {
        String message = "参数错误";
        if (ex.getBindingResult().getFieldError() != null
                && ex.getBindingResult().getFieldError().getDefaultMessage() != null) {
            message = ex.getBindingResult().getFieldError().getDefaultMessage();
        }
        return ApiResult.fail(400, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ApiResult<Void> body(HttpMessageNotReadableException ex) {
        return ApiResult.fail(400, "请求格式不正确");
    }

    @ExceptionHandler(Exception.class)
    public ApiResult<Void> other(Exception ex) {
        log.error("请求处理失败", ex);
        return ApiResult.fail(500, "系统繁忙，请稍后再试");
    }
}
