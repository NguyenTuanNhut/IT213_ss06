package com.rikkeisoft.rikkeipay.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

/**
 * Custom validation annotation to enforce that a bank code is valid and belongs
 * to the allowed list of bank codes in RikkeiPay.
 */
@Documented
@Constraint(validatedBy = BankCodeValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidBankCode {
    String message() default "Mã ngân hàng nhận không thuộc danh sách liên kết hợp lệ";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
