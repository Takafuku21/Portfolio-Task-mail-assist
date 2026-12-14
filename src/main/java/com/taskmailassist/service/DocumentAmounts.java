package com.taskmailassist.service;

import java.math.*;
import java.util.*;
import com.taskmailassist.model.DocumentSpec.Money;
import com.taskmailassist.model.TaskResponse;
import static com.taskmailassist.service.DocumentFiles.invalid;

final class DocumentAmounts {
    private DocumentAmounts(){}
    static BigDecimal decimal(Object value){
        try{String s=Objects.toString(value,"");if(!s.matches("[+-]?\\d{1,20}(\\.\\d{1,10})?"))throw invalid("A numeric amount is required");return new BigDecimal(s);}
        catch(NumberFormatException e){throw invalid("Invalid decimal");}
    }
    static List<Map<String,String>> calculate(List<TaskResponse> rows,Money m){
        List<Map<String,String>> result=new ArrayList<>();
        if(m==null){rows.forEach(row->result.add(Map.of("amount","","total","")));return result;}
        if(m.decimals()<0||m.decimals()>8)throw invalid("Invalid decimal scale");
        RoundingMode round=RoundingMode.valueOf(m.rounding());var rate=decimal(m.taxRate()).movePointLeft(2);
        if(rate.signum()<0)throw invalid("Negative tax rate");
        BigDecimal subtotal=BigDecimal.ZERO,tax=BigDecimal.ZERO,quantity=BigDecimal.ZERO,weight=BigDecimal.ZERO;
        String currency=m.currency();
        for(var row:rows){
            if(m.currencyColumn()!=null&&!m.currencyColumn().isBlank()){
                String actual=Objects.toString(row.values().get(m.currencyColumn()),"");
                if(currency==null||currency.isBlank())currency=actual;
                if(!actual.equals(currency)||actual.isBlank())throw invalid("Currency mismatch");
            }
            var qty=decimal(row.values().get(m.quantity()));var amount=qty.multiply(decimal(row.values().get(m.price()))).setScale(m.decimals(),round);
            quantity=quantity.add(qty);subtotal=subtotal.add(amount);
            if(m.weight()!=null&&!m.weight().isBlank())weight=weight.add(decimal(row.values().get(m.weight())));
            if(m.perLine())tax=tax.add(tax(amount,rate,m,round));
            result.add(new HashMap<>(Map.of("amount",amount.toPlainString())));
        }
        var discount=decimal(m.discount());var freight=decimal(m.freight());var other=decimal(m.other());
        var base=subtotal.subtract(discount);
        if(!m.perLine())tax=tax(base,rate,m,round);else tax=tax.subtract(tax(discount,rate,m,round));
        var total=base.add(freight).add(other).add(m.inclusive()?BigDecimal.ZERO:tax).setScale(m.decimals(),round);
        var totals=Map.of("subtotal",subtotal.toPlainString(),"discount",discount.toPlainString(),"tax",tax.toPlainString(),"freight",freight.toPlainString(),"other",other.toPlainString(),"total",total.toPlainString(),"quantity",quantity.toPlainString(),"weight",weight.toPlainString(),"currency",Objects.toString(currency,""));
        result.forEach(r->r.putAll(totals));return result;
    }
    private static BigDecimal tax(BigDecimal value,BigDecimal rate,Money m,RoundingMode round){
        return value.multiply(rate).divide(m.inclusive()?BigDecimal.ONE.add(rate):BigDecimal.ONE,m.decimals(),round);
    }
}
