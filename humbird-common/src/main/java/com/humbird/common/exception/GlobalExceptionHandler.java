package com.humbird.common.exception;

import com.humbird.common.result.ErrorCode;
import com.humbird.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器。
 * 演进说明：第 1 季在 humbird-single 中直接生效；第 2 季拆分后随 humbird-common 被各服务复用。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public R<Void> handleBusiness(BusinessException e) {
        // 业务异常是预期内的：warn 级别即可
        log.warn("[业务异常] code={}, msg={}", e.getCode(), e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public R<Void> handleValidation(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .findFirst()
                .orElse(ErrorCode.PARAM_INVALID.getMessage());
        return R.fail(ErrorCode.PARAM_INVALID.getCode(), msg);
    }

    /**
     * 静态资源 404（如浏览器自动请求 /favicon.ico）：预期内的客户端行为，
     * 静默返回参数错误码即可——打成 ERROR 堆栈会把真正的系统异常淹没在日志里。
     */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public R<Void> handleNoResource(org.springframework.web.servlet.resource.NoResourceFoundException e) {
        return R.fail(ErrorCode.PARAM_INVALID.getCode(), "资源不存在：" + e.getResourcePath());
    }

    /**
     * 上传文件超过容器 multipart 上限：发生在请求解析阶段（进不了 Controller 的业务校验），
     * 属预期内的客户端行为——友好提示即可，不打系统异常堆栈。
     */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public R<Void> handleMaxUploadSize(org.springframework.web.multipart.MaxUploadSizeExceededException e) {
        return R.fail(ErrorCode.PARAM_INVALID.getCode(), "文件太大：单张图片不能超过 5MB");
    }

    @ExceptionHandler(Exception.class)
    public R<Void> handleUnknown(Exception e) {
        // 未知异常必须带 TraceId 记录完整堆栈，方便跨季排查（第 2 季接入链路追踪后可直接检索）
        log.error("[系统异常] traceId={}", org.slf4j.MDC.get("traceId"), e);
        return R.fail(ErrorCode.SYSTEM_ERROR);
    }
}
