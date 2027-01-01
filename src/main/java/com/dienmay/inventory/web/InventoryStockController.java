package com.dienmay.inventory.web;

import com.dienmay.inventory.dto.StockRowView;
import com.dienmay.inventory.service.*;
import com.dienmay.inventory.security.*;
import com.dienmay.inventory.serial.SerialStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Controller
@RequestMapping("/inventory/stock")
public class InventoryStockController {
    private static final long LOW_STOCK_THRESHOLD = 5L;
    private final StockQueryService stock;
    private final InventoryChoiceService choices;
    private final CurrentInventoryUser current;
    public InventoryStockController(StockQueryService stock, InventoryChoiceService choices, CurrentInventoryUser current) {
        this.stock = stock; this.choices = choices; this.current = current;
    }
    @GetMapping
    public String list(@RequestParam(required = false) Long branchId, @RequestParam(required = false) Long categoryId,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "false") boolean damagedOnly,
                       @RequestParam(defaultValue = "false") boolean lowStockOnly,
                       Model model) {
        InventoryActor actor = current.get();
        List<StockRowView> allRows = stock.search(branchId, categoryId, keyword, actor);
        long damagedUnits = allRows.stream().mapToLong(r -> r.count(SerialStatus.DAMAGED)).sum();
        long damagedRowCount = allRows.stream().filter(r -> r.count(SerialStatus.DAMAGED) > 0).count();
        long lowStockRowCount = allRows.stream().filter(r -> r.available() <= LOW_STOCK_THRESHOLD).count();
        List<StockRowView> filtered = allRows.stream()
                .filter(r -> !damagedOnly || r.count(SerialStatus.DAMAGED) > 0)
                .filter(r -> !lowStockOnly || r.available() <= LOW_STOCK_THRESHOLD)
                .toList();
        model.addAttribute("rows", filtered);
        model.addAttribute("totalRowCount", allRows.size());
        model.addAttribute("damagedUnits", damagedUnits);
        model.addAttribute("damagedRowCount", damagedRowCount);
        model.addAttribute("lowStockRowCount", lowStockRowCount);
        model.addAttribute("lowStockThreshold", LOW_STOCK_THRESHOLD);
        model.addAttribute("damagedOnly", damagedOnly);
        model.addAttribute("lowStockOnly", lowStockOnly);
        model.addAttribute("damagedSerials", damagedOnly ? stock.damagedSerials(branchId, categoryId, keyword, actor) : List.of());
        model.addAttribute("isAdmin", actor.hasRole("ADMIN")); model.addAttribute("branches", choices.branches(actor));
        model.addAttribute("categories", choices.categories(actor)); model.addAttribute("statuses", SerialStatus.values());
        model.addAttribute("branchId", branchId); model.addAttribute("categoryId", categoryId); model.addAttribute("keyword", keyword);
        return "inventory/stock";
    }
}
