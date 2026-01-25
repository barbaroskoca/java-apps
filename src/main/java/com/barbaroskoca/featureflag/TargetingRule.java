package com.barbaroskoca.featureflag;

import java.util.Arrays;
import java.util.Map;

enum Operator {
    EQUALS,
    NOT_EQUALS,
    CONTAINS,
    IN
}

public class TargetingRule {
    private String attribute;
    private Operator operator;
    private String value;

    public TargetingRule(String attribute, Operator operator, String value) {
        this.attribute = attribute;
        this.operator = operator;
        this.value = value;
    }

    public boolean matches(Map<String, Object> userAttributes) {
        Object userValue = userAttributes.get(attribute);
        if (userValue == null) {
            return false;
        }

        String userValueStr = userValue.toString();

        return switch (operator) {
            case Operator.EQUALS -> userValueStr.equals(value);
            case Operator.NOT_EQUALS -> !userValueStr.equals(value);
            case Operator.CONTAINS -> userValueStr.contains(value);
            case Operator.IN -> Arrays.asList(value.split(",")).contains(userValueStr);
            default -> false;
        };
    }


}
