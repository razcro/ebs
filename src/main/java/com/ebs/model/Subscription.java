package com.ebs.model;

import java.util.List;

/**
 * Represents a subscription with a variable number of field conditions.
 * Example: {(company,=,"Google");(value,>=,90);(variation,<,0.8)}
 */
public class Subscription {

    private List<SubscriptionField> fields;

    public Subscription(List<SubscriptionField> fields) {
        this.fields = fields;
    }

    public List<SubscriptionField> getFields() {
        return fields;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < fields.size(); i++) {
            sb.append(fields.get(i).toString());
            if (i < fields.size() - 1) {
                sb.append(";");
            }
        }
        sb.append("}");
        return sb.toString();
    }
}
