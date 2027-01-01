package com.dienmay.marketing.web;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.marketing.dto.CampaignForm;
import com.dienmay.marketing.dto.HeroBannerForm;
import com.dienmay.marketing.dto.VoucherForm;
import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.DiscountType;
import com.dienmay.marketing.service.HeroBannerService;
import com.dienmay.marketing.service.PromotionCampaignService;
import com.dienmay.marketing.service.VoucherService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/marketing")
public class MarketingController {
    private final VoucherService vouchers;
    private final PromotionCampaignService campaigns;
    private final HeroBannerService banners;

    public MarketingController(VoucherService vouchers, PromotionCampaignService campaigns, HeroBannerService banners) {
        this.vouchers = vouchers;
        this.campaigns = campaigns;
        this.banners = banners;
    }

    @GetMapping
    public String index() {
        return "redirect:/marketing/vouchers";
    }

    @GetMapping("/vouchers")
    public String vouchers(@RequestParam(required = false) ApprovalStatus status,
                           Model model) {
        model.addAttribute("vouchers", vouchers.list(status));
        model.addAttribute("status", status);
        model.addAttribute("statuses", ApprovalStatus.values());
        model.addAttribute("discountTypes", DiscountType.values());
        if (!model.containsAttribute("voucherForm")) {
            model.addAttribute("voucherForm", new VoucherForm());
        }
        return "marketing/vouchers";
    }

    @PostMapping("/vouchers")
    public String createVoucher(@ModelAttribute("voucherForm") VoucherForm form,
                                @AuthenticationPrincipal AppUserDetails user,
                                RedirectAttributes flash) {
        try {
            vouchers.submit(form, user.getEmployeeId());
            flash.addFlashAttribute("success", "Đã lưu mã giảm giá. Duyệt mã để áp dụng.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            flash.addFlashAttribute("voucherForm", form);
        }
        return "redirect:/marketing/vouchers";
    }

    @PostMapping("/vouchers/{id}/approve")
    public String approveVoucher(@PathVariable Long id,
                                 @AuthenticationPrincipal AppUserDetails user,
                                 RedirectAttributes flash) {
        try {
            vouchers.approve(id, user.getEmployeeId());
            flash.addFlashAttribute("success", "Đã phê duyệt mã giảm giá. Mã sẵn sàng áp dụng theo khung giờ.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/marketing/vouchers";
    }

    @PostMapping("/vouchers/{id}/reject")
    public String rejectVoucher(@PathVariable Long id,
                                @RequestParam(name = "reason", required = false) String reason,
                                @AuthenticationPrincipal AppUserDetails user,
                                RedirectAttributes flash) {
        try {
            vouchers.reject(id, user.getEmployeeId(), reason);
            flash.addFlashAttribute("success", "Đã từ chối đề xuất mã giảm giá.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/marketing/vouchers";
    }

    @PostMapping("/vouchers/{id}/disable")
    public String disableVoucher(@PathVariable Long id,
                                 @AuthenticationPrincipal AppUserDetails user,
                                 RedirectAttributes flash) {
        try {
            vouchers.disable(id, user.getEmployeeId());
            flash.addFlashAttribute("success", "Đã tạm ngưng mã giảm giá.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/marketing/vouchers";
    }

    @GetMapping("/campaigns")
    public String campaigns(@RequestParam(required = false) ApprovalStatus status,
                            Model model) {
        var productOptions = campaigns.productOptions();
        var productCategories = productOptions.stream()
                .map(com.dienmay.marketing.dto.CampaignProductOption::categoryName)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        model.addAttribute("campaigns", campaigns.list(status));
        model.addAttribute("products", productOptions);
        model.addAttribute("productCategories", productCategories);
        model.addAttribute("status", status);
        model.addAttribute("statuses", ApprovalStatus.values());
        if (!model.containsAttribute("campaignForm")) {
            CampaignForm form = new CampaignForm();
            form.setDiscountPercent(20);
            form.setAutoApprove(true);
            var now = java.time.LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
            var fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
            form.setStartsAt(now.format(fmt));
            form.setEndsAt(now.plusDays(14).format(fmt));
            model.addAttribute("campaignForm", form);
        }
        return "marketing/campaigns";
    }

    @PostMapping("/campaigns")
    public String createCampaign(@ModelAttribute("campaignForm") CampaignForm form,
                                 @AuthenticationPrincipal AppUserDetails user,
                                 RedirectAttributes flash) {
        try {
            var created = campaigns.submitBatch(form, user.getEmployeeId());
            String statusText = form.isAutoApprove()
                    ? "và đã kích hoạt hiển thị trên trang chủ."
                    : "(đang Chờ duyệt để kiểm tra giá vốn).";
            flash.addFlashAttribute("success", "Đã tạo " + created.size() + " sản phẩm khuyến mãi " + statusText);
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            flash.addFlashAttribute("campaignForm", form);
        }
        return "redirect:/marketing/campaigns";
    }

    @PostMapping("/campaigns/{id}/approve")
    public String approveCampaign(@PathVariable Long id,
                                  @AuthenticationPrincipal AppUserDetails user,
                                  RedirectAttributes flash) {
        try {
            campaigns.approve(id, user.getEmployeeId());
            flash.addFlashAttribute("success", "Đã phê duyệt chiến dịch Flash Sale.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/marketing/campaigns";
    }

    @PostMapping("/campaigns/{id}/reject")
    public String rejectCampaign(@PathVariable Long id,
                                 @RequestParam(name = "reason", required = false) String reason,
                                 @AuthenticationPrincipal AppUserDetails user,
                                 RedirectAttributes flash) {
        try {
            campaigns.reject(id, user.getEmployeeId(), reason);
            flash.addFlashAttribute("success", "Đã từ chối chiến dịch Flash Sale.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/marketing/campaigns";
    }

    @PostMapping("/campaigns/{id}/disable")
    public String disableCampaign(@PathVariable Long id,
                                  @AuthenticationPrincipal AppUserDetails user,
                                  RedirectAttributes flash) {
        try {
            campaigns.disable(id, user.getEmployeeId());
            flash.addFlashAttribute("success", "Đã tạm ngưng chiến dịch Flash Sale.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/marketing/campaigns";
    }

    @GetMapping("/banners")
    public String banners(Model model) {
        model.addAttribute("banners", banners.allBanners());
        if (!model.containsAttribute("bannerForm")) {
            model.addAttribute("bannerForm", new HeroBannerForm());
        }
        return "marketing/banners";
    }

    @PostMapping("/banners")
    public String createBanner(@ModelAttribute("bannerForm") HeroBannerForm form,
                               @RequestParam("imageFile") MultipartFile imageFile,
                               RedirectAttributes flash) {
        try {
            banners.create(form, imageFile);
            flash.addFlashAttribute("success", "Đã tải lên bìa động mới lên trang chủ.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            flash.addFlashAttribute("bannerForm", form);
        }
        return "redirect:/marketing/banners";
    }

    @PostMapping("/banners/{id}/toggle")
    public String toggleBanner(@PathVariable Long id, RedirectAttributes flash) {
        banners.toggleActive(id);
        flash.addFlashAttribute("success", "Đã cập nhật trạng thái hiển thị bìa.");
        return "redirect:/marketing/banners";
    }

    @PostMapping("/banners/{id}/delete")
    public String deleteBanner(@PathVariable Long id, RedirectAttributes flash) {
        banners.delete(id);
        flash.addFlashAttribute("success", "Đã xóa bìa trang chủ.");
        return "redirect:/marketing/banners";
    }
}
