package com.campus.exam.admin.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色要求：标注在 Controller 类或方法上，由 RoleInterceptor 校验。
 * 方法上的定义优先于类上的定义。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /** 允许访问的角色编码，见 RoleEnum */
    String[] value();
}
