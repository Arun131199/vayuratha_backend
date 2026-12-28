package com.vayurathaEcom.vayuecom.service.activity;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** Some endpoints answer 200 with success=false: that is not a change for the activity log. */
@RestControllerAdvice
class FailedReplyAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType type, Class<? extends HttpMessageConverter<?>> converter,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof ApiResponseDto<?> reply && !reply.isSuccess() && request instanceof ServletServerHttpRequest r) {
            r.getServletRequest().setAttribute(ActivityLogInterceptor.FAILED, true);
        }
        return body;
    }
}
