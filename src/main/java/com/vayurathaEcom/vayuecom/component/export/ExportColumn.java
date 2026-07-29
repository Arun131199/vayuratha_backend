package com.vayurathaEcom.vayuecom.component.export;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ExportColumn {
    String header();
    int order();
    String dateFormat() default "dd-MM-yyyy HH:mm:ss";
    boolean skip() default false;
}
