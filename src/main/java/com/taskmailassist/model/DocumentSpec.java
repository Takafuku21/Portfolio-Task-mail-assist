package com.taskmailassist.model;

import java.util.List;
import java.util.Map;

/** Mapping keys are stable column IDs, party fields, literal values or calculated values. */
public record DocumentSpec(String name, String category, String language, boolean favorite, int position,
        String note, String sheet, String filename, List<Binding> bindings, int maxLines, String sortColumn,
        String groupColumn, String recipientColumn, Money money) {
    public record Binding(String target, String source, boolean detail, boolean required, String format, String empty, String prefix) {}
    public record Money(String quantity, String price, String weight, String currencyColumn, String currency,
            int decimals, String rounding, String taxRate, boolean inclusive, boolean perLine,
            String discount, String freight, String other) {}
    public record Request(String templateId, List<String> taskIds, Map<String,String> recipients,
            Map<String,String> parties, Map<String,String> inputs, String manualNumber, String confirmation) {}
}
