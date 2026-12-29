package com.spendwise.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * Jackson 3 deserializer enforcing SpendWise's approved {@code UDD-02} monetary
 * input contract: amounts MUST be JSON decimal strings (not floating-point numbers)
 * with at most 13 integer digits and 2 fractional digits.
 */
public class StrictMoneyDeserializer extends ValueDeserializer<BigDecimal> {

    @Override
    public BigDecimal deserialize(JsonParser parser, DeserializationContext context) {
        if (parser.currentToken() != JsonToken.VALUE_STRING) {
            throw InvalidFormatException.from(
                parser,
                "Amount must be provided as a decimal string (for example \"1250.50\").",
                parser.getString(),
                BigDecimal.class
            );
        }
        String text = parser.getString();
        if (text == null || !MoneyUtils.isValidPositiveAmount(text)) {
            throw InvalidFormatException.from(
                parser,
                "Amount must be a positive decimal string between 0.01 and 9999999999999.99 with at most 2 decimal places.",
                text,
                BigDecimal.class
            );
        }
        return new BigDecimal(text).setScale(2, RoundingMode.UNNECESSARY);
    }
}
