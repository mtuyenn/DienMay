package com.dienmay.orders.service;
import com.dienmay.storefront.dto.*;
import com.dienmay.storefront.repository.*;
import com.dienmay.organization.repository.BranchRepository;
import com.dienmay.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@Service @Transactional(readOnly=true)
public class CheckoutPageService {
    private static final Pattern COMBINING = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Set<String> STOP_WORDS = Set.of(
            "so", "duong", "pho", "ngo", "ngach", "hem", "phuong", "xa", "thi", "tran",
            "quan", "huyen", "tp", "thanh", "tinh", "viet", "nam", "chi", "nhanh", "cua", "hang", "sieu"
    );

    public record BranchChoice(Long id, String name, String address, boolean eligible, String reason) {
        public BranchChoice(Long id, String name, boolean eligible, String reason) {
            this(id, name, null, eligible, reason);
        }
    }

    private final BranchRepository branches;
    private final PublicStockRepository stocks;
    private final PublicProductRepository products;

    public CheckoutPageService(BranchRepository branches, PublicStockRepository stocks, PublicProductRepository products) {
        this.branches = branches;
        this.stocks = stocks;
        this.products = products;
    }

    public List<BranchChoice> branches(Map<Long, Integer> cart) {
        var counts = cart.isEmpty() ? List.<BranchAvailability>of() : stocks.findForProducts(cart.keySet());
        Map<Long, String> names = new HashMap<>();
        if (!cart.isEmpty()) {
            products.findForCart(cart.keySet()).forEach(p -> names.put(p.getId(), p.getName()));
        }
        return branches.findAll(Sort.by("name", "id")).stream().filter(b -> b.isActive()).map(b -> {
            List<String> missing = new ArrayList<>();
            for (var line : cart.entrySet()) {
                long available = counts.stream()
                        .filter(c -> c.branchId().equals(b.getId()) && c.productId().equals(line.getKey()))
                        .mapToLong(BranchAvailability::available).findFirst().orElse(0);
                if (available < line.getValue()) {
                    missing.add(names.getOrDefault(line.getKey(), "Sản phẩm") + ": cần " + line.getValue() + ", còn " + available);
                }
            }
            return new BranchChoice(b.getId(), b.getName(), b.getAddress(),
                    !cart.isEmpty() && missing.isEmpty(),
                    cart.isEmpty() ? "Giỏ trống" : String.join("; ", missing));
        }).toList();
    }

    /**
     * Khi khách chọn Giao tận nơi (DELIVERY): hệ thống tự động chọn chi nhánh còn đủ toàn bộ giỏ hàng
     * có địa chỉ gần nhất (khớp quận/huyện/tỉnh/từ khóa địa danh) với địa chỉ khách nhập.
     */
    public Long chooseNearestEligibleBranch(Map<Long, Integer> cart, String deliveryAddress) {
        List<BranchChoice> eligible = branches(cart).stream().filter(BranchChoice::eligible).toList();
        if (eligible.isEmpty()) {
            throw new BusinessException("Hiện chưa có chi nhánh nào đủ toàn bộ số lượng sản phẩm trong giỏ để giao tận nơi.");
        }
        if (eligible.size() == 1 || deliveryAddress == null || deliveryAddress.isBlank()) {
            return eligible.get(0).id();
        }
        String normAddr = normalize(deliveryAddress);
        Set<String> addrTokens = tokenize(normAddr);
        BranchChoice best = eligible.get(0);
        int bestScore = -1;
        for (BranchChoice b : eligible) {
            String branchText = normalize((b.address() == null ? "" : b.address()) + " " + (b.name() == null ? "" : b.name()));
            Set<String> branchTokens = tokenize(branchText);
            int score = 0;
            for (String token : addrTokens) {
                if (branchTokens.contains(token)) {
                    score += token.length() >= 4 ? 3 : 2;
                }
            }
            // Thưởng điểm khi khớp cụm tỉnh/thành phố hoặc quận/huyện phổ biến
            if (normAddr.contains("ha noi") && branchText.contains("ha noi")) score += 6;
            if ((normAddr.contains("ho chi minh") || normAddr.contains("hcm") || normAddr.contains("sai gon"))
                    && (branchText.contains("ho chi minh") || branchText.contains("hcm"))) score += 6;
            if (normAddr.contains("da nang") && branchText.contains("da nang")) score += 6;
            if (score > bestScore) {
                bestScore = score;
                best = b;
            }
        }
        return best.id();
    }

    private static String normalize(String raw) {
        if (raw == null) return "";
        String lower = raw.replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
        String nfd = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return COMBINING.matcher(nfd).replaceAll("").replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    private static Set<String> tokenize(String normalized) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String part : normalized.split(" ")) {
            if (part.length() >= 2 && !STOP_WORDS.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }
}
