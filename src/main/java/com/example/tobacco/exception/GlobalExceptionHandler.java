package com.example.tobacco.exception;

import com.example.tobacco.common.ApiResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器，用于把异常转换为统一 JSON 返回。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理系统运行异常。
     *
     * @param e 异常对象
     * @return 统一失败结果
     */
    @ExceptionHandler(Exception.class)
    public ApiResult<Void> handleException(Exception e) {
        // 直接返回异常消息，方便开发阶段通过 Swagger 测试定位问题。
        return ApiResult.fail(e.getMessage());
    }
}
