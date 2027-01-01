package com.dienmay.demo;

import com.dienmay.inventory.dto.GoodsReceiptForm;
import com.dienmay.inventory.dto.ReceiptLineForm;
import com.dienmay.inventory.serial.SerialNumberRules;
import com.dienmay.inventory.service.GoodsReceiptSeedService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;

@Component
@Profile("demo & !prod & !dev & !test & !perf")
public class DemoScenarios {
    private final GoodsReceiptSeedService receipts;
    private final SerialNumberRules rules;

    public DemoScenarios(GoodsReceiptSeedService receipts, SerialNumberRules rules) {
        this.receipts = receipts;
        this.rules = rules;
    }

    public long receive(DemoFoundation.State state, DemoCatalog catalog, int branch) {
        var lines = new ArrayList<ReceiptLineForm>();
        for (var item : catalog.items()) {
            int quantity = item.serial() ? 8 : 50;
            var line = new ReceiptLineForm();
            line.setProductId(state.products().get(item.sku()).getId());
            line.setUnitCost(item.price().multiply(new BigDecimal("0.7")).setScale(0, RoundingMode.FLOOR).toPlainString());
            line.setQuantity(Integer.toString(quantity));
            if (item.serial()) {
                var serials = new ArrayList<String>();
                for (int index = 1; index <= quantity; index++) {
                    serials.add(serial(item, branch, index));
                }
                line.setSerialText(String.join("\n", serials));
            }
            lines.add(line);
        }
        var form = new GoodsReceiptForm();
        form.setBranchId(state.branches().get(branch));
        form.setSupplierId(state.suppliers().get(branch % state.suppliers().size()));
        form.setNote("Hàng mẫu ban đầu");
        form.setLines(lines);
        var receiver = state.staff().get("admin");
        return receipts.create(form, receiver.inventory());
    }

    public String serial(DemoCatalog.Item item,int branch,int index){
        if(item.type().equals("IMEI")){
            String base=Long.toString(99000000000000L+item.ordinal()*100000L+(branch+1)*1000L+index);
            for(int n=0;n<10;n++)if(rules.isValidLuhn(base+n))return base+n;
            throw new IllegalStateException("Không sinh được IMEI demo.");
        }
        return "DM-%03d-%d-%03d".formatted(item.ordinal(),branch+1,index);
    }
}
