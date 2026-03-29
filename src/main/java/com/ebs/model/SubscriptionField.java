package com.ebs.model;

/**
 * A single condition in a subscription: (fieldName, operator, value)
 */
public class SubscriptionField {

    private String fieldName;
    private String operator;
    private String value;

    public SubscriptionField(String fieldName, String operator, String value) {
        this.fieldName = fieldName;
        this.operator = operator;
        this.value = value;
    }

    public String getFieldName() { return fieldName; }
    public String getOperator() { return operator; }
    public String getValue() { return value; }

    @Override
    public String toString() {
        return "(" + fieldName + "," + operator + "," + value + ")";
    }
}
