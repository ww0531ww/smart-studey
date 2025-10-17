package com.ww0531ww.smartlearning.exception;

import com.ww0531ww.smartlearning.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("出现异常：{}", e.getMessage());
        return Result.error(e.getMessage());
    }
}
