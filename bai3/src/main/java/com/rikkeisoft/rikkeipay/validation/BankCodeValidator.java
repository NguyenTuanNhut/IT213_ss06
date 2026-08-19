package com.rikkeisoft.rikkeipay.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Set;

public class BankCodeValidator implements ConstraintValidator<ValidBankCode, String> {

    private static final Set<String> VALID_BANK_CODES = Set.of(
            "VCB", "TCB", "MB", "BIDV", "CTG", "ACB", "VPB", "TPB", "HDB", "VIB", "SHB"
    );

    @Override
    public void initialize(ValidBankCode constraintAnnotation) {
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String normalizedValue = value.trim().toUpperCase();
        return VALID_BANK_CODES.contains(normalizedValue);
    }
}
