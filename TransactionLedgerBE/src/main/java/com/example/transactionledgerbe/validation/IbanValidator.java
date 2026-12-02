package com.example.transactionledgerbe.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Locale;
import java.util.regex.Pattern;

public class IbanValidator implements ConstraintValidator<ValidIban, String> {

    private static final Pattern FORMAT = Pattern.compile("^[A-Z]{2}\\d{2}[A-Z0-9]{11,30}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || isValid(value);   
    }

    public static String normalize(String raw) {
        return raw.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public static boolean isValid(String raw) {
        String iban = normalize(raw);
        if (!FORMAT.matcher(iban).matches()) return false;

        String rearranged = iban.substring(4) + iban.substring(0, 4);
        int remainder = 0;
        for (char ch : rearranged.toCharArray()) {
            int v = Character.digit(ch, 36);               
            remainder = (v < 10 ? remainder * 10 + v : remainder * 100 + v) % 97;
        }
        return remainder == 1;
    }
}