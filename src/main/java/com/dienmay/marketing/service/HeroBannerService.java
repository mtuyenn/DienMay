package com.dienmay.marketing.service;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.marketing.dto.HeroBannerForm;
import com.dienmay.marketing.dto.HeroBannerView;
import com.dienmay.marketing.entity.HeroBanner;
import com.dienmay.marketing.repository.HeroBannerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class HeroBannerService {
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private final HeroBannerRepository banners;
    private final Path uploadDir;

    public HeroBannerService(HeroBannerRepository banners, @Value("${app.upload-dir:./uploads}") String uploadDir) {
        this.banners = banners;
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public List<HeroBannerView> activeBanners() {
        return banners.findAllByActiveTrueOrderBySortOrderAscIdAsc().stream().map(this::toView).toList();
    }

    public List<HeroBannerView> allBanners() {
        return banners.findAllByOrderBySortOrderAscIdAsc().stream().map(this::toView).toList();
    }

    @Transactional
    public Long create(HeroBannerForm form, MultipartFile imageFile) {
        if (form == null) {
            throw new BusinessException("Thiếu thông tin bìa khuyến mãi.");
        }
        String badge = trim(form.getBadgeText());
        String title = trim(form.getTitle());
        if (badge == null || badge.length() < 2 || badge.length() > 80) {
            throw new BusinessException("Nhãn nổi bật cần 2–80 ký tự.");
        }
        if (title == null || title.length() < 3 || title.length() > 140) {
            throw new BusinessException("Tiêu đề bìa cần 3–140 ký tự.");
        }
        String ctaLabel = trim(form.getCtaLabel());
        if (ctaLabel == null) ctaLabel = "Săn deal ngay";
        String ctaUrl = sanitizeUrl(form.getCtaUrl());
        String imageUrl = storeBannerImage(imageFile);

        LocalDateTime now = LocalDateTime.now();
        HeroBanner b = new HeroBanner();
        b.setBadgeText(badge);
        b.setTitle(title);
        b.setSubtitle(trim(form.getSubtitle()));
        b.setCtaLabel(ctaLabel.length() > 50 ? ctaLabel.substring(0, 50) : ctaLabel);
        b.setCtaUrl(ctaUrl);
        b.setImageUrl(imageUrl);
        b.setSortOrder(Math.max(1, Math.min(999, form.getSortOrder())));
        b.setActive(true);
        b.setCreatedAt(now);
        b.setUpdatedAt(now);
        return banners.saveAndFlush(b).getId();
    }

    @Transactional
    public void toggleActive(Long id) {
        HeroBanner b = banners.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bìa."));
        b.setActive(!b.isActive());
        b.setUpdatedAt(LocalDateTime.now());
        banners.saveAndFlush(b);
    }

    @Transactional
    public void delete(Long id) {
        HeroBanner b = banners.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bìa."));
        banners.delete(b);
    }

    private String storeBannerImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Vui lòng chọn ảnh bìa (JPG, PNG hoặc WEBP, tối đa 5MB).");
        }
        if (file.getSize() > 5L * 1024 * 1024) {
            throw new BusinessException("Ảnh bìa vượt quá giới hạn 5MB.");
        }
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(ct)) {
            throw new BusinessException("Chỉ chấp nhận ảnh JPG, PNG hoặc WEBP.");
        }
        String ext = switch (ct) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        String filename = "hero-banner-" + UUID.randomUUID() + ext;
        try {
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(filename).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new BusinessException("Đường dẫn ảnh không hợp lệ.");
            }
            file.transferTo(target);
            return "/uploads/" + filename;
        } catch (IOException error) {
            throw new BusinessException("Không thể lưu ảnh bìa, vui lòng thử lại.");
        }
    }

    private String sanitizeUrl(String raw) {
        String url = trim(raw);
        if (url == null) return "#khuyen-mai-online";
        if (url.startsWith("/") || url.startsWith("#")) {
            return url.length() > 255 ? url.substring(0, 255) : url;
        }
        throw new BusinessException("Đường dẫn nút bấm phải là liên kết nội bộ bắt đầu bằng / hoặc #.");
    }

    private HeroBannerView toView(HeroBanner b) {
        return new HeroBannerView(b.getId(), b.getBadgeText(), b.getTitle(), b.getSubtitle(),
                b.getCtaLabel(), b.getCtaUrl(), b.getImageUrl(), b.getSortOrder(), b.isActive());
    }

    private String trim(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
